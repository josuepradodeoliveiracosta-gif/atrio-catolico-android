import base64
import hashlib
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
import json
import subprocess

from scripts.qa_presign_guard import Deny, REPO
from scripts.qa_single_sign_preflight import CREATION_RULESET, ENTRY, IMMUTABLE_RULESET, OWNER, OWNER_ID, preflight, verified_context

ROUTE = "a" * 40
SOURCE = "b" * 40
TREE = "c" * 40
TAG = "d" * 40
NOW = 1_790_000_000
ROUND = 60


class CandidateTest(unittest.TestCase):
    def test_no_pr_or_replay(self):
        env = self.env()
        for key, value in (("GITHUB_EVENT_NAME", "pull_request"),
                           ("GITHUB_RUN_ATTEMPT", "2"),
                           ("REF_PROTECTED", "false"),
                           ("GITHUB_WORKFLOW_REF", "other"),
                           ("GITHUB_ACTOR", "other")):
            with self.subTest(key=key), self.assertRaisesRegex(Deny, "^UNTRUSTED_ENTRY$"):
                preflight(dict(env, **{key: value}), getter=self.no_requests)

    def test_consumed_legacy_rounds(self):
        with self.assertRaisesRegex(Deny, "^BLOCKED_ROUND$"):
            preflight(dict(self.env(), QA_ROUND="59"), getter=self.no_requests)

    def test_missing_anchor(self):
        with self.assertRaisesRegex(Deny, "^MISSING_TRUST_ANCHOR$"):
            preflight(self.env(), getter=self.no_requests)

    @staticmethod
    def no_requests(*_):
        raise AssertionError("No remote read before trusted context and config")

    @staticmethod
    def env():
        return dict(GITHUB_REPOSITORY=REPO, GITHUB_REF="refs/heads/main", REF_PROTECTED="true",
                    GITHUB_EVENT_NAME="workflow_dispatch", GITHUB_RUN_ATTEMPT="1",
                    GITHUB_ACTOR=OWNER, GITHUB_WORKFLOW_REF=ENTRY, GITHUB_SHA=ROUTE,
                    SOURCE_SHA=SOURCE, GITHUB_RUN_ID="2", OP_WORKFLOW_ID="3",
                    OP_RULESET_ID=str(IMMUTABLE_RULESET), QA_ROUND=str(ROUND), GH_TOKEN="sandbox-placeholder")

    def test_annotated_tag_signed_and_bound(self):
        context = dict(round=ROUND, run_id=2, workflow_id=3, route_sha=ROUTE, source_sha=SOURCE,
                       source_tree=TREE)
        data = dict(context, repo=REPO, attempt=1, ruleset_id=IMMUTABLE_RULESET, marker_sha=TAG,
                    scope="qa-sign", environment="qa-emissao-assinatura-v2",
                    issued=NOW - 5, expires=NOW + 1)
        payload = json.dumps(data, sort_keys=True).encode()
        def pack(value):
            return base64.b64encode(value).decode("ascii")
        with TemporaryDirectory() as d:
            priv, pub, msg, sig = [Path(d, n) for n in ["priv", "pub", "msg", "sig"]]
            msg.write_bytes(payload)
            subprocess.run(["openssl", "genpkey", "-algorithm", "ED25519", "-out", priv], check=True)
            subprocess.run(["openssl", "pkey", "-in", priv, "-pubout", "-out", pub], check=True)
            subprocess.run(["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", priv, "-in", msg,
                            "-out", sig], check=True)
            key = pub.read_bytes()
            env = dict(self.env(), PERMIT=pack(payload), PERMIT_SIG=pack(sig.read_bytes()),
                       SUPERVISOR_KEY=pack(key), SUPERVISOR_KEY_PIN=hashlib.sha256(key).hexdigest())
        receipt = dict(round=ROUND, run_id="2", workflow_sha=ROUTE, source_sha=SOURCE,
                       source_tree=TREE, marker_sha=TAG, authorization_sha256=hashlib.sha256(payload).hexdigest(),
                       kind="qa-d1-reserved-v1", ledger_id="12345678-1234-1234-1234-123456789abc",
                       reserved_at=NOW-2, expires_at=NOW+2)
        with TemporaryDirectory() as d:
            private, public, msg, signed = [Path(d, n) for n in ["priv", "pub", "msg", "sig"]]
            raw = json.dumps(receipt, sort_keys=True).encode()
            msg.write_bytes(raw)
            subprocess.run(["openssl", "genpkey", "-algorithm", "ED25519", "-out", private], check=True)
            subprocess.run(["openssl", "pkey", "-in", private, "-pubout", "-out", public], check=True)
            subprocess.run(["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", private, "-in", msg,
                            "-out", signed], check=True)
            ledger_key = public.read_bytes()
            env.update(D1_RECEIPT=pack(raw), D1_RECEIPT_SIG=pack(signed.read_bytes()),
                       D1_RECEIPT_KEY=pack(ledger_key), D1_RECEIPT_KEY_PIN=hashlib.sha256(ledger_key).hexdigest(),
                       D1_LEDGER_ID=receipt["ledger_id"])
        tag_name = "atrio-qa-consumed-60"
        run = dict(id=2, workflow_id=3, head_sha=ROUTE, run_attempt=1, head_branch="main",
                   event="workflow_dispatch", path=".github/workflows/qa-emissao-qa-autorizada.yml",
                   actor={"login": OWNER}, head_repository={"full_name": REPO})
        rules = dict(id=IMMUTABLE_RULESET, source=REPO, source_type="Repository", target="tag",
                     enforcement="active", bypass_actors=[],
                     conditions={"ref_name": {"include": ["refs/tags/atrio-qa-consumed-*"],
                                               "exclude": []}},
                     rules=[{"type": "deletion"}, {"type": "update"}])
        marker = {"ref": "refs/tags/" + tag_name, "object": {"type": "tag", "sha": TAG}}
        tag_obj = {"sha": TAG, "tag": tag_name, "message": json.dumps(
            context, sort_keys=True, separators=(",", ":")),
            "object": {"sha": ROUTE, "type": "commit",
                       "url": f"https://api.github.com/repos/{REPO}/git/commits/{ROUTE}"}}
        responses = {"/actions/runs/2": run, f"/git/commits/{SOURCE}": {
            "sha": SOURCE, "tree": {"sha": TREE}}, f"/rulesets/{IMMUTABLE_RULESET}": rules,
                     f"/rulesets/{CREATION_RULESET}": dict(rules, id=CREATION_RULESET,
                         rules=[{"type":"creation"}], bypass_actors=[{"actor_type":"User",
                                      "actor_id":OWNER_ID,"bypass_mode":"always"}]),
            f"/git/ref/tags/{tag_name}": marker, f"/git/tags/{TAG}": tag_obj}

        def get(path, token):
            self.assertEqual(token, "sandbox-placeholder")
            return responses[path]

        self.assertEqual(preflight(env, get, lambda: NOW), hashlib.sha256(payload).hexdigest())
        with self.assertRaisesRegex(Deny, "^MISSING_SIGNED_INPUT$"):
            preflight(dict(env, D1_RECEIPT=""), get, lambda: NOW)
        with self.assertRaisesRegex(Deny, "^LEDGER_MISMATCH$"):
            preflight(dict(env, D1_LEDGER_ID="aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"), get, lambda: NOW)
        self.assertEqual(verified_context(env, get, lambda: NOW)["expires"], NOW+1)
        with self.assertRaisesRegex(Deny, "^EXPIRED$"):
            preflight(env, get, lambda: NOW+1)
        creator_rule = responses[f"/rulesets/{CREATION_RULESET}"]
        creator_rule["bypass_actors"] = []
        with self.assertRaisesRegex(Deny, "^UNVERIFIED_CREATION_RULESET$"):
            preflight(env, get, lambda: NOW)
        creator_rule["bypass_actors"] = [{"actor_type":"User","actor_id":OWNER_ID,"bypass_mode":"always"}]
        tag_obj["message"] = "{}"
        with self.assertRaisesRegex(Deny, "^TAG_RUN_MISMATCH$"):
            preflight(env, get, lambda: NOW)
        tag_obj["message"] = json.dumps(context, sort_keys=True, separators=(",", ":"))
        del rules["bypass_actors"]
        with self.assertRaisesRegex(Deny, "^UNVERIFIED_RULESET$"):
            preflight(env, get, lambda: NOW)
