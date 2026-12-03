import base64
import unittest

from scripts.qa_presign_guard import Deny
from scripts.qa_v2_receipt_handoff import REPOSITORY_ID, format_receipt, locate_once


class ReceiptHandoffTest(unittest.TestCase):
    def test_origin_duplicate_missing_and_expired(self):
        sha = "a" * 40
        sample = {"name": "qa-v2-reservation-42", "id": 7, "expired": False,
                  "size_in_bytes": 800, "workflow_run": {
                      "id": 42, "head_sha": sha, "head_branch": "main",
                      "head_repository_id": REPOSITORY_ID, "repository_id": REPOSITORY_ID}}
        def find(records):
            return locate_once(42, sha, "fixture", lambda path, token: {
                "total_count": len(records), "artifacts": records})
        self.assertEqual(find([sample]), 7)
        self.assertIsNone(find([]))
        for records, error in (([sample, sample], "HANDOFF_DUPLICATE"),
                               ([dict(sample, expired=True)], "HANDOFF_METADATA"),
                               ([dict(sample, workflow_run=dict(sample["workflow_run"], id=43))],
                                "HANDOFF_WRONG_ORIGIN"),
                               ([dict(sample, workflow_run=dict(sample["workflow_run"], head_sha="b"*40))],
                                "HANDOFF_WRONG_ORIGIN")):
            with self.subTest(error=error), self.assertRaisesRegex(Deny, error):
                find(records)

    def test_ready_signal_requires_the_exact_plaintext_digest(self):
        head, digest = "a" * 40, "b" * 64
        origin = {"id": 42, "head_sha": head, "head_branch": "main",
                  "head_repository_id": REPOSITORY_ID, "repository_id": REPOSITORY_ID}
        def lookup(name, now=1735689620):
            return locate_once(42, head, "fixture", lambda path, token: {
                "total_count": 1, "artifacts": [{"name": name, "id": 8, "expired": False,
                                                 "size_in_bytes": 500, "created_at": "2025-01-01T00:00:00Z",
                                                 "workflow_run": origin}]},
                ready_digest=digest, clock=lambda: now)
        self.assertIsNone(lookup("qa-v2-reservation-42"))
        self.assertIsNone(lookup("qa-v2-ready-42-" + "c" * 64))
        self.assertEqual(lookup("qa-v2-ready-42-" + digest), (8, 1735689665))
        with self.assertRaisesRegex(Deny, "HANDOFF_READY_STALE"):
            lookup("qa-v2-ready-42-" + digest, now=1735689665)

    def test_environment_entries_cannot_add_lines_or_substitute_signature(self):
        fixture = {"D1_RECEIPT": "e30=", "D1_RECEIPT_SIG": base64.b64encode(bytes(64)).decode()}
        self.assertEqual(format_receipt(fixture), fixture)
        for v in ("e30=\nATRIO_QA_V2_KEY_ALIAS=x", "!!", "e30="):
            with self.subTest(v=v), self.assertRaises(Deny):
                format_receipt(dict(fixture, D1_RECEIPT_SIG=v))
