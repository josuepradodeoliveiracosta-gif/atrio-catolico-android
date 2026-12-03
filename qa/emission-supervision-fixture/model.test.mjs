import assert from 'node:assert/strict';
import { test } from 'node:test';
import { newSupervisionFixture, newSyntheticLedger, newSyntheticWitness } from './model.mjs';

const request = Object.freeze({
  round: 'fixture-round-one',
  run: 'fixture-run-one',
  candidate: 'fixture-candidate-one',
  attempt: 1,
  expiresAt: 3000,
});

function fixture({ enabled = true, witness = newSyntheticWitness(), ledger = newSyntheticLedger() } = {}) {
  let now = 1000;
  const supervision = newSupervisionFixture({ enabled, witness, ledger, clock: () => now });
  return { supervision, ledger, witness, setTime(value) { now = value; } };
}

function consume(supervision, input = request) {
  const outcome = supervision.consume(input);
  assert.equal(outcome.status, 'CONSUMED');
  return outcome.receipt;
}

test('inert by default; both stores untouched', () => {
  const witness = newSyntheticWitness();
  const ledger = newSyntheticLedger();
  const off = newSupervisionFixture({ witness, ledger, clock: () => 1000 });
  assert.equal(off.consume(request).status, 'DISABLED');
  assert.equal(off.reserve(request, null).status, 'DISABLED');
  assert.deepEqual(witness.snapshot(), []);
  assert.deepEqual(ledger.snapshot(), []);
});

test('fails closed when either separate fixture dependency is missing', () => {
  const witness = newSyntheticWitness();
  const ledger = newSyntheticLedger();
  for (const ports of [{ witness }, { ledger }, { witness, ledger: {} }]) {
    const supervision = newSupervisionFixture({ enabled: true, ...ports, clock: () => 1000 });
    assert.equal(supervision.consume(request).status, 'DEPENDENCY_MISSING');
    assert.equal(supervision.reserve(request, null).status, 'DEPENDENCY_MISSING');
  }
  assert.deepEqual(witness.snapshot(), []);
  assert.deepEqual(ledger.snapshot(), []);
});

test('denies nonfixture input, a second attempt, invalid TTL and invalid input shapes', () => {
  const { supervision, witness, ledger } = fixture();
  const malformed = [
    null,
    { ...request, round: 'QA60' },
    { ...request, run: '1000' },
    { ...request, run: request.run + '\n' },
    { ...request, candidate: 6 },
    { ...request, attempt: 2 },
    { ...request, expiresAt: 1000 },
    { ...request, expiresAt: 301001 },
    { ...request, expiresAt: 2000.5 },
    { ...request, get run() { throw Error('fixture input unavailable'); } },
  ];
  for (const input of malformed) assert.equal(supervision.consume(input).status, 'REQUEST_DENIED');
  assert.deepEqual(witness.snapshot(), []);
  assert.deepEqual(ledger.snapshot(), []);
});

test('independent witness consumes before ledger record; one round per run in either direction', () => {
  const { supervision, witness, ledger } = fixture();
  const receipt = consume(supervision);
  assert.deepEqual(ledger.snapshot(), []);
  assert.equal(witness.snapshot()[0].sequence, 1);
  assert.equal(witness.snapshot()[0].claimed, false);
  assert.equal(supervision.consume({ ...request, run: 'fixture-run-two' }).status, 'ALREADY_CONSUMED');
  assert.equal(supervision.consume({ ...request, round: 'fixture-round-two' }).status, 'ALREADY_CONSUMED');
  const second = consume(supervision, { ...request, round: 'fixture-round-two', run: 'fixture-run-two' });
  assert.equal(second.sequence, 2);
  assert.equal(supervision.reserve(request, receipt).status, 'RECORDED_SYNTHETIC_ONLY');
  assert.equal(witness.snapshot()[0].claimed, true);
  assert.deepEqual(ledger.snapshot(), [{ ...request, sequence: 1 }]);
  assert.equal(supervision.reserve(request, receipt).status, 'ALREADY_CLAIMED');
});

test('missing, different or unrecognized confirmation never records or claims', () => {
  const { supervision, witness, ledger } = fixture();
  assert.equal(supervision.reserve(request, undefined).status, 'WITNESS_MISMATCH');
  const receipt = consume(supervision);
  assert.equal(supervision.reserve(request, null).status, 'WITNESS_MISMATCH');
  assert.equal(supervision.reserve(request, { ...receipt }).status, 'WITNESS_MISMATCH');
  for (const change of [{ run: 'fixture-run-two' }, { candidate: 'fixture-candidate-two' }, { expiresAt: 2900 }]) {
    assert.equal(supervision.reserve({ ...request, ...change }, receipt).status, 'WITNESS_MISMATCH');
  }
  assert.equal(witness.snapshot()[0].claimed, false);
  assert.deepEqual(ledger.snapshot(), []);
});

test('closed window leaves the round consumed without recording', () => {
  const { supervision, setTime, witness, ledger } = fixture();
  const receipt = consume(supervision);
  setTime(request.expiresAt);
  assert.equal(supervision.reserve(request, receipt).status, 'REQUEST_DENIED');
  assert.equal(supervision.consume({ ...request, expiresAt: 4000 }).status, 'ALREADY_CONSUMED');
  assert.equal(witness.snapshot()[0].claimed, false);
  assert.deepEqual(ledger.snapshot(), []);
});

test('backward clock stops the shared witness; invalid readings also fail closed', () => {
  const { supervision, setTime, witness, ledger } = fixture();
  const receipt = consume(supervision);
  setTime(950);
  assert.equal(supervision.reserve(request, receipt).status, 'CLOCK_INVALID');
  setTime(1100);
  assert.equal(supervision.reserve(request, receipt).status, 'CLOCK_INVALID');
  assert.equal(fixture({ witness }).supervision.reserve(request, receipt).status, 'CLOCK_INVALID');
  for (const clock of [undefined, () => NaN, () => { throw Error('clock offline'); }]) {
    const other = newSupervisionFixture({ enabled: true, witness, ledger, clock });
    assert.equal(other.consume(request).status, 'CLOCK_INVALID');
  }
  assert.deepEqual(ledger.snapshot(), []);
});

test('unavailable witness makes no new consume or ledger record', () => {
  const { supervision, witness, ledger } = fixture();
  witness.setAvailable(false);
  assert.equal(supervision.consume(request).status, 'WITNESS_UNAVAILABLE');
  assert.deepEqual(witness.snapshot(), []);
  witness.setAvailable(true);
  const receipt = consume(supervision);
  witness.setAvailable(false);
  assert.equal(supervision.reserve(request, receipt).status, 'WITNESS_UNAVAILABLE');
  assert.deepEqual(ledger.snapshot(), []);
  assert.equal(witness.snapshot()[0].claimed, false);
});

test('write unavailable and ambiguous acknowledgement both exhaust the one claim', () => {
  for (const [mode, expected, records] of [
    ['unavailable', 'LEDGER_UNAVAILABLE', 0],
    ['uncertain-after-record', 'LEDGER_UNCERTAIN', 1],
  ]) {
    const { supervision, witness, ledger } = fixture();
    const receipt = consume(supervision);
    ledger.setMode(mode);
    assert.equal(supervision.reserve(request, receipt).status, expected);
    assert.equal(ledger.snapshot().length, records);
    assert.equal(witness.snapshot()[0].claimed, true);
    ledger.setMode('normal');
    assert.equal(supervision.reserve(request, receipt).status, 'ALREADY_CLAIMED');
    assert.equal(supervision.consume(request).status, 'ALREADY_CONSUMED');
    assert.equal(ledger.snapshot().length, records);
  }
});

test('fresh ledger cannot undo a claim retained by the separate witness', () => {
  const { supervision, witness } = fixture();
  const receipt = consume(supervision);
  assert.equal(supervision.reserve(request, receipt).status, 'RECORDED_SYNTHETIC_ONLY');
  const second = fixture({ witness });
  assert.equal(second.supervision.reserve(request, receipt).status, 'ALREADY_CLAIMED');
  assert.equal(second.supervision.consume({ ...request, run: 'fixture-run-two' }).status, 'ALREADY_CONSUMED');
  assert.deepEqual(second.ledger.snapshot(), []);
});

test('overlapping calls in one JS process produce just one consume and one record', async () => {
  const { supervision, witness, ledger } = fixture();
  const see = (callback) => Promise.resolve().then(callback);
  const consumes = await Promise.all(Array.from({ length: 25 }, () => see(() => supervision.consume(request))));
  assert.equal(consumes.filter((x) => x.status === 'CONSUMED').length, 1);
  assert.equal(consumes.filter((x) => x.status === 'ALREADY_CONSUMED').length, 24);
  const receipt = consumes.find((x) => x.status === 'CONSUMED').receipt;
  const writes = await Promise.all(Array.from({ length: 25 }, () => see(() => supervision.reserve(request, receipt))));
  assert.equal(writes.filter((x) => x.status === 'RECORDED_SYNTHETIC_ONLY').length, 1);
  assert.equal(writes.filter((x) => x.status === 'ALREADY_CLAIMED').length, 24);
  assert.equal(ledger.snapshot().length, 1);
  assert.equal(witness.snapshot().length, 1);
});
