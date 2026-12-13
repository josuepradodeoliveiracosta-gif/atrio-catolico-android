from dataclasses import replace
import unittest

from gate_fixture import Approval, Candidate, Checkpoint, Consumption, Reservation, evaluate


class GateTests(unittest.TestCase):
    def setUp(self):
        self.candidate = Candidate("fixture-round-one", "fixture-run-one", 1, "a" * 64, "b" * 64)
        self.params = dict(
            candidate=self.candidate,
            approval=Approval(self.candidate, True, 100, 200),
            witness=Consumption(self.candidate, 8, "CONSUMED"),
            reservation=Reservation(self.candidate, 8, "CONFIRMED"),
            checkpoint=Checkpoint(self.candidate, 8, 130),
            now=150,
            enabled=True,
        )

    def decision(self, **changes):
        return evaluate(**(self.params | changes))

    def test_off_by_default(self):
        self.assertEqual(evaluate(self.candidate), "DISABLED")

    def test_only_matching_fixtures_pass(self):
        self.assertEqual(self.decision(), "SYNTHETIC_READY_ONLY")

    def test_requires_human_approval_separately(self):
        for approval in (None, replace(self.params["approval"], approved=False)):
            with self.subTest(approval=approval):
                self.assertEqual(self.decision(approval=approval), "APPROVAL_INVALID")

    def test_rejects_expiry_boundary_or_excessive_window(self):
        self.assertEqual(self.decision(now=200), "APPROVAL_INVALID")
        self.assertEqual(self.decision(approval=replace(self.params["approval"], expires_at=401)),
                         "APPROVAL_INVALID")

    def test_requires_independent_consumption_assumed_by_fixture(self):
        for witness in (None, replace(self.params["witness"], status="PENDING")):
            with self.subTest(witness=witness):
                self.assertEqual(self.decision(witness=witness), "WITNESS_INVALID")

    def test_substitute_candidate_or_artifact_is_denied(self):
        for different in (replace(self.candidate, candidate_digest="c" * 64),
                          replace(self.candidate, artifact_digest="d" * 64),
                          replace(self.candidate, run_id="fixture-run-two")):
            with self.subTest(candidate=different):
                self.assertEqual(self.decision(witness=replace(self.params["witness"], candidate=different)),
                                 "WITNESS_INVALID")
                self.assertEqual(self.decision(approval=replace(self.params["approval"], candidate=different)),
                                 "APPROVAL_INVALID")

    def test_records_must_match_external_checkpoint(self):
        for checkpoint in (None, replace(self.params["checkpoint"], sequence=7),
                           replace(self.params["checkpoint"], sequence=9)):
            with self.subTest(checkpoint=checkpoint):
                self.assertEqual(self.decision(checkpoint=checkpoint), "CHECKPOINT_INVALID")

    def test_receding_clock_cannot_pass_checkpoint(self):
        self.assertEqual(self.decision(now=129), "CHECKPOINT_INVALID")

    def test_missing_uncertain_or_different_reservation_does_not_pass(self):
        for reservation in (None, replace(self.params["reservation"], status="UNCERTAIN"),
                            replace(self.params["reservation"], witness_sequence=7)):
            with self.subTest(reservation=reservation):
                self.assertEqual(self.decision(reservation=reservation), "RESERVATION_INVALID")

    def test_rejects_nonfixture_invalid_clock_or_later_attempt(self):
        self.assertEqual(self.decision(now=True), "INVALID_FIXTURE_INPUT")
        self.assertEqual(self.decision(candidate=replace(self.candidate, round_id="QA60")),
                         "INVALID_FIXTURE_INPUT")
        self.assertEqual(self.decision(candidate=replace(self.candidate, attempt=2)),
                         "INVALID_FIXTURE_INPUT")

    def test_malformed_candidate_inside_evidence_does_not_match(self):
        malformed = replace(self.candidate, attempt=True)
        self.assertEqual(
            self.decision(witness=replace(self.params["witness"], candidate=malformed)),
            "WITNESS_INVALID",
        )
