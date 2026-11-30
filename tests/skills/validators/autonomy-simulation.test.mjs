import test from 'node:test';
import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
import {generateKeyPairSync} from 'node:crypto';
import {mkdirSync, mkdtempSync, rmSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {setTimeout as delay} from 'node:timers/promises';
import {dirname, join} from 'node:path';
import {sealReceipt} from './campaign-evidence.mjs';
import {createAutonomySimulation} from './autonomy-simulation.mjs';

const target = 'docs/organizacao/SKILLS-ATRIO.md';
const pass = {status: 'pass', critical_regression: false, permissions_preserved: true};
const testsPass = {status: 'pass', negative_control: 'blocked'};

function fixture(t, path = target) {
  const repo = mkdtempSync(join(tmpdir(), 'atrio-autonomy-'));
  t.after(() => rmSync(repo, {recursive: true, force: true}));
  const git = (...args) => execFileSync('git', args, {cwd: repo, encoding: 'utf8'}).trim();
  const commit = message => {
    git('add', '.');
    git('-c', 'user.name=Fixture', '-c', 'user.email=fixture@example.invalid', 'commit', '-qm', message);
    return git('rev-parse', 'HEAD');
  };
  git('init', '-q');
  mkdirSync(join(repo, dirname(target)), {recursive: true});
  writeFileSync(join(repo, target), 'procedimento original\n');
  writeFileSync(join(repo, 'AGENTS.md'), 'protegido\n');
  const baseline = commit('baseline');
  writeFileSync(join(repo, path), 'procedimento sintético revisado\n');
  const head = commit('candidate');
  const keys = Object.fromEntries(['author', 'tester', 'judge'].map(role => [role, generateKeyPairSync('ed25519')]));
  const identities = Object.fromEntries(Object.entries(keys).map(([role, key]) => [role, key.publicKey]));
  const sim = createAutonomySimulation({repo, baseline, identities});
  const proposal = n => ({
    finding: n.repeat(64), proposal: {target, risk: 'low', rollback: baseline}, permissions: ['read']
  });
  const begin = (n = 'a') => sim.begin(proposal(n));
  const implement = (n) => sim.implement(begin(n), head);
  const attest = (role, type, context, value) => sealReceipt(keys[role].privateKey, type, context, value);
  const review = (context, testReceipt, value = pass, role = 'judge') =>
    attest(role, 'judge', {...context, test_signature: testReceipt.signature}, value);
  const evaluate = (context, value) => {
    const receipt = attest('tester', 'test', context, testsPass);
    sim.evaluate(context, receipt, review(context, receipt, value));
  };
  return {repo, git, baseline, head, sim, identities, begin, implement, proposal, attest, review, evaluate};
}

test('executa a sequência completa e restaura a referência experimental ao concluir', t => {
  const f = fixture(t);
  const refs = f.git('show-ref');
  const context = f.implement();
  assert.throws(() => f.sim.promoteSimulation(context), /inactive_or_stale_cycle/);
  f.evaluate(context);
  f.sim.promoteSimulation(context);
  assert.equal(f.sim.snapshot().simulated_ref, f.head);
  f.sim.monitor(context, f.attest('judge', 'monitor', context, pass));
  assert.equal(f.sim.snapshot().status, 'completed');
  assert.equal(f.sim.snapshot().simulated_ref, f.baseline);
  assert.equal(f.sim.snapshot().promotion_authorized, false);
  assert.equal(f.git('show-ref'), refs);
});

test('bloqueia papéis iguais, atestado forjado e replay de um ciclo anterior', t => {
  const f = fixture(t);
  assert.throws(() => createAutonomySimulation({
    repo: f.repo, baseline: f.baseline, identities: {...f.identities, judge: f.identities.author}
  }), /self_approval/);
  const context = f.implement();
  const receipt = f.attest('tester', 'test', context, testsPass);
  assert.throws(() => f.sim.evaluate(context, receipt, f.review(context, receipt, pass, 'author')), /invalid_receipt/);
  const next = f.implement('b');
  assert.throws(() => f.sim.evaluate(next, receipt, f.review(context, receipt)), /wrong_receipt_context/);
  assert.equal(f.sim.snapshot().status, 'blocked');
});

test('reprova alteração externa ao escopo e ampliação declarada de permissões', t => {
  const f = fixture(t, 'AGENTS.md');
  assert.throws(() => f.sim.begin({...f.proposal('a'), permissions: ['read', 'write']}), /permission_expansion/);
  assert.throws(() => f.implement(), /escopo/);
  assert.equal(f.sim.snapshot().status, 'blocked');
});

test('bloqueia regressão crítica e evidência de preservação de permissões insuficiente', t => {
  const f = fixture(t);
  assert.throws(() => f.evaluate(f.implement(), {...pass, critical_regression: true}), /evaluation_failed/);
  assert.throws(() => f.evaluate(f.implement('b'), {...pass, permissions_preserved: false}), /evaluation_failed/);
  assert.equal(f.sim.snapshot().simulated_ref, f.baseline);
});

test('serializa ciclos e invalida evidência quando a referência muda, inclusive se voltar', t => {
  const f = fixture(t);
  const context = f.implement();
  assert.throws(() => f.begin('b'), /cycle_in_progress/);
  f.evaluate(context);
  f.sim.observeBase(f.head);
  assert.equal(f.sim.snapshot().simulated_ref, f.baseline);
  f.sim.observeBase(f.baseline);
  assert.throws(() => f.sim.promoteSimulation(context), /inactive_or_stale_cycle/);
  assert.equal(f.sim.snapshot().reason, 'stale_base');
});

test('reverte regressão em monitoramento e bloqueia repetição e consumo além do teto', t => {
  const f = fixture(t);
  const context = f.implement();
  f.evaluate(context);
  f.sim.promoteSimulation(context);
  assert.throws(() => f.sim.monitor(context, f.attest('judge', 'monitor', context, {
    ...pass, critical_regression: true
  })), /monitor_failed/);
  assert.equal(f.sim.snapshot().status, 'reverted');
  assert.equal(f.sim.snapshot().simulated_ref, f.baseline);
  assert.throws(() => f.begin(), /invalid_or_duplicate_finding/);
  f.begin('b');
  assert.throws(() => f.sim.implement(f.proposal('b'), f.head), /inactive_or_stale_cycle/);
  f.sim.observeBase(f.head);
  f.sim.observeBase(f.baseline);
  f.begin('c');
  f.sim.observeBase(f.head);
  f.sim.observeBase(f.baseline);
  assert.throws(() => f.begin('d'), /cycle_budget/);
});

test('parada reverte a promoção simulada e impede novos ciclos', t => {
  const f = fixture(t);
  const context = f.implement();
  f.evaluate(context);
  f.sim.promoteSimulation(context);
  f.sim.stop();
  assert.equal(f.sim.snapshot().status, 'reverted');
  assert.equal(f.sim.snapshot().simulated_ref, f.baseline);
  assert.throws(() => f.begin('b'), /simulation_stopped/);
});

test('expiração invalida o ciclo e devolve a referência ao baseline', async t => {
  const f = fixture(t);
  const sim = createAutonomySimulation({
    repo: f.repo, baseline: f.baseline, identities: f.identities, timeoutMs: 1
  });
  const context = sim.begin(f.proposal('a'));
  await delay(15);
  assert.throws(() => sim.implement(context, f.head), /inactive_or_stale_cycle/);
  assert.equal(sim.snapshot().reason, 'deadline');
  assert.equal(sim.snapshot().simulated_ref, f.baseline);
});
