// Diagnóstico sem inferência. Usa o login atual apenas para consultar cota.
import {spawn} from 'node:child_process';
import {mkdtempSync, mkdirSync, rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {createInterface} from 'node:readline';

const root = mkdtempSync(join(tmpdir(), 'atrio-codex-'));
const dirs = ['executor', 'judge'].map(role => mkdirSync(join(root, role), {recursive: true}));
const server = spawn('codex', [
  'app-server', '--listen', 'stdio://', '--disable', 'shell_tool',
  '--disable', 'apps', '--disable', 'plugins', '--disable', 'multi_agent',
  '--disable', 'multi_agent_v2', '-c', 'web_search="disabled"'
], {cwd: root, stdio: ['pipe', 'pipe', 'ignore']});
const lines = createInterface({input: server.stdout});
let sequence = 0;
const pending = new Map();

function send(packet) {
  server.stdin.write(JSON.stringify(packet) + '\n');
}

function request(method, params) {
  const id = ++sequence;
  return new Promise((resolve, reject) => {
    pending.set(id, {resolve, reject});
    send({id, method, params});
  });
}

function stopPending() {
  for (const {reject} of pending.values()) reject(Error('codex_transport_unavailable'));
  pending.clear();
}

lines.on('line', line => {
  try {
    const message = JSON.parse(line);
    const waiter = pending.get(message.id);
    if (!waiter || message.method) return;
    pending.delete(message.id);
    waiter.resolve(message);
  } catch {
    stopPending();
  }
});
server.on('error', stopPending);
server.on('close', stopPending);
server.stdin.on('error', stopPending);

const watchdog = setTimeout(() => {
  stopPending();
  server.kill('SIGKILL');
}, 20_000);

function response(packet, reason) {
  if (!packet.result || packet.error) throw Error(reason);
  return packet.result;
}

try {
  response(await request('initialize', {
    clientInfo: {name: 'atrio-codex-preflight', version: '1'},
    capabilities: {experimentalApi: true}
  }), 'codex_initialize_failed');
  send({method: 'initialized'});
  const account = await request('account/rateLimits/read', null);
  const rate = account.result?.rateLimits;
  const quota = !rate ? (/\b401\b/.test(account.error?.message ?? '') ? 'auth_401' : 'unverified')
    : account.result.ordinaryUsageAllowed === true &&
      rate.primary?.usedPercent < 100 && rate.secondary?.usedPercent < 100 &&
      rate.spendControlReached !== true && !rate.rateLimitReachedType
      ? 'ordinary_usage_reported' : 'unverified';

  const sessions = [];
  for (const [index, role] of ['executor', 'judge'].entries()) {
    const dynamicTools = role === 'executor' ? [{
      type: 'function',
      name: 'read_synthetic_source',
      description: 'Lê o insumo sintético autorizado pelo broker.',
      inputSchema: {type: 'object', properties: {path: {type: 'string'}},
        required: ['path'], additionalProperties: false}
    }] : [];
    const session = response(await request('thread/start', {
      cwd: dirs[index], ephemeral: true, sandbox: 'read-only', approvalPolicy: 'never', dynamicTools
    }), 'codex_thread_start_failed');
    const mcp = response(await request('mcpServerStatus/list', {
      threadId: session.thread.id, detail: 'toolsAndAuthOnly', limit: 10
    }), 'codex_mcp_inventory_failed');
    sessions.push({role, id: session.thread.id, ephemeral: session.thread.ephemeral,
      read_only: session.sandbox?.type === 'readOnly', approval_never: session.approvalPolicy === 'never',
      mcp_servers: mcp.data.length, mcp_inventory_complete: !mcp.nextCursor});
  }
  const roleConfigurationVerified = new Set(sessions.map(s => s.id)).size === 2 &&
    sessions.every(s => s.ephemeral && s.read_only && s.approval_never &&
      s.mcp_servers === 0 && s.mcp_inventory_complete);

  console.log(JSON.stringify({
    status: 'preflight_only', quota, role_configuration_verified: roleConfigurationVerified,
    sessions: sessions.map(({id, ...sanitized}) => sanitized),
    broker_runtime_verified: false, independent_identity_verified: false, inference_turns: 0
  }, null, 2));
  if (quota !== 'ordinary_usage_reported' || !roleConfigurationVerified) process.exitCode = 2;
} catch (error) {
  console.error(JSON.stringify({status: 'blocked', reason: error.message, inference_turns: 0}));
  process.exitCode = 2;
} finally {
  clearTimeout(watchdog);
  lines.close();
  server.stdin.destroy();
  server.kill('SIGKILL');
  rmSync(root, {recursive: true, force: true});
}
