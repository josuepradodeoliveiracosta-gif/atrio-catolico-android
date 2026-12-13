"""Purely local decision fixture. No signer, credentials, network, or deployment."""
from dataclasses import dataclass
import re

TTL = 300
MAX_INT = 2**63 - 1
DIGEST = re.compile(r"[0-9a-f]{64}")


@dataclass(frozen=True)
class Candidate:
    round_id: str
    run_id: str
    attempt: int
    candidate_digest: str
    artifact_digest: str


@dataclass(frozen=True)
class Approval:
    candidate: Candidate
    approved: bool
    issued_at: int
    expires_at: int


@dataclass(frozen=True)
class Consumption:
    candidate: Candidate
    sequence: int
    status: str


@dataclass(frozen=True)
class Reservation:
    candidate: Candidate
    witness_sequence: int
    status: str


@dataclass(frozen=True)
class Checkpoint:
    candidate: Candidate
    sequence: int
    observed_at: int


def _int(value, minimum=0):
    return type(value) is int and minimum <= value <= MAX_INT


def _candidate_valid(value):
    if type(value) is not Candidate:
        return False
    return (
        isinstance(value.round_id, str)
        and re.fullmatch(r"fixture-round-[a-z0-9-]{1,24}", value.round_id) is not None
        and isinstance(value.run_id, str)
        and re.fullmatch(r"fixture-run-[a-z0-9-]{1,24}", value.run_id) is not None
        and type(value.attempt) is int
        and value.attempt == 1
        and isinstance(value.candidate_digest, str)
        and DIGEST.fullmatch(value.candidate_digest) is not None
        and isinstance(value.artifact_digest, str)
        and DIGEST.fullmatch(value.artifact_digest) is not None
    )


def _same_candidate(value, candidate):
    return _candidate_valid(value) and value == candidate


def evaluate(candidate, approval=None, witness=None, reservation=None, checkpoint=None,
             *, now=None, enabled=False):
    """Evaluate trusted test records only. Nothing returned authorizes real signing."""
    if enabled is not True:
        return "DISABLED"
    if not _candidate_valid(candidate) or not _int(now):
        return "INVALID_FIXTURE_INPUT"
    if (
        type(approval) is not Approval or approval.approved is not True
        or not _same_candidate(approval.candidate, candidate)
        or not _int(approval.issued_at) or not _int(approval.expires_at, 1)
        or not 0 < approval.expires_at - approval.issued_at <= TTL
        or not approval.issued_at <= now < approval.expires_at
    ):
        return "APPROVAL_INVALID"
    if (
        type(witness) is not Consumption or witness.status != "CONSUMED"
        or not _same_candidate(witness.candidate, candidate) or not _int(witness.sequence, 1)
    ):
        return "WITNESS_INVALID"
    if (
        type(checkpoint) is not Checkpoint or not _same_candidate(checkpoint.candidate, candidate)
        or not _int(checkpoint.sequence, 1) or checkpoint.sequence != witness.sequence
        or not _int(checkpoint.observed_at)
        or not approval.issued_at <= checkpoint.observed_at <= now
    ):
        return "CHECKPOINT_INVALID"
    if (
        type(reservation) is not Reservation or reservation.status != "CONFIRMED"
        or not _same_candidate(reservation.candidate, candidate)
        or not _int(reservation.witness_sequence, 1)
        or reservation.witness_sequence != witness.sequence
    ):
        return "RESERVATION_INVALID"
    return "SYNTHETIC_READY_ONLY"
