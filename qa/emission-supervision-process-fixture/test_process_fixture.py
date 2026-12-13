from contextlib import closing
import multiprocessing as mp
import os
from pathlib import Path
import sqlite3
import tempfile
import unittest

from process_fixture import Confirmation, Request, consume, new_ledger, new_witness, record

REQUEST = Request("fixture-round-one", "fixture-run-one", "fixture-candidate-one", 1100)
NOW = 1000


def child(mode, barrier, queue, witness, ledger, confirmation, request):
    barrier.wait(timeout=10)
    if mode == "consume_then_record":
        consumed, receipt = consume(witness, request, NOW, enabled=True)
        recorded = record(witness, ledger, request, receipt, NOW, enabled=True) if receipt else None
    elif mode == "record":
        consumed, recorded = None, record(witness, ledger, request, confirmation, NOW, enabled=True)
    else:
        raise ValueError("unknown fixture action")
    queue.put((os.getpid(), consumed, recorded, request.run_id))


class ProcessFixtureTests(unittest.TestCase):
    def setUp(self):
        directory = self.enterContext(tempfile.TemporaryDirectory())
        self.witness = Path(directory) / "witness-fixture.sqlite3"
        self.ledger = Path(directory) / "ledger-fixture.sqlite3"
        new_witness(self.witness)
        new_ledger(self.ledger)

    def attempt(self, *, request=REQUEST, now=NOW):
        outcome, confirmation = consume(self.witness, request, now, enabled=True)
        self.assertEqual(outcome, "CONSUMED")
        return confirmation

    def count(self, database, table):
        connection = sqlite3.connect(database.resolve().as_uri() + "?mode=ro", uri=True)
        try:
            # The test supplies only its own two constant table identifiers.
            self.assertIn(table, ("witness_consumption", "fixture_ledger"))
            return connection.execute("SELECT COUNT(*) FROM " + table).fetchone()[0]
        finally:
            connection.close()

    def witness_count(self):
        return self.count(self.witness, "witness_consumption")

    def ledger_count(self):
        return self.count(self.ledger, "fixture_ledger")

    def parallel(self, number, mode, confirmation=None, *, requests=None):
        ctx = mp.get_context("spawn")
        barrier, queue = ctx.Barrier(number + 1), ctx.Queue()
        if requests is None:
            requests = [REQUEST] * number
        self.assertEqual(len(requests), number)
        workers = [
            ctx.Process(
                target=child,
                args=(mode, barrier, queue, self.witness, self.ledger, confirmation, request),
            )
            for request in requests
        ]
        started = []
        try:
            for worker in workers:
                worker.start()
                started.append(worker)
            barrier.wait(timeout=10)
            reports = [queue.get(timeout=10) for _ in workers]
            for worker in workers:
                worker.join(timeout=5)
                self.assertEqual(worker.exitcode, 0)
            pids = sorted(report[0] for report in reports)
            self.assertEqual(pids, sorted(worker.pid for worker in workers))
            self.assertEqual(len(set(pids)), number)
            self.assertNotIn(os.getpid(), pids)
            return reports
        finally:
            for worker in started:
                if worker.is_alive():
                    worker.terminate()
                    worker.join(timeout=5)
                if not worker.is_alive():
                    worker.close()
            queue.close()
            queue.join_thread()

    def test_two_independent_child_processes_one_consume_one_record(self):
        reports = self.parallel(2, "consume_then_record")
        self.assertCountEqual(
            [(consumed, recorded) for _, consumed, recorded, _ in reports],
            [("CONSUMED", "RECORDED_SYNTHETIC_ONLY"), ("ALREADY_CONSUMED", None)],
        )
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 1))

    def test_distinct_runs_race_for_same_round_and_only_winner_is_stored(self):
        other = Request(REQUEST.round_id, "fixture-run-two", REQUEST.candidate, REQUEST.expires_at)
        reports = self.parallel(2, "consume_then_record", requests=[REQUEST, other])
        self.assertCountEqual(
            [(consumed, recorded) for _, consumed, recorded, _ in reports],
            [("CONSUMED", "RECORDED_SYNTHETIC_ONLY"), ("ALREADY_CONSUMED", None)],
        )
        self.assertCountEqual([run for _, _, _, run in reports], [REQUEST.run_id, other.run_id])
        winner = next(run for _, consumed, _, run in reports if consumed == "CONSUMED")
        for path, select in (
            (self.witness, "SELECT round_id, run_id FROM witness_consumption"),
            (self.ledger, "SELECT round_id, run_id FROM fixture_ledger"),
        ):
            with closing(sqlite3.connect(path.resolve().as_uri() + "?mode=ro", uri=True)) as db:
                self.assertEqual(db.execute(select).fetchall(), [(REQUEST.round_id, winner)])

    def test_two_child_processes_one_claim_when_given_same_confirmation(self):
        confirmation = self.attempt()
        reports = self.parallel(2, "record", confirmation)
        self.assertCountEqual(
            [recorded for _, _, recorded, _ in reports],
            ["RECORDED_SYNTHETIC_ONLY", "ALREADY_CLAIMED"],
        )
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 1))

    def test_later_new_process_does_not_repeat(self):
        first = self.parallel(1, "consume_then_record")
        second = self.parallel(1, "consume_then_record")
        self.assertNotEqual(first[0][0], second[0][0])
        self.assertEqual(first[0][1:3], ("CONSUMED", "RECORDED_SYNTHETIC_ONLY"))
        self.assertEqual(second[0][1:3], ("ALREADY_CONSUMED", None))
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 1))

    def test_service_disabled_by_default_and_one_run_per_round(self):
        self.assertEqual(consume(self.witness, REQUEST, NOW), ("DISABLED", None))
        self.assertEqual(record(self.witness, self.ledger, REQUEST, None, NOW), "DISABLED")
        self.assertEqual((self.witness_count(), self.ledger_count()), (0, 0))
        self.attempt()
        other_round = Request("fixture-round-two", REQUEST.run_id, REQUEST.candidate, 1100)
        other_run = Request(REQUEST.round_id, "fixture-run-two", REQUEST.candidate, 1100)
        for req in (other_round, other_run):
            self.assertEqual(consume(self.witness, req, NOW, enabled=True), ("ALREADY_CONSUMED", None))
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 0))

    def test_unavailable_witness_and_mismatched_confirmation_block(self):
        missing = self.witness.with_name("unavailable.sqlite3")
        self.assertEqual(consume(missing, REQUEST, NOW, enabled=True), ("WITNESS_UNAVAILABLE", None))
        actual = self.attempt()
        self.assertEqual(record(missing, self.ledger, REQUEST, actual, NOW, enabled=True), "WITNESS_UNAVAILABLE")
        self.assertFalse(missing.exists())
        for invalid in (None, Confirmation(REQUEST, actual.sequence + 1)):
            self.assertEqual(
                record(self.witness, self.ledger, REQUEST, invalid, NOW, enabled=True),
                "CONFIRMATION_MISMATCH",
            )
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 0))

    def test_expiration_and_backward_clock_deny_without_releasing_consume(self):
        actual = self.attempt()
        for now, outcome in ((REQUEST.expires_at, "REQUEST_DENIED"), (NOW - 1, "CLOCK_INVALID")):
            self.assertEqual(record(self.witness, self.ledger, REQUEST, actual, now, enabled=True), outcome)
        extended = Request(REQUEST.round_id, REQUEST.run_id, REQUEST.candidate, 1200)
        self.assertEqual(
            consume(self.witness, extended, REQUEST.expires_at, enabled=True),
            ("ALREADY_CONSUMED", None),
        )
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 0))

    def test_observed_expiration_stays_closed_and_does_not_grant_a_record(self):
        actual = self.attempt()
        expiry = REQUEST.expires_at
        self.assertEqual(
            record(self.witness, self.ledger, REQUEST, actual, expiry, enabled=True),
            "REQUEST_DENIED",
        )
        self.assertEqual(
            record(self.witness, self.ledger, REQUEST, actual, expiry - 1, enabled=True),
            "CLOCK_INVALID",
        )
        with sqlite3.connect(self.witness) as db:
            self.assertEqual(db.execute("SELECT high_water FROM witness_meta").fetchone(), (expiry,))
            self.assertEqual(db.execute("SELECT claimed FROM witness_consumption").fetchone(), (0,))
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 0))

    def test_fresh_ledger_cannot_undo_retained_witness_consumption(self):
        actual = self.attempt()
        self.assertEqual(
            record(self.witness, self.ledger, REQUEST, actual, NOW, enabled=True),
            "RECORDED_SYNTHETIC_ONLY",
        )
        fresh = self.ledger.with_name("new-ledger-fixture.sqlite3")
        new_ledger(fresh)
        self.assertEqual(record(self.witness, fresh, REQUEST, actual, NOW, enabled=True), "ALREADY_CLAIMED")
        self.assertEqual(consume(self.witness, REQUEST, NOW, enabled=True), ("ALREADY_CONSUMED", None))
        self.assertEqual(self.count(fresh, "fixture_ledger"), 0)
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 1))

    def test_uncertain_after_commit_uses_existing_record_and_keeps_consumption(self):
        actual = self.attempt()
        self.assertEqual(
            record(self.witness, self.ledger, REQUEST, actual, NOW, enabled=True, uncertain_reply=True),
            "LEDGER_RESULT_UNCERTAIN",
        )
        self.assertEqual(record(self.witness, self.ledger, REQUEST, actual, NOW, enabled=True), "ALREADY_CLAIMED")
        self.assertEqual(consume(self.witness, REQUEST, NOW, enabled=True), ("ALREADY_CONSUMED", None))
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 1))

    def test_ledger_error_remains_consumed_and_does_not_create_database(self):
        actual = self.attempt()
        missing = self.ledger.with_name("unavailable-ledger.sqlite3")
        self.assertEqual(record(self.witness, missing, REQUEST, actual, NOW, enabled=True), "LEDGER_ERROR")
        self.assertFalse(missing.exists())
        self.assertEqual(record(self.witness, self.ledger, REQUEST, actual, NOW, enabled=True), "ALREADY_CLAIMED")
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 0))

    def test_witness_cannot_also_be_the_ledger(self):
        actual = self.attempt()
        alias = self.ledger.with_name("same-witness.sqlite3")
        os.link(self.witness, alias)
        for not_separate in (self.witness, alias):
            self.assertEqual(
                record(self.witness, not_separate, REQUEST, actual, NOW, enabled=True),
                "STORES_NOT_SEPARATE",
            )
        self.assertEqual((self.witness_count(), self.ledger_count()), (1, 0))


if __name__ == "__main__":
    unittest.main()
