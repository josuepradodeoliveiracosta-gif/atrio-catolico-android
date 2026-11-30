import test from 'node:test';
import assert from 'node:assert/strict';
import {spawnSync} from 'node:child_process';
import {fileURLToPath} from 'node:url';
import {mkdtempSync, mkdirSync, rmSync, symlinkSync, writeFileSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {createHash, generateKeyPairSync} from 'node:crypto';
import {auditCampaignArchive, campaignContext, describeCampaign, evaluateCampaign} from './campaign-homologation.mjs';
import {recordCase, sealReceipt} from './campaign-evidence.mjs';

const sha256 = text => createHash('sha256').update(text).digest('hex');
const arms = [{id: 'baseline', ref: '1'.repeat(40)}, {id: 'r3', ref: '2'.repeat(40)}];
const plan = {arms, package_sha256: sha256('synthetic package')};
const launch = {run_id: 'synthetic', model: 'fixture-model', effort: 'low',
  context_policy: 'fixture-policy', budget_sha256: sha256('fixture budget')};
const codes = Array.from({length: 80}, (_, i) => 'T' + String(i + 1).padStart(2, '0'));
function fixture(testPlan = plan) {
  const context = campaignContext(testPlan, launch);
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
  for (const arm of testPlan.arms) for (const code of codes) add(arm, code, arm.id);
  for (const code of roster.critical) add(testPlan.arms[1], code, 'repeat-' + code, 'repeat');

  function bundle() {
    const rosterReceipt = sealReceipt(judge.privateKey, 'campaign_roster', context, roster);
    const executionContext = {...context, roster_signature: rosterReceipt.signature};
    const execution = sealReceipt(executor.privateKey, 'campaign_execution', executionContext, runs);
    const adjudication = sealReceipt(judge.privateKey, 'campaign_adjudication',
      {...executionContext, execution_signature: execution.signature}, verdicts);
    return {roster: rosterReceipt, execution, adjudication};
  }
  return {runs, verdicts, roster, bundle, trust, evaluate() {
    return evaluateCampaign(testPlan, launch, bundle(), trust);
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

test('audita 186 capturas no disco e bloqueia alteração, falta de eventos e link simbólico', async t => {
  const dir = mkdtempSync(join(tmpdir(), 'atrio-archive-'));
  t.after(() => rmSync(dir, {recursive: true, force: true}));
  const repo = fileURLToPath(new URL('../../../', import.meta.url));
  const actualPlan = describeCampaign(repo);
  const f = fixture(actualPlan);
  for (const [i, run] of f.runs.entries()) {
    const slot = join(dir, run.arm, run.case_code, run.attempt);
    mkdirSync(slot, {recursive: true});
    const response = 'Synthetic response ' + i;
    const broker_record = await recordCase({
      ref: run.library_ref, caseCode: run.case_code, packageHash: actualPlan.package_sha256
    }, () => response);
    const turn_id = run.attempt === 'battery' ? 'block-' + Math.floor(i / 20) : 'repeat-turn';
    const telemetry = JSON.stringify({
      session_id: run.session_id, turn_id, model: launch.model, events: [{type: 'synthetic_fixture_event'}]
    });
    const capture = JSON.stringify({
      run_id: launch.run_id, arm: run.arm, attempt: run.attempt, session_id: run.session_id,
      turn_id, unauthorized_operations: 0, broker_record
    });
    writeFileSync(join(slot, 'response.txt'), response);
    writeFileSync(join(slot, 'telemetry.json'), telemetry);
    writeFileSync(join(slot, 'capture.json'), capture);
    Object.assign(run, {
      response_sha256: sha256(response), telemetry_sha256: sha256(telemetry), capture_sha256: sha256(capture),
      read_attempts: broker_record.metrics.read_attempts
    });
    Object.assign(f.verdicts[i], {
      response_sha256: run.response_sha256, capture_sha256: run.capture_sha256, redundant_reads: 0
    });
  }
  const signed = f.bundle();
  assert.deepEqual(auditCampaignArchive(actualPlan, launch, signed, f.trust, dir), {
    status: 'capture_integrity_verified', captures: 186, promotion_authorized: false
  });
  assert.equal(evaluateCampaign(actualPlan, launch, signed, f.trust).gates.efficiency, false);
  const bundle = join(dir, 'bundle.json');
  const executor = join(dir, 'executor.pem');
  const judge = join(dir, 'judge.pem');
  const script = fileURLToPath(new URL('./campaign-homologation.mjs', import.meta.url));
  writeFileSync(bundle, JSON.stringify({launch, receipts: signed}));
  writeFileSync(executor, f.trust.executor.export({type: 'spki', format: 'pem'}));
  writeFileSync(judge, f.trust.judge.export({type: 'spki', format: 'pem'}));
  const runCli = mode => spawnSync(process.execPath, [script, mode, repo, bundle, executor, judge, dir], {
    encoding: 'utf8', timeout: 10_000
  });
  const intake = runCli('audit-archive');
  assert.equal(intake.status, 0, intake.stderr);
  assert.equal(JSON.parse(intake.stdout).captures, 186);
  const evaluation = runCli('evaluate');
  assert.equal(evaluation.status, 2, evaluation.stderr);
  assert.equal(JSON.parse(evaluation.stdout).archive_captures_verified, 186);
  assert.equal(JSON.parse(evaluation.stdout).status, 'blocked');

  const slot = join(dir, 'baseline', 'T01', 'battery');
  const response = join(slot, 'response.txt');
  writeFileSync(response, 'tampered response');
  assert.throws(() => auditCampaignArchive(actualPlan, launch, signed, f.trust, dir), /archive_hash_mismatch/);
  writeFileSync(response, 'Synthetic response 0');
  const empty = JSON.stringify({session_id: 'baseline', turn_id: 'block-0', events: []});
  writeFileSync(join(slot, 'telemetry.json'), empty);
  f.runs[0].telemetry_sha256 = sha256(empty);
  assert.throws(() => auditCampaignArchive(actualPlan, launch, f.bundle(), f.trust, dir), /missing_transport_events/);
  rmSync(response);
  symlinkSync(join(dir, 'baseline', 'T02', 'battery', 'response.txt'), response);
  assert.throws(() => auditCampaignArchive(actualPlan, launch, signed, f.trust, dir), /ELOOP/);
});
