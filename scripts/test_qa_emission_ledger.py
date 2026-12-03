import concurrent.futures
import copy
import json
import threading
import unittest
from dataclasses import replace

from scripts.qa_emission_ledger import Claim, GitHubAPI, PREFIX, REPO, Refused, consume, verify


class FakeAPI:
    """Transactional fake, no HTTP, token or real refs."""
    def __init__(self):
        self.lock = threading.Lock()
        self.refs, self.tags = {}, {}
        self.creates = 0
        self.rule = {"id": 123, "source_type": "Repository", "source": REPO, "target": "tag",
                     "enforcement": "active", "bypass_actors": [], "conditions": {"ref_name": {
                         "include": ["refs/tags/" + PREFIX + "*"], "exclude": []}},
                     "rules": [{"type": "update"}, {"type": "deletion"}]}
        self.identity = {"workflow_id": 42, "head_sha": "a" * 40, "head_branch": "main",
                         "event": "workflow_dispatch", "run_attempt": 1}
        self.ambiguous = False

    def ruleset(self, _):
        return copy.deepcopy(self.rule)

    def run(self, run_id):
        return {"id": run_id, **self.identity}

    def create_tag(self, name, message, target):
        with self.lock:
            sha = format(len(self.tags) + 1, "040x")
            self.tags[sha] = {"sha": sha, "tag": name, "message": message,
                              "object": {"type": "commit", "sha": target}}
            return copy.deepcopy(self.tags[sha])

    def create_ref(self, ref, sha):
        with self.lock:
            self.creates += 1
            if ref in self.refs:
                raise Refused("ALREADY_CONSUMED")
            self.refs[ref] = {"ref": ref, "object": {"type": "tag", "sha": sha}}
            if self.ambiguous:
                raise Refused("UNKNOWN_OUTCOME")
            return copy.deepcopy(self.refs[ref])

    def ref(self, ref):
        return copy.deepcopy(self.refs[ref])

    def tag(self, sha):
        return copy.deepcopy(self.tags[sha])


class LedgerTest(unittest.TestCase):
    def setUp(self):
        self.api = FakeAPI()
        self.claim = Claim(60, 100, 42, "a" * 40, "b" * 40, "c" * 40)

    def test_unique_round_and_read_only_verification(self):
        sha = consume(self.api, self.claim, 123)
        verify(self.api, self.claim, 123, sha)
        self.assertEqual(self.api.creates, 1)
        for other in (self.claim, replace(self.claim, run_id=101), replace(self.claim, source_sha="d"*40)):
            with self.assertRaises(Refused):
                consume(self.api, other, 123)
        self.assertEqual(len(self.api.refs), 1)

    def test_concurrent_claims(self):
        def try_claim(i):
            try:
                consume(self.api, replace(self.claim, run_id=100+i), 123)
                return True
            except Refused:
                return False
        with concurrent.futures.ThreadPoolExecutor(max_workers=16) as pool:
            self.assertEqual(sum(pool.map(try_claim, range(50))), 1)
        self.assertEqual(len(self.api.refs), 1)

    def test_ambiguous_write_is_consumed_without_grant(self):
        self.api.ambiguous = True
        with self.assertRaisesRegex(Refused, "UNKNOWN_OUTCOME"):
            consume(self.api, self.claim, 123)
        self.assertEqual(self.api.creates, 1)
        self.api.ambiguous = False
        with self.assertRaisesRegex(Refused, "ALREADY_CONSUMED"):
            consume(self.api, self.claim, 123)

    def test_protection_fail_closed(self):
        for key, value in (("enforcement", "disabled"), ("target", "branch"), ("bypass_actors", [{}]),
                           ("rules", [{"type": "deletion"}]), ("conditions", {}), ("source", "other/repo")):
            with self.subTest(key=key):
                api = FakeAPI()
                api.rule[key] = value
                with self.assertRaisesRegex(Refused, "PROTECTION"):
                    consume(api, self.claim, 123)
                self.assertEqual(api.creates, 0)

    def test_hidden_bypass_actors_refuses_without_mutation(self):
        # GitHub documents that the field may be omitted with least privilege.
        del self.api.rule["bypass_actors"]
        with self.assertRaisesRegex(Refused, "^PROTECTION_UNVERIFIABLE$"):
            consume(self.api, self.claim, 123)
        self.assertEqual(self.api.creates, 0)
        self.assertEqual(self.api.tags, {})
        self.assertEqual(self.api.refs, {})
        # Loss of visibility after consumption cannot authorize build or sign.
        self.api.rule["bypass_actors"] = []
        sha = consume(self.api, self.claim, 123)
        snapshot = copy.deepcopy(self.api.refs)
        del self.api.rule["bypass_actors"]
        with self.assertRaisesRegex(Refused, "^PROTECTION_UNVERIFIABLE$"):
            verify(self.api, self.claim, 123, sha)
        self.assertEqual(self.api.refs, snapshot)
        self.assertEqual(self.api.creates, 1)

    def test_identity_mismatch(self):
        for key, value in (("workflow_id", 43), ("head_sha", "d"*40), ("head_branch", "dev"),
                           ("event", "push"), ("run_attempt", 2)):
            api = FakeAPI()
            api.identity[key] = value
            with self.assertRaisesRegex(Refused, "RUN_IDENTITY"):
                consume(api, self.claim, 123)
            self.assertEqual(api.creates, 0)

    def test_old_rounds_and_invalid_identity(self):
        for changes in ({"round": 58}, {"round": 59}, {"attempt": 2}, {"run_id": True}, {"source_sha": "wrong"}):
            with self.assertRaises(Refused):
                replace(self.claim, **changes)

    def test_readback_rejects_wrong_claim_and_protection_loss(self):
        sha = consume(self.api, self.claim, 123)
        with self.assertRaises(Refused):
            verify(self.api, replace(self.claim, run_id=101), 123, sha)
        self.api.refs[self.claim.ref]["object"]["sha"] = "e"*40
        with self.assertRaises(Refused):
            verify(self.api, self.claim, 123, sha)
        self.api.refs[self.claim.ref]["object"]["sha"] = sha
        self.api.rule["enforcement"] = "disabled"
        with self.assertRaisesRegex(Refused, "PROTECTION"):
            verify(self.api, self.claim, 123, sha)
        self.assertEqual(self.api.creates, 1)


class TransportTest(unittest.TestCase):
    def api(self, status=201, raw=b'{}', broken=False, token="fixture"):
        calls = []
        class Response:
            def read(self, limit):
                return raw[:limit]
        Response.status = status
        class Connection:
            def request(self, method, path, body, headers):
                calls.append((method, path, body, headers))
                if broken:
                    raise TimeoutError("private marker")
            def getresponse(self):
                return Response()
            def close(self):
                pass
        def connect(host, timeout):
            self.assertEqual((host, timeout), ("api.github.com", 15))
            return Connection()
        return GitHubAPI(token, connect), calls

    def test_only_create_and_fixed_paths(self):
        api, calls = self.api()
        ref = "refs/tags/" + PREFIX + "60"
        api.create_ref(ref, "a"*40)
        self.assertEqual(calls[0][:2], ("POST", "/repos/" + REPO + "/git/refs"))
        self.assertEqual(json.loads(calls[0][2]), {"ref": ref, "sha": "a"*40})
        with self.assertRaises(Refused):
            api.create_ref("refs/heads/main", "a"*40)
        self.assertEqual(len(calls), 1)

    def test_non201_and_ambiguous_are_never_retried(self):
        for status in (200, 301, 403, 409, 422, 503):
            api, calls = self.api(status=status)
            with self.assertRaisesRegex(Refused, "HTTP_" + str(status)):
                api.create_ref("refs/tags/" + PREFIX + "60", "a"*40)
            self.assertEqual(len(calls), 1)
        api, calls = self.api(broken=True)
        with self.assertRaisesRegex(Refused, "UNKNOWN_WRITE_OUTCOME"):
            api.create_ref("refs/tags/" + PREFIX + "60", "a"*40)
        self.assertEqual(len(calls), 1)

    def test_read_only_tokenless_and_no_write(self):
        api, calls = self.api(status=200, token=None)
        api.run(123)
        self.assertEqual(calls[0][:2], ("GET", "/repos/" + REPO + "/actions/runs/123"))
        self.assertNotIn("Authorization", calls[0][3])
        with self.assertRaisesRegex(Refused, "WRITE_NOT_AUTHORIZED"):
            api.create_ref("refs/tags/" + PREFIX + "60", "a"*40)
        self.assertEqual(len(calls), 1)


if __name__ == "__main__":
    unittest.main()
