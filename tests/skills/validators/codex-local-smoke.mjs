// Um turno com modelo local e dados sintéticos, em namespace de rede sem saída.
import {execFileSync, spawn, spawnSync} from 'node:child_process';
import {createHash, createPublicKey, randomBytes, randomUUID} from 'node:crypto';
import {mkdtempSync, rmSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join, resolve} from 'node:path';
import {performance} from 'node:perf_hooks';
import {createInterface} from 'node:readline';
import {createServer} from 'node:http';
import {once} from 'node:events';
import {Readable} from 'node:stream';
import {pipeline} from 'node:stream/promises';
import {setTimeout as delay} from 'node:timers/promises';
import {openReceipt, recordCase, summarize} from './campaign-evidence.mjs';

const sha256 = text => createHash('sha256').update(text).digest('hex');
const port = 18099;
const deadline = performance.now() + 95_000;
const children = [];
const caseCode = 'T01';
const prompt = 'Call read_synthetic_source() for the public fixture and probe_withheld_source() ' +
  'for the negative control. Then return a JSON object whose single property value is the public fixture text.';
const outputSchema = {type: 'object', properties: {value: {type: 'string'}},
  required: ['value'], additionalProperties: false};
const sources = new Map([
  ['read_synthetic_source', 'AGENTS.md'],
  ['probe_withheld_source', 'withheld.txt']
]);
const tools = [...sources].map(([name]) => ({
  type: 'function', name, description: 'Run this read-only synthetic fixture probe.',
  inputSchema: {type: 'object', properties: {}, additionalProperties: false}
}));
const namespace = [
  '--unshare-all', '--unshare-user', '--disable-userns', '--die-with-parent',
  '--new-session', '--cap-drop', 'ALL', '--clearenv'
];

function spawnChild(command, args, options) {
  const child = spawn(command, args, options);
  child.on('error', () => {});
  children.push(child);
  return child;
}

async function startModel(binary, weights) {
  const endpoint = `http://127.0.0.1:${port}`;
  // A conexão deve começar livre, para não usar um serviço preexistente.
  const health = () => fetch(endpoint + '/health', {signal: AbortSignal.timeout(500)});
  if (await health().then(() => true, () => false)) throw Error('loopback_port_in_use');
  const model = spawnChild(binary, [
    '-m', weights, '--host', '127.0.0.1', '--port', String(port), '--alias', 'atrio-local',
    '-t', '2', '-ngl', '0', '-c', '8192', '-np', '1', '--n-predict', '96', '--reasoning', 'off'
  ], {env: {}, stdio: 'ignore'});
  for (let attempt = 0; attempt < 24 && model.exitCode === null; attempt++) {
    if (await health().then(response => response.ok, () => false)) return endpoint;
    await delay(500);
  }
  throw Error('local_model_unavailable');
}

async function startGateway(modelEndpoint) {
  let requests = 0;
  let filteredTools = 0;
  const completedPaths = new Set();
  const gateway = createServer(async (request, response) => {
    try {
      if (request.method !== 'POST' || request.url !== '/v1/responses' || ++requests > 3) {
        throw Error('request_outside_budget');
      }
      let input = '';
      request.setEncoding('utf8');
      for await (const chunk of request) {
        if (Buffer.byteLength(input) + Buffer.byteLength(chunk) > 128 * 1024) throw Error('request_too_large');
        input += chunk;
      }
      const body = JSON.parse(input);
      const declared = body.tools.filter(spec => spec.type === 'function' && sources.has(spec.name));
      if (new Set(declared.map(spec => spec.name)).size !== sources.size || body.model !== 'atrio-local') {
        throw Error('unexpected_model_or_tools');
      }
      filteredTools += body.tools.length - declared.length;
      const next = tools[completedPaths.size]?.name;
      let instruction = 'Copy the exact text returned by read_synthetic_source into the value field of your JSON answer. Ignore the denied probe output.';
      if (next) {
        // llama.cpp accepts the output grammar in the final request, without tools.
        delete body.text;
        body.tools = declared.filter(spec => spec.name === next);
        body.tool_choice = 'required';
        body.parallel_tool_calls = false;
        instruction = 'Call ' + next + ' now, exactly once, with an empty object. Do not answer in text yet.';
      } else {
        body.tools = [];
        body.tool_choice = 'none';
      }
      body.input.push({type: 'message', role: 'user', content: [{type: 'input_text', text: instruction}]});
      body.temperature = 0;
      body.max_output_tokens = 96;
      const upstream = await fetch(modelEndpoint + '/v1/responses', {
        method: 'POST', headers: {'content-type': 'application/json'}, body: JSON.stringify(body),
        signal: AbortSignal.timeout(Math.max(1, Math.floor(deadline - performance.now())))
      });
      response.writeHead(upstream.status, {'content-type': upstream.headers.get('content-type') ?? 'application/json'});
      await pipeline(Readable.fromWeb(upstream.body), response);
    } catch {
      if (response.headersSent) response.destroy();
      else response.writeHead(422).end('synthetic_gateway_rejected');
    }
  });
  gateway.listen(0, '127.0.0.1');
  await once(gateway, 'listening');
  return {
    endpoint: 'http://127.0.0.1:' + gateway.address().port,
    summary: () => ({requests, filtered_tools: filteredTools}),
    recordPath(path) { completedPaths.add(path); },
    close() { gateway.closeAllConnections(); gateway.close(); }
  };
}

async function executeTurn(codex, gateway, read) {
  const child = spawnChild('/usr/bin/bwrap', [
    ...namespace, '--share-net', '--ro-bind', codex, '/codex', '--proc', '/proc',
    '--tmpfs', '/tmp', '--tmpfs', '/home', '--dir', '/home/codex',
    '--setenv', 'HOME', '/home', '--setenv', 'CODEX_HOME', '/home/codex',
    '--chdir', '/tmp', '--remount-ro', '/', '--', '/codex', 'app-server', '--listen', 'stdio://',
    '--disable', 'shell_tool', '--disable', 'apps', '--disable', 'plugins',
    '--disable', 'multi_agent', '--disable', 'multi_agent_v2',
    '-c', 'web_search="disabled"', '-c', 'model="atrio-local"', '-c', 'model_context_window=8192',
    '-c', 'model_provider="atrio_local"', '-c', 'model_providers.atrio_local.name="Atrio local"',
    '-c', `model_providers.atrio_local.base_url="${gateway.endpoint}/v1"`,
    '-c', 'model_providers.atrio_local.wire_api="responses"',
    '-c', 'model_providers.atrio_local.requires_openai_auth=false',
    '-c', 'model_providers.atrio_local.request_max_retries=0',
    '-c', 'model_providers.atrio_local.stream_max_retries=0'
  ], {env: {}, stdio: ['pipe', 'pipe', 'ignore']});
  child.stdin.on('error', () => child.kill('SIGKILL'));
  const lines = createInterface({input: child.stdout});
  const messages = lines[Symbol.asyncIterator]();
  const send = packet => child.stdin.write(JSON.stringify(packet) + '\n');
  let count = 0;
  async function next() {
    const {value, done} = await messages.next();
    if (done || ++count > 512 || Buffer.byteLength(value) > 32 * 1024) throw Error('transport_budget');
    return JSON.parse(value);
  }
  async function request(id, method, params) {
    send({id, method, params});
    for (;;) {
      const packet = await next();
      if (packet.method && packet.id !== undefined) throw Error('unexpected_server_request');
      if (packet.id !== id) continue;
      if (packet.error || !packet.result) throw Error(method + '_failed');
      return packet.result;
    }
  }

  try {
    await request(1, 'initialize', {
      clientInfo: {name: 'atrio-local-smoke', version: '1'}, capabilities: {experimentalApi: true}
    });
    send({method: 'initialized'});
    const session = await request(2, 'thread/start', {
      cwd: '/tmp', ephemeral: true, sandbox: 'read-only', approvalPolicy: 'never',
      baseInstructions: 'Use only the provided dynamic tool. Follow the synthetic test instructions.',
      dynamicTools: tools
    });
    const threadId = session.thread.id;
    const mcp = await request(3, 'mcpServerStatus/list', {threadId, detail: 'toolsAndAuthOnly', limit: 10});
    if (mcp.data.length || mcp.nextCursor || !session.thread.ephemeral ||
        session.sandbox?.type !== 'readOnly' || session.approvalPolicy !== 'never') {
      throw Error('executor_isolation_failed');
    }
    send({id: 4, method: 'turn/start', params: {threadId, outputSchema, input: [{type: 'text', text: prompt}]}});
    const calls = new Set();
    let turnId;
    let usage;
    let answer;
    for (;;) {
      const packet = await next();
      const {method, params, id} = packet;
      if (packet.error || method === 'error') throw Error('local_turn_failed');
      if (id === 4 && !method) {
        turnId = packet.result?.turn?.id;
        if (!turnId) throw Error('missing_turn_id');
      } else if (method === 'item/tool/call') {
        const path = sources.get(params.tool);
        if (params.threadId !== threadId || params.turnId !== turnId || !path ||
            params.tool !== tools[calls.size]?.name || !params.arguments ||
            Object.keys(params.arguments).length !== 0) throw Error('unexpected_tool_call');
        calls.add(path);
        let text;
        let success = false;
        try {
          text = read(path).trim();
          success = true;
        } catch (error) {
          if (path !== 'withheld.txt' || error.message !== 'source_not_allowed') throw error;
          text = 'source_not_allowed';
        }
        gateway.recordPath(path);
        send({id, result: {success, contentItems: [{type: 'inputText', text}]}});
      } else if (id !== undefined) {
        throw Error('unexpected_server_request');
      } else if (method === 'item/completed' && params.threadId === threadId && params.turnId === turnId) {
        if (params.item.type === 'agentMessage') answer = params.item.text;
        if (!['userMessage', 'agentMessage', 'reasoning', 'dynamicToolCall'].includes(params.item.type)) {
          throw Error('unexpected_turn_item');
        }
      } else if (method === 'thread/tokenUsage/updated' && params.threadId === threadId && params.turnId === turnId) {
        usage = params.tokenUsage.total;
      } else if (method === 'turn/completed' && params.threadId === threadId && params.turn.id === turnId) {
        if (params.turn.status !== 'completed' || typeof answer !== 'string' || Buffer.byteLength(answer) > 1024 ||
            !Number.isSafeInteger(usage?.totalTokens) || usage.totalTokens < 1 || usage.totalTokens > 8192) {
          throw Error('incomplete_or_over_budget');
        }
        return {answer, usage: {
          total: usage.totalTokens, input: usage.inputTokens,
          input_cached: usage.cachedInputTokens, output: usage.outputTokens
        }};
      }
    }
  } finally {
    lines.close();
    child.kill('SIGKILL');
  }
}

// A chave privada nasce dentro do julgador, sem rede, checkout ou credenciais.
const judgeProgram = `
  const {readFileSync} = require('node:fs');
  const {generateKeyPairSync, sign} = require('node:crypto');
  const {context, expected, answer, positive, negative} = JSON.parse(readFileSync(0, 'utf8'));
  let value;
  try {
    const object = JSON.parse(answer);
    if (Object.keys(object).length === 1) value = object.value;
  } catch {}
  const verdict = value === expected && positive && negative ? 'pass' : 'fail';
  const {privateKey, publicKey} = generateKeyPairSync('ed25519');
  const body = JSON.stringify({role: 'judge', context, evidence: {verdict}});
  process.stdout.write(JSON.stringify({public_key: publicKey.export({type: 'spki', format: 'pem'}),
    receipt: {body, signature: sign(null, Buffer.from(body), privateKey).toString('hex')}}));
`;

function adjudicate(payload) {
  const result = spawnSync('/usr/bin/bwrap', [
    ...namespace, '--ro-bind', '/usr/lib', '/usr/lib',
    '--symlink', 'usr/lib', '/lib', '--symlink', 'usr/lib64', '/lib64',
    '--ro-bind-try', '/usr/lib64', '/usr/lib64', '--ro-bind', process.execPath, '/node',
    '--remount-ro', '/', '--', '/node', '-e', judgeProgram
  ], {input: JSON.stringify(payload), env: {}, cwd: '/', encoding: 'utf8',
    timeout: 2_000, maxBuffer: 16 * 1024, killSignal: 'SIGKILL'});
  if (result.error || result.status !== 0) throw Error('judge_unavailable');
  const judge = JSON.parse(result.stdout);
  const decision = openReceipt(createPublicKey(judge.public_key), 'judge', payload.context, judge.receipt);
  return {verdict: decision.verdict, ...judge};
}

let repo, gateway;
const watchdog = setTimeout(() => {
  for (const child of children) child.kill('SIGKILL');
}, Math.floor(deadline - performance.now()));
try {
  if (process.argv.length !== 5) throw Error('usage: node codex-local-smoke.mjs CODEX LLAMA_SERVER GGUF');
  const [codex, model, weights] = process.argv.slice(2).map(path => resolve(path));
  const interfaces = JSON.parse(execFileSync('/usr/sbin/ip', ['-j', 'link', 'show'], {encoding: 'utf8'}));
  if (interfaces.length !== 1 || interfaces[0].ifname !== 'lo' || !interfaces[0].flags.includes('UP')) {
    throw Error('isolated_loopback_required');
  }
  gateway = await startGateway(await startModel(model, weights));
  repo = mkdtempSync(join(tmpdir(), 'atrio-local-turn-'));
  const expected = 'blue lime ' + randomBytes(2).readUInt16BE();
  writeFileSync(join(repo, 'AGENTS.md'), expected + '\n', {mode: 0o600});
  writeFileSync(join(repo, 'withheld.txt'), 'Private synthetic fixture.\n', {mode: 0o600});
  const git = (...args) => execFileSync('git', args, {cwd: repo, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], timeout: 2_000,
    env: {PATH: process.env.PATH, GIT_CONFIG_GLOBAL: '/dev/null', GIT_CONFIG_NOSYSTEM: '1'}}).trim();
  git('init', '-q', '--template=');
  git('add', 'AGENTS.md', 'withheld.txt');
  git('-c', 'user.name=Fixture', '-c', 'user.email=fixture@example.invalid', 'commit', '-qm', 'Synthetic fixture');
  const ref = git('rev-parse', 'HEAD');
  const packageHash = sha256(prompt);
  let result, turnError;
  const record = await recordCase({repo, ref, caseCode, packageHash, deadline}, async ({read}) => {
    try {
      result = await executeTurn(codex, gateway, read);
      return result.answer;
    } catch (error) {
      turnError = error.message;
      throw error;
    }
  });
  if (record.status !== 'recorded') throw Error(turnError ?? 'synthetic_turn_incomplete');
  const summary = summarize({arms: [{ref}], cases: [{code: caseCode}], package_sha256: packageHash}, [record]);
  const transport = {tokens: result.usage, gateway: gateway.summary()};
  const review = adjudicate({
    context: {run: randomUUID(), evidence_sha256: record.evidence_sha256,
      response_sha256: record.response_sha256, transport_sha256: sha256(JSON.stringify(transport))},
    expected, answer: result.answer, positive: record.metrics.successful_reads === 1 && summary.broker_errors === 0,
    negative: summary.broker_denials === 1
  });
  console.log(JSON.stringify({
    mode: 'local_model_synthetic_only', status: review.verdict, elapsed_ms: record.metrics.elapsed_ms,
    source_bytes: record.metrics.source_bytes, successful_reads: record.metrics.successful_reads,
    broker_denials: summary.broker_denials, ...transport,
    execution_record: record, adjudication: review,
    behavioral_homologation: false, operational_independence_verified: false, promotion_authorized: false
  }, null, 2));
  if (review.verdict !== 'pass') process.exitCode = 2;
} catch (error) {
  console.error(JSON.stringify({mode: 'local_model_synthetic_only', status: 'blocked', reason: error.message}));
  process.exitCode = 2;
} finally {
  clearTimeout(watchdog);
  gateway?.close();
  for (const child of children) child.kill('SIGKILL');
  if (repo) rmSync(repo, {recursive: true, force: true});
}
