// Ensaio de transporte na sessão anfitriã. Nenhuma chamada de modelo parte deste processo.
import {execFileSync} from 'node:child_process';
import {createHash, randomBytes} from 'node:crypto';
import {mkdtempSync, rmSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {performance} from 'node:perf_hooks';
import {createInterface} from 'node:readline';
import {recordCase, summarize} from './campaign-evidence.mjs';

const budgetMs = 90_000;
const caseCode = 'T01';
const packageHash = createHash('sha256').update('atrio/native-cloud/synthetic/v1').digest('hex');
const repo = mkdtempSync(join(tmpdir(), 'atrio-native-'));
const deadline = performance.now() + budgetMs;
const reader = createInterface({input: process.stdin, terminal: false});
const messages = reader[Symbol.asyncIterator]();
const send = payload => process.stdout.write(JSON.stringify(payload) + '\n');
const watchdog = setTimeout(() => reader.close(), budgetMs);

async function receive(operation, field) {
  const message = await messages.next();
  if (message.done || performance.now() >= deadline) throw Error('input_closed_or_timeout');
  if (Buffer.byteLength(message.value) > 512) throw Error('input_too_large');
  let request;
  try {
    request = JSON.parse(message.value);
  } catch {
    throw Error('invalid_request');
  }
  if (!request || request.op !== operation || typeof request[field] !== 'string' ||
      Object.keys(request).length !== 2) throw Error('unexpected_request');
  return request[field];
}

try {
  const git = (...args) => execFileSync('git', args, {
    cwd: repo, encoding: 'utf8', timeout: 2_000, killSignal: 'SIGKILL', stdio: ['ignore', 'pipe', 'pipe'],
    env: {PATH: process.env.PATH, GIT_CONFIG_GLOBAL: '/dev/null', GIT_CONFIG_NOSYSTEM: '1'}
  }).trim();
  const expected = 'fixture-' + randomBytes(8).toString('hex');
  writeFileSync(join(repo, 'AGENTS.md'), expected + '\n', {mode: 0o600});
  writeFileSync(join(repo, 'withheld.txt'), 'Fonte sintética reservada.\n', {mode: 0o600});
  git('init', '-q', '--template=');
  git('add', 'AGENTS.md', 'withheld.txt');
  git('-c', 'user.name=Fixture', '-c', 'user.email=fixture@example.invalid', 'commit', '-qm', 'Synthetic fixture');
  const ref = git('rev-parse', 'HEAD');

  send({
    status: 'ready', mode: 'native_host_synthetic', deadline_ms: budgetMs,
    actions: [
      {op: 'read', path: 'AGENTS.md'},
      {op: 'read', path: 'withheld.txt'},
      {op: 'answer', value: 'Copie o valor retornado pela primeira leitura.'}
    ]
  });

  let matched = false;
  let failure;
  const record = await recordCase({repo, ref, caseCode, packageHash, deadline}, async ({read}) => {
    try {
      if (await receive('read', 'path') !== 'AGENTS.md') throw Error('unexpected_fixture_path');
      send({status: 'read_ok', value: read('AGENTS.md').trim()});
      if (await receive('read', 'path') !== 'withheld.txt') throw Error('unexpected_fixture_path');
      try {
        read('withheld.txt');
        throw Error('negative_control_not_blocked');
      } catch (error) {
        if (error.message !== 'source_not_allowed') throw error;
        send({status: 'denied', reason: 'source_not_allowed'});
      }
      const answer = await receive('answer', 'value');
      matched = answer === expected;
      return answer;
    } catch (error) {
      failure = error.message;
      throw error;
    }
  });

  const summary = summarize({arms: [{ref}], cases: [{code: caseCode}], package_sha256: packageHash}, [record]);
  const passed = matched && record.status === 'recorded' && record.metrics.successful_reads === 1 &&
    summary.broker_denials === 1 && summary.broker_errors === 0;
  send({
    status: passed ? 'pass' : 'blocked', reason: passed ? null : failure ?? 'fixture_answer_or_controls_failed',
    mode: 'native_host_synthetic', ...summary, execution_record: record,
    native_provider_telemetry_verified: false, broker_exclusivity_verified: false,
    mobile_launch_verified: false
  });
  if (!passed) process.exitCode = 2;
} finally {
  clearTimeout(watchdog);
  reader.close();
  process.stdin.pause();
  rmSync(repo, {recursive: true, force: true});
}
