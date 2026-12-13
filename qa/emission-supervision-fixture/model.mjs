// Inert QA fixture only. No adapters, transport, persistent state or signing.
const roundPattern = /^fixture-round-[a-z0-9-]{1,24}$(?![\s\S])/;
const runPattern = /^fixture-run-[a-z0-9-]{1,24}$(?![\s\S])/;
const candidatePattern = /^fixture-candidate-[a-z0-9-]{1,24}$(?![\s\S])/;
const maxTtlMs = 5 * 60 * 1000;
const witnesses = new WeakMap();
const ledgers = new WeakMap();

const result = (status) => Object.freeze({ status });
const millis = (value) => Number.isSafeInteger(value) && value >= 0;

function validate(input, now) {
  if (!input || typeof input !== 'object') return null;
  const { round, run, candidate, attempt, expiresAt } = input;
  if (typeof round !== 'string' || !roundPattern.test(round)
      || typeof run !== 'string' || !runPattern.test(run)
      || typeof candidate !== 'string' || !candidatePattern.test(candidate)
      || attempt !== 1 || !millis(expiresAt)
      || expiresAt <= now || expiresAt - now > maxTtlMs) return null;
  return Object.freeze({ round, run, candidate, attempt, expiresAt });
}

export function newSyntheticWitness() {
  // The ledger cannot access or reset these maps. They are not durable.
  const byRound = new Map();
  const byRun = new Set();
  let sequence = 0;
  let highWaterTime = -1;
  let clockFailed = false;
  let available = true;
  const fixture = Object.freeze({
    setAvailable(value) { available = value === true; },
    snapshot() {
      return [...byRound.values()].map(({ receipt, claimed }) => ({ ...receipt, claimed }));
    },
  });
  witnesses.set(fixture, {
    observe(now) {
      if (!available) return result('WITNESS_UNAVAILABLE');
      if (clockFailed || now < highWaterTime) {
        clockFailed = true;
        return result('CLOCK_INVALID');
      }
      highWaterTime = now;
      return result('TIME_OBSERVED');
    },
    consume(request) {
      if (!available || !Number.isSafeInteger(sequence + 1)) return result('WITNESS_UNAVAILABLE');
      if (byRound.has(request.round) || byRun.has(request.run)) return result('ALREADY_CONSUMED');
      const receipt = Object.freeze({ ...request, sequence: ++sequence });
      byRound.set(request.round, { receipt, claimed: false });
      byRun.add(request.run);
      return Object.freeze({ status: 'CONSUMED', receipt });
    },
    claim(request, receipt) {
      if (!available) return result('WITNESS_UNAVAILABLE');
      const entry = byRound.get(request.round);
      // Object identity models a trusted fixture handoff, not cryptography.
      if (!entry || entry.receipt !== receipt) return result('WITNESS_MISMATCH');
      for (const key of ['round', 'run', 'candidate', 'attempt', 'expiresAt']) {
        if (receipt[key] !== request[key]) return result('WITNESS_MISMATCH');
      }
      if (entry.claimed) return result('ALREADY_CLAIMED');
      entry.claimed = true;
      return result('CLAIMED');
    },
  });
  return fixture;
}

export function newSyntheticLedger() {
  const entries = new Map();
  const usedRuns = new Set();
  let mode = 'normal';
  const fixture = Object.freeze({
    setMode(value) { mode = value; },
    snapshot() { return [...entries.values()].map((item) => ({ ...item })); },
  });
  ledgers.set(fixture, {
    record(request, sequence) {
      if (mode !== 'normal' && mode !== 'uncertain-after-record') return result('LEDGER_UNAVAILABLE');
      if (entries.has(request.round) || usedRuns.has(request.run)) return result('LEDGER_COLLISION');
      entries.set(request.round, Object.freeze({ ...request, sequence }));
      usedRuns.add(request.run);
      return result(mode === 'uncertain-after-record' ? 'LEDGER_UNCERTAIN' : 'RECORDED_SYNTHETIC_ONLY');
    },
  });
  return fixture;
}

export function newSupervisionFixture({ enabled, witness, ledger, clock } = {}) {
  const witnessPort = witnesses.get(witness);
  const ledgerPort = ledgers.get(ledger);
  let clockFailed = false;

  function gate(input) {
    if (enabled !== true) return result('DISABLED');
    if (!witnessPort || !ledgerPort) return result('DEPENDENCY_MISSING');
    if (clockFailed || typeof clock !== 'function') return result('CLOCK_INVALID');
    let now;
    try { now = clock(); } catch { clockFailed = true; return result('CLOCK_INVALID'); }
    if (!millis(now)) {
      clockFailed = true;
      return result('CLOCK_INVALID');
    }
    const observation = witnessPort.observe(now);
    if (observation.status !== 'TIME_OBSERVED') return observation;
    let request;
    try { request = validate(input, now); } catch { return result('REQUEST_DENIED'); }
    return request ? { request } : result('REQUEST_DENIED');
  }

  return Object.freeze({
    consume(input) {
      const check = gate(input);
      if (!check.request) return check;
      return witnessPort.consume(check.request);
    },
    reserve(input, receipt) {
      const check = gate(input);
      if (!check.request) return check;
      const claim = witnessPort.claim(check.request, receipt);
      if (claim.status !== 'CLAIMED') return claim;
      // A failed/uncertain write never returns the claim to circulation.
      return ledgerPort.record(check.request, receipt.sequence);
    },
  });
}
