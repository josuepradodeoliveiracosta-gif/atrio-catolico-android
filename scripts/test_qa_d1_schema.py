import sqlite3
import unittest
from pathlib import Path


class LedgerSchemaTest(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(":memory:")
        self.addCleanup(self.db.close)
        self.db.executescript(Path("cloudflare/qa-emission-ledger-operacional/schema.sql").read_text())
        self.reserve = (60, "2", "a"*40, "b"*40, "c"*40, "d"*40, "e"*64, 100, 120)

    def insert_reservation(self, row, replace=False):
        verb = "INSERT OR REPLACE" if replace else "INSERT"
        return self.db.execute(verb + " INTO qa_reservations VALUES (?,?,?,?,?,?,?,?,?)", row)

    def claim(self, round=60, run="2", marker="d"*40, at=101, replace=False):
        verb = "INSERT OR REPLACE" if replace else "INSERT"
        return self.db.execute(verb + " INTO qa_signing_claims VALUES (?,?,?,?,?)",
                               (round, run, marker, "f"*64, at))

    def test_absent_mismatch_and_expiry(self):
        rejects = "^RESERVATION_MISSING_OR_INVALID$"
        with self.assertRaisesRegex(sqlite3.IntegrityError, rejects):
            self.claim()
        self.insert_reservation(self.reserve)
        for extra in (dict(run="3"), dict(marker="a"*40), dict(at=120), dict(at=99)):
            with self.subTest(extra=extra), self.assertRaisesRegex(sqlite3.IntegrityError, rejects):
                self.claim(**extra)
        self.assertEqual(self.db.execute("SELECT COUNT(*) FROM qa_signing_claims").fetchone(), (0,))
        self.claim()
        self.assertEqual(self.db.execute("SELECT COUNT(*) FROM qa_signing_claims").fetchone(), (1,))

    def test_append_only_once(self):
        self.insert_reservation(self.reserve)
        self.claim()
        for replace in (False, True):
            with self.assertRaisesRegex(sqlite3.IntegrityError, "^RESERVATION_EXISTS$"):
                self.insert_reservation(self.reserve, replace)
            with self.assertRaisesRegex(sqlite3.IntegrityError, "^SIGNING_CLAIM_EXISTS$"):
                self.claim(replace=replace)
        for sql in ("UPDATE qa_reservations SET expires_at=130",
                    "DELETE FROM qa_reservations", "UPDATE qa_signing_claims SET claimed_at=110",
                    "DELETE FROM qa_signing_claims"):
            with self.subTest(sql=sql), self.assertRaisesRegex(sqlite3.IntegrityError, "^IMMUTABLE$"):
                self.db.execute(sql)
