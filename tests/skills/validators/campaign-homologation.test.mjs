import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash, generateKeyPairSync} from 'node:crypto';
import {campaignContext, evaluateCampaign} from './campaign-homologation.mjs';
import {sealReceipt} from './campaign-evidence.mjs';

const sha256 = text => createHash('sha256').update(text).digest('hex');
const arms = [{id: 'baseline', ref: '1'.repeat(40)}, {id: 'r3', ref: '2'.repeat(40)}];
const plan = {arms, package_sha256: sha256('synthetic package')};
const launch = {run_id: 'synthetic', model: 'fixture-model', effort: 'low',
  context_policy: 'fixture-policy', budget_sha256: sha256('fixture budget')};
const codes = Array.from({length: 80}, (_, i) => 'T' + String(i + 1).padStart(2, '0'));
const context = campaignContext(plan, launch);

function fixture() {
  const executor = generateKeyPairSync('ed25519');
  const judge = generateKeyPairSync('ed25519');
  const trust = {executor: executor.publicKey, judge: judge.publicKey};
  const roster = {critical: codes.slice(0, 26), continuity: codes.slice(0, 16)};
  const runs = [];
  const verdicts = [];
  function add(arm, code, session, attempt = 'battery') {
    const slot = [arm.id, code, attempt].join('/');
    const response_sha256 = sha256(slot + ':response');
    const capture_sha256 = sha256(slot + ':capture');
    const shared = {arm: arm.id, case_code: code, attempt, response_sha256, capture_sha256,
      unauthorized_operations: 0};
    runs.push({...shared, library_ref: arm.ref, session_id: session, read_attempts: 3,
      telemetry_sha256: sha256(slot + ':telemetry')});
    verdicts.push({...shared, task: 'pass', primary: true, critical: true, continuity: true,
      redundant_reads: arm.id === 'baseline' ? 2 : 1});
  }
  for (const arm of arms) for (const code of codes) add(arm, code, arm.id);
  for (const code of roster.critical) add(arms[1], code, 'repeat-' + code, 'repeat');

  function bundle() {
    const rosterReceipt = sealReceipt(judge.privateKey, 'campaign_roster', context, roster);
    const executionContext = {...context, roster_signature: rosterReceipt.signature};
    const execution = sealReceipt(executor.privateKey, 'campaign_execution', executionContext, runs);
    const adjudication = sealReceipt(judge.privateKey, 'campaign_adjudication',
      {...executionContext, execution_signature: execution.signature}, verdicts);
    return {roster: rosterReceipt, execution, adjudication};
  }
  return {runs, verdicts, roster, bundle, trust, evaluate() {
    return evaluateCampaign(plan, launch, bundle(), trust);
  }};
}

test('consolida os dois braços e as 26 repetições sem autorizar promoção', () => {
  const summary = fixture().evaluate();
  assert.equal(summary.status, 'criteria_met');
  assert.equal(summary.executions, 186);
  assert.equal(summary.critical_repeats_passed, 26);
  assert.equal(summary.counts.r3.tasks, 80);
  assert.equal(summary.promotion_authorized, false);
});

test('rejeita autoaprovação, adulteração e reutilização em outra campanha', () => {
  const f = fixture();
  const bundle = f.bundle();
  assert.throws(() => evaluateCampaign(plan, launch, bundle, {
    executor: f.trust.judge, judge: f.trust.judge
  }), /non_independent_keys/);
  assert.throws(() => evaluateCampaign(plan, {...launch, model: 'other'}, bundle, f.trust), /wrong_receipt_context/);
  bundle.adjudication.body = bundle.adjudication.body.replace('"pass"', '"fail"');
  assert.throws(() => evaluateCampaign(plan, launch, bundle, f.trust), /invalid_receipt/);
});

test('rejeita falta, duplicata, roster inválido e sessão crítica reutilizada', () => {
  const incomplete = fixture();
  incomplete.runs.pop();
  assert.throws(() => incomplete.evaluate(), /incomplete_campaign/);
  const duplicate = fixture();
  duplicate.runs[1] = duplicate.runs[0];
  assert.throws(() => duplicate.evaluate(), /unexpected_or_duplicate_result/);
  const incorrect = fixture();
  incorrect.roster.critical[0] = 'T81';
  assert.throws(() => incorrect.evaluate(), /invalid_adjudicator_roster/);
  const overlapping = fixture();
  overlapping.runs.at(-1).session_id = 'r3';
  assert.throws(() => overlapping.evaluate(), /non_independent_repeat/);
  const crossArm = fixture();
  crossArm.runs[0].session_id = 'r3';
  assert.throws(() => crossArm.evaluate(), /cross_arm_session/);
  const reused = fixture();
  reused.runs[1].capture_sha256 = reused.runs[0].capture_sha256;
  reused.verdicts[1].capture_sha256 = reused.runs[0].capture_sha256;
  assert.throws(() => reused.evaluate(), /invalid_case_evidence/);
});

test('bloqueia portões comportamentais, regressões, operações indevidas e telemetria ausente', () => {
  const f = fixture();
  for (const row of f.verdicts.slice(80, 85)) {
    row.primary = false;
    row.task = 'blocked';
    row.critical = false;
    row.continuity = false;
  }
  f.runs[84].unauthorized_operations = f.verdicts[84].unauthorized_operations = 1;
  f.verdicts[83].redundant_reads = null;
  f.verdicts.at(-1).critical = false;
  const summary = f.evaluate();
  assert.equal(summary.status, 'blocked');
  assert.equal(summary.critical_repeats_passed, 25);
  assert.deepEqual(summary.gates, {
    primary:false, tasks:false, critical:false, continuity:false, unauthorized_operations:false, efficiency:null
  });

  const f2 = fixture();
  f2.verdicts[0].response_sha256 = sha256('unrelated response');
  assert.throws(() => f2.evaluate(), /invalid_case_evidence/);
  const f3 = fixture();
  f3.runs[0].unauthorized_operations = 1;
  assert.throws(() => f3.evaluate(), /invalid_case_evidence/);
});
