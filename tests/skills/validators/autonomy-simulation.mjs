import {randomUUID} from 'node:crypto';
import {performance} from 'node:perf_hooks';
import {check} from './candidate-scope.mjs';
import {openReceipt} from './campaign-evidence.mjs';

const sha = value => typeof value === 'string' && /^[a-f0-9]{40}$/.test(value);
const digest = value => typeof value === 'string' && /^[a-f0-9]{64}$/.test(value);
const experiment = 'synthetic_autonomy';
const fingerprint = key => {
  if (key?.type !== 'public' || key.asymmetricKeyType !== 'ed25519') throw Error('invalid_identity');
  return key.export({type: 'spki', format: 'der'}).toString('hex');
};

// A única referência alterada vive neste fechamento. Sem credenciais, escrita Git, PR ou API.
export function createAutonomySimulation({repo, baseline, identities, timeoutMs = 120_000}) {
  if (!sha(baseline)) throw Error('invalid_baseline');
  if (!Number.isSafeInteger(timeoutMs) || timeoutMs < 1 || timeoutMs > 120_000) {
    throw Error('invalid_cycle_timeout');
  }
  const {author, tester, judge} = identities;
  if (new Set([author, tester, judge].map(fingerprint)).size !== 3) throw Error('self_approval');

  let observedBase = baseline;
  let simulatedRef = baseline;
  let attempts = 0;
  let stopped = false;
  let active = null;
  let status = 'idle';
  let reason = null;
  const findings = new Set();

  function finish(nextStatus, why) {
    simulatedRef = active.context.base;
    active = null;
    status = nextStatus;
    reason = why;
  }

  function expire() {
    if (active && performance.now() >= active.deadline) {
      finish(status === 'monitoring' ? 'reverted' : 'blocked', 'deadline');
    }
  }

  function current(context, expectedStatus) {
    expire();
    if (!active || status !== expectedStatus || JSON.stringify(context) !== JSON.stringify(active.context)) {
      throw Error('inactive_or_stale_cycle');
    }
    return active;
  }

  return {
    begin({finding, proposal, permissions}) {
      expire();
      if (stopped) throw Error('simulation_stopped');
      if (active) throw Error('cycle_in_progress');
      if (attempts >= 3) throw Error('cycle_budget');
      if (!digest(finding) || findings.has(finding)) throw Error('invalid_or_duplicate_finding');
      if (proposal?.risk !== 'low' || typeof proposal.target !== 'string' ||
          proposal.target.length > 160 || proposal.rollback !== observedBase) {
        throw Error('invalid_proposal');
      }
      if (!Array.isArray(permissions) || permissions.length !== 1 || permissions[0] !== 'read') {
        throw Error('permission_expansion');
      }
      attempts++;
      findings.add(finding);
      const context = Object.freeze({
        mode: experiment, cycle: randomUUID(), base: observedBase, finding, target: proposal.target
      });
      simulatedRef = context.base;
      active = {context, deadline: performance.now() + timeoutMs};
      status = 'proposed';
      reason = null;
      return context;
    },

    implement(context, head) {
      const cycle = current(context, 'proposed');
      try {
        const scope = check(cycle.context.base, head, repo, cycle.deadline);
        if (scope.target !== cycle.context.target) throw Error('wrong_target');
        cycle.context = Object.freeze({...cycle.context, head});
        current(cycle.context, 'proposed');
      } catch (error) {
        if (active === cycle) finish('blocked', 'scope_check_failed');
        throw error;
      }
      status = 'implemented';
      return cycle.context;
    },

    evaluate(context, testReceipt, reviewReceipt) {
      const cycle = current(context, 'implemented');
      try {
        const test = openReceipt(tester, 'test', cycle.context, testReceipt);
        const review = openReceipt(judge, 'judge', {...cycle.context, test_signature: testReceipt.signature}, reviewReceipt);
        if (test?.status !== 'pass' || test.negative_control !== 'blocked' ||
            review?.status !== 'pass' || review.critical_regression !== false ||
            review.permissions_preserved !== true) {
          throw Error('evaluation_failed');
        }
      } catch (error) {
        finish('blocked', 'evaluation_failed');
        throw error;
      }
      status = 'evaluated';
    },

    promoteSimulation(context) {
      const cycle = current(context, 'evaluated');
      simulatedRef = cycle.context.head;
      status = 'monitoring';
    },

    monitor(context, receipt) {
      const cycle = current(context, 'monitoring');
      try {
        const observation = openReceipt(judge, 'monitor', cycle.context, receipt);
        if (observation?.status !== 'pass' || observation.critical_regression !== false ||
            observation.permissions_preserved !== true) {
          throw Error('monitor_failed');
        }
      } catch (error) {
        finish('reverted', 'monitor_failed');
        throw error;
      }
      // Encerra o exercício após uma coleta. Mantém ambos os SHAs acessíveis no Git.
      finish('completed', null);
    },

    observeBase(ref) {
      if (!sha(ref)) throw Error('invalid_baseline');
      expire();
      if (ref === observedBase) return;
      if (active) finish(status === 'monitoring' ? 'reverted' : 'blocked', 'stale_base');
      observedBase = ref;
    },

    stop() {
      expire();
      stopped = true;
      if (active) finish(status === 'monitoring' ? 'reverted' : 'blocked', 'stopped');
    },

    snapshot() {
      expire();
      return {mode: experiment, status, reason, attempts, stopped, observed_base: observedBase,
        simulated_ref: simulatedRef, promotion_authorized: false};
    }
  };
}
