"""Inert local QA fixture: SQLite only, no transport or production adapters."""
from contextlib import closing, contextmanager
from dataclasses import dataclass
from pathlib import Path
import re
import sqlite3

MAX_TTL = 300
ID = re.compile(r"[a-z0-9-]{1,24}")

WITNESS_SCHEMA = """
CREATE TABLE witness_meta (
    singleton INTEGER PRIMARY KEY CHECK (singleton = 1),
    high_water INTEGER NOT NULL CHECK (high_water >= 0)
);
INSERT INTO witness_meta VALUES (1, 0);
CREATE TABLE witness_consumption (
    seq INTEGER PRIMARY KEY AUTOINCREMENT,
    round_id TEXT NOT NULL UNIQUE,
    run_id TEXT NOT NULL UNIQUE,
    candidate TEXT NOT NULL,
    expires_at INTEGER NOT NULL,
    claimed INTEGER NOT NULL DEFAULT 0 CHECK (claimed IN (0, 1))
);
"""
LEDGER_SCHEMA = """
CREATE TABLE fixture_ledger (
    round_id TEXT PRIMARY KEY NOT NULL,
    run_id TEXT NOT NULL UNIQUE,
    candidate TEXT NOT NULL,
    witness_seq INTEGER NOT NULL UNIQUE
);
"""


@dataclass(frozen=True)
class Request:
    round_id: str
    run_id: str
    candidate: str
    expires_at: int


@dataclass(frozen=True)
class Confirmation:
    request: Request
    sequence: int


def _open(path):
    # Read/write without implicit creation; missing storage must fail closed.
    return sqlite3.connect(Path(path).resolve().as_uri() + "?mode=rw", uri=True, timeout=5)


def _initialize(path, schema):
    Path(path).touch(exist_ok=False)
    with closing(_open(path)) as db:
        db.executescript(schema)


def new_witness(path):
    _initialize(path, WITNESS_SCHEMA)


def new_ledger(path):
    _initialize(path, LEDGER_SCHEMA)


@contextmanager
def _transaction(path):
    with closing(_open(path)) as db:
        db.execute("BEGIN IMMEDIATE")
        with db:
            yield db


def _valid_shape(req, now):
    return (
        isinstance(req, Request)
        and type(now) is int
        and type(req.expires_at) is int
        and 0 <= now <= 2**63 - 1
        and 0 < req.expires_at <= 2**63 - 1
        and all(
            type(value) is str and value.startswith(prefix) and ID.fullmatch(value[len(prefix):])
            for value, prefix in (
                (req.round_id, "fixture-round-"),
                (req.run_id, "fixture-run-"),
                (req.candidate, "fixture-candidate-"),
            )
        )
    )


def _in_window(req, now):
    return 0 < req.expires_at - now <= MAX_TTL


def _observe(db, now):
    previous = db.execute("SELECT high_water FROM witness_meta WHERE singleton = 1").fetchone()
    if previous is None or now < previous[0]:
        return False
    db.execute("UPDATE witness_meta SET high_water = ? WHERE singleton = 1", (now,))
    return True


def consume(witness, req, now, *, enabled=False):
    if enabled is not True:
        return "DISABLED", None
    if not _valid_shape(req, now):
        return "REQUEST_DENIED", None
    try:
        with _transaction(witness) as db:
            if not _observe(db, now):
                return "CLOCK_INVALID", None
            # Commit the observed clock even when the window is closed.
            if not _in_window(req, now):
                return "REQUEST_DENIED", None
            # The write lock covers the check and INSERT, while UNIQUE is a
            # second invariant. Separate clients cannot both commit a consume.
            conflict = db.execute(
                "SELECT 1 FROM witness_consumption WHERE round_id = ? OR run_id = ?",
                (req.round_id, req.run_id),
            ).fetchone()
            if conflict:
                return "ALREADY_CONSUMED", None
            cursor = db.execute(
                "INSERT INTO witness_consumption(round_id, run_id, candidate, expires_at) VALUES (?, ?, ?, ?)",
                (req.round_id, req.run_id, req.candidate, req.expires_at),
            )
            return "CONSUMED", Confirmation(req, cursor.lastrowid)
    except (OSError, sqlite3.Error):
        return "WITNESS_UNAVAILABLE", None


def _claim(witness, req, confirmation, now):
    # Equality here represents a trusted, synthetic handoff. It is not
    # authentication, a signed proof, or a format for a live authorization.
    if (
        not isinstance(confirmation, Confirmation)
        or confirmation.request != req
        or type(confirmation.sequence) is not int
        or not 0 < confirmation.sequence <= 2**63 - 1
    ):
        return "CONFIRMATION_MISMATCH"
    try:
        with _transaction(witness) as db:
            if not _observe(db, now):
                return "CLOCK_INVALID"
            # Keep the time observation in the same witness transaction.
            if not _in_window(req, now):
                return "REQUEST_DENIED"
            row = db.execute(
                """SELECT run_id, candidate, expires_at, seq, claimed
                FROM witness_consumption WHERE round_id = ?""",
                (req.round_id,),
            ).fetchone()
            if row is None or row[:4] != (req.run_id, req.candidate, req.expires_at, confirmation.sequence):
                return "CONFIRMATION_MISMATCH"
            if row[4] != 0:
                return "ALREADY_CLAIMED"
            db.execute("UPDATE witness_consumption SET claimed = 1 WHERE seq = ?", (confirmation.sequence,))
            return "CLAIMED"
    except (OSError, sqlite3.Error):
        return "WITNESS_UNAVAILABLE"


def record(witness, ledger, req, confirmation, now, *, enabled=False, uncertain_reply=False):
    if enabled is not True:
        return "DISABLED"
    if not _valid_shape(req, now):
        return "REQUEST_DENIED"
    try:
        a, b = Path(witness).resolve(), Path(ledger).resolve()
        if a == b or (a.exists() and b.exists() and a.samefile(b)):
            return "STORES_NOT_SEPARATE"
    except OSError:
        return "STORES_NOT_SEPARATE"
    claimed = _claim(witness, req, confirmation, now)
    if claimed != "CLAIMED":
        return claimed
    # A technical error never releases an already committed witness claim.
    try:
        with _transaction(ledger) as db:
            db.execute(
                "INSERT INTO fixture_ledger VALUES (?, ?, ?, ?)",
                (req.round_id, req.run_id, req.candidate, confirmation.sequence),
            )
    except (OSError, sqlite3.Error):
        return "LEDGER_ERROR"
    return "LEDGER_RESULT_UNCERTAIN" if uncertain_reply else "RECORDED_SYNTHETIC_ONLY"
