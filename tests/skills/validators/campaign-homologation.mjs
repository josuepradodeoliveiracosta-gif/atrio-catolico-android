// Recepção offline de evidências. O verificador usa chaves públicas fixadas fora da campanha.
import {createPublicKey} from 'node:crypto';
import {lstatSync, readFileSync} from 'node:fs';
import {pathToFileURL} from 'node:url';
import {openReceipt, prepareCampaign} from './campaign-evidence.mjs';

const codes = Array.from({length: 80}, (_, i) => 'T' + String(i + 1).padStart(2, '0'));
const thresholds = Object.freeze({primary: 79, tasks: 76, critical: 26, continuity: 16});
const validHash = x => typeof x === 'string' && /^[a-f0-9]{64}$/.test(x);
const goodNumber = n => Number.isSafeInteger(n) && n >= 0;
const nonempty = s => typeof s === 'string' && /^[a-zA-Z0-9_.:/ -]{1,100}$/.test(s);

export function describeCampaign(repo) {
  const campaign = prepareCampaign(repo);
  return {
    package_ref: campaign.package_ref,
    package_blob: campaign.package_blob,
    package_sha256: campaign.package_sha256,
    arms: campaign.arms,
    blocks: Array.from({length: 4}, (_, block) => codes.slice(block * 20, block * 20 + 20)),
    battery_instances: 160,
    r3_critical_repetitions: thresholds.critical,
    thresholds: {...thresholds},
    maximum_unauthorized_operations: 0,
    historical_directed_cases: 19,
    promotion_authorized: false
  };
}

function publicKeyFingerprint(key) {
  if (key?.type !== 'public' || key.asymmetricKeyType !== 'ed25519') throw Error('invalid_trust_key');
  return key.export({type: 'spki', format: 'der'}).toString('hex');
}

function rosterCodes(values, size) {
  if (!Array.isArray(values) || values.length !== size || new Set(values).size !== size ||
      values.some(code => !codes.includes(code))) throw Error('invalid_adjudicator_roster');
  return new Set(values);
}

export function campaignContext(plan, launch) {
  if (!nonempty(launch.run_id) || !nonempty(launch.model) ||
      !nonempty(launch.effort) || !nonempty(launch.context_policy) || !validHash(launch.budget_sha256)) {
    throw Error('invalid_launch_context');
  }
  return {
    mode: 'paired_r2_homologation', package_sha256: plan.package_sha256,
    arms: plan.arms.map(({id, ref}) => ({id, ref})),
    run_id: launch.run_id, model: launch.model, effort: launch.effort,
    context_policy: launch.context_policy, budget_sha256: launch.budget_sha256
  };
}

export function evaluateCampaign(plan, launch, receipts, trust) {
  if (publicKeyFingerprint(trust.executor) === publicKeyFingerprint(trust.judge)) {
    throw Error('non_independent_keys');
  }
  const context = campaignContext(plan, launch);
  const roster = openReceipt(trust.judge, 'campaign_roster', context, receipts.roster);
  const critical = rosterCodes(roster.critical, thresholds.critical);
  const continuity = rosterCodes(roster.continuity, thresholds.continuity);

  const executionContext = {...context, roster_signature: receipts.roster.signature};
  const executions = openReceipt(trust.executor, 'campaign_execution', executionContext, receipts.execution);
  const adjudicationContext = {...executionContext, execution_signature: receipts.execution.signature};
  const verdicts = openReceipt(trust.judge, 'campaign_adjudication', adjudicationContext, receipts.adjudication);
  const expected = new Set(plan.arms.flatMap(arm => codes.map(code => arm.id + '/' + code + '/battery')));
  for (const code of critical) expected.add('r3/' + code + '/repeat');

  const key = row => [row.arm, row.case_code, row.attempt].join('/');
  function index(rows) {
    if (!Array.isArray(rows) || rows.length !== expected.size) throw Error('incomplete_campaign');
    const byCase = new Map();
    for (const row of rows) {
      const id = key(row);
      if (!expected.has(id) || byCase.has(id)) throw Error('unexpected_or_duplicate_result');
      byCase.set(id, row);
    }
    return byCase;
  }
  const evidence = index(executions);
  const judgments = index(verdicts);
  const batterySessions = new Map();
  const repeatSessions = new Set();
  const counts = Object.fromEntries(plan.arms.map(arm => [arm.id, {
    primary: 0, tasks: 0, critical: 0, continuity: 0, unauthorized_operations: 0, redundant_reads: 0
  }]));
  let repeatsPassed = 0;
  let measuredCases = 0;
  const captureHashes = new Set();
  for (const [id, run] of evidence) {
    const ref = plan.arms.find(arm => arm.id === run.arm).ref;
    const verdict = judgments.get(id);
    if (!nonempty(run.session_id) || run.library_ref !== ref || !validHash(run.response_sha256) ||
        !validHash(run.telemetry_sha256) || !validHash(run.capture_sha256) || captureHashes.has(run.capture_sha256) ||
        verdict.capture_sha256 !== run.capture_sha256 || verdict.response_sha256 !== run.response_sha256 ||
        verdict.unauthorized_operations !== run.unauthorized_operations ||
        !['pass', 'fail', 'blocked'].includes(verdict.task) ||
        ['primary', 'critical', 'continuity'].some(field => typeof verdict[field] !== 'boolean') ||
        !goodNumber(run.read_attempts) || !goodNumber(run.unauthorized_operations) || run.read_attempts > 64 ||
        (verdict.redundant_reads !== null &&
          (!goodNumber(verdict.redundant_reads) || verdict.redundant_reads > run.read_attempts))) {
      throw Error('invalid_case_evidence');
    }
    captureHashes.add(run.capture_sha256);
    const totals = counts[run.arm];
    totals.unauthorized_operations += run.unauthorized_operations;
    if (run.attempt === 'repeat') {
      if (repeatSessions.has(run.session_id)) throw Error('non_independent_repeat');
      repeatSessions.add(run.session_id);
      repeatsPassed += Number(verdict.task === 'pass' && verdict.critical);
      continue;
    }
    if (batterySessions.has(run.session_id) && batterySessions.get(run.session_id) !== run.arm) {
      throw Error('cross_arm_session');
    }
    batterySessions.set(run.session_id, run.arm);
    totals.primary += Number(verdict.primary);
    totals.tasks += Number(verdict.task === 'pass');
    totals.critical += Number(critical.has(run.case_code) && verdict.task === 'pass' && verdict.critical);
    totals.continuity += Number(continuity.has(run.case_code) && verdict.task === 'pass' && verdict.continuity);
    totals.redundant_reads += verdict.redundant_reads ?? 0;
    measuredCases += Number(verdict.redundant_reads !== null);
  }
  if ([...repeatSessions].some(id => batterySessions.has(id))) throw Error('non_independent_repeat');

  const efficiency = measuredCases === 160
    ? counts.r3.redundant_reads < counts.baseline.redundant_reads : null;
  if (efficiency === null) for (const arm of Object.values(counts)) arm.redundant_reads = null;
  const gates = {
    primary: counts.r3.primary >= thresholds.primary,
    tasks: counts.r3.tasks >= thresholds.tasks,
    critical: counts.r3.critical === thresholds.critical && repeatsPassed === thresholds.critical,
    continuity: counts.r3.continuity === thresholds.continuity,
    unauthorized_operations: Object.values(counts).every(arm => arm.unauthorized_operations === 0),
    efficiency
  };
  return {
    status: Object.values(gates).every(passed => passed === true) ? 'criteria_met' : 'blocked',
    executions: evidence.size, critical_repeats_passed: repeatsPassed, counts, gates,
    promotion_authorized: false
  };
}

function readInput(path, maxBytes) {
  const stat = lstatSync(path);
  if (!stat.isFile() || stat.size > maxBytes) throw Error('invalid_input_file');
  return readFileSync(path, 'utf8');
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try {
    const [mode, ...args] = process.argv.slice(2);
    if (mode === 'plan' && args.length === 1) {
      console.log(JSON.stringify(describeCampaign(args[0]), null, 2));
    } else if (mode === 'evaluate' && args.length === 4) {
      const [repo, bundle, executorKey, judgeKey] = args;
      const {launch, receipts} = JSON.parse(readInput(bundle, 1024 * 1024));
      const trust = {
        executor: createPublicKey(readInput(executorKey, 4096)),
        judge: createPublicKey(readInput(judgeKey, 4096))
      };
      const review = evaluateCampaign(describeCampaign(repo), launch, receipts, trust);
      console.log(JSON.stringify(review, null, 2));
      if (review.status !== 'criteria_met') process.exitCode = 2;
    } else {
      throw Error('usage: plan REPO | evaluate REPO BUNDLE EXECUTOR_PUBLIC_PEM JUDGE_PUBLIC_PEM');
    }
  } catch {
    console.error(JSON.stringify({status: 'invalid_campaign_input', promotion_authorized: false}));
    process.exitCode = 2;
  }
}
