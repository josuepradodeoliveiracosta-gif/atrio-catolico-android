import hashlib
import json
import os
import subprocess
import sys
import tempfile
import unittest
from copy import deepcopy
from pathlib import Path
from scripts.qa_presign_guard import Deny, require_proof

REPO = "josuepradodeoliveiracosta-gif/atrio-catolico-android"
MARKER = "ecd01747fe63f4300b2d6fbafe591b57332b1ef5"
NOW = 1_790_000_000


class FakeReceipt:
    def __init__(self, root):
        self.root = root
        self.secret = root / "private.pem"
        self.public = root / "public.pem"
        subprocess.run(["openssl", "genpkey", "-algorithm", "ED25519",
                        "-out", self.secret], check=True)
        subprocess.run(["openssl", "pkey", "-in", self.secret, "-pubout",
                        "-out", self.public], check=True)
        self.expected = dict(repo=REPO, attempt=1, ruleset_id=28666633, marker_sha=MARKER,
                             run_id=876, workflow_id=129, route_sha="a" * 40,
                             source_sha="b" * 40, source_tree="c" * 40,
                             round=60, scope="fixture", environment="no-key")
        self.permit = dict(self.expected, issued=NOW - 10, expires=NOW + 20)
        self.ruleset = dict(id=28666633, source=REPO, source_type="Repository",
                            target="tag", enforcement="active", bypass_actors=[],
                            rules=[{"type": "update"}, {"type": "deletion"}],
                            conditions={"ref_name": {"include": ["refs/tags/qa-ledger-fixture-*"],
                                                      "exclude": []}})
        self.marker = {"ref": "refs/tags/qa-ledger-fixture-once-01",
                       "object": {"type": "commit", "sha": MARKER}}
        self.run = dict(id=876, workflow_id=129, head_sha="a" * 40,
                        run_attempt=1, head_branch="test/qa-presign-fail-closed",
                        event="pull_request")

    def verify(self, *, permit=None, signature=None, expected=None, marker=...,
               ruleset=None, run=None, pin=None, fixture=True, payload=None):
        p = self.permit if permit is None else permit
        blob = json.dumps(p, sort_keys=True).encode() if payload is None else payload
        message, sig = (self.root / n for n in ("payload", "sig"))
        message.write_bytes(blob)
        subprocess.run(["openssl", "pkeyutl", "-sign", "-rawin", "-inkey", self.secret,
                        "-in", message, "-out", sig], check=True)
        key = self.public.read_bytes()
        return require_proof(blob, sig.read_bytes() if signature is None else signature, key,
                             pinned_sha256=hashlib.sha256(key).hexdigest() if pin is None else pin,
                             expected=self.expected if expected is None else expected,
                             marker=self.marker if marker is ... else marker,
                             ruleset=self.ruleset if ruleset is None else ruleset,
                             run=self.run if run is None else run, now=NOW, fixture=fixture)


class GuardTest(unittest.TestCase):
    def setUp(self):
        t = tempfile.TemporaryDirectory()
        self.addCleanup(t.cleanup)
        self.f = FakeReceipt(Path(t.name))

    def test_valid(self):
        self.assertIs(self.f.verify(), True)

    def test_fail_closed(self):
        f = self.f
        wrong_mark = deepcopy(f.marker)
        wrong_mark["object"]["sha"] = "d" * 40
        no_visibility = dict(f.ruleset)
        del no_visibility["bypass_actors"]
        cases = {
            "BAD_SIGNATURE": {"signature": b"0" * 64},
            "UNTRUSTED_KEY": {"pin": "0" * 64},
            "WRONG_AUTHORIZATION": {"permit": dict(f.permit, source_sha="e" * 40)},
            "WRONG_RUN": {"run": dict(f.run, id=877)},
            "WRONG_CONTEXT": {"permit": dict(f.permit, attempt=2),
                              "expected": dict(f.expected, attempt=2)},
            "EXPIRED": {"permit": dict(f.permit, expires=NOW)},
            "DUPLICATE_KEY": {"payload": b'{"round":60,"round":61}'},
        }
        for code, inputs in cases.items():
            with self.subTest(code=code), self.assertRaisesRegex(Deny, "^" + code + "$"):
                f.verify(**inputs)
        for inputs in ({"marker": None}, {"marker": wrong_mark}):
            with self.subTest(inputs=inputs), self.assertRaisesRegex(Deny, "^WRONG_MARKER$"):
                f.verify(**inputs)
        for ruleset in (no_visibility, dict(f.ruleset, bypass_actors=[{}]),
                        dict(f.ruleset, enforcement="disabled")):
            with self.subTest(ruleset=ruleset), self.assertRaisesRegex(Deny, "^UNVERIFIED_RULESET$"):
                f.verify(ruleset=ruleset)
        with self.assertRaisesRegex(Deny, "^WRONG_SCOPE$"):
            f.verify(fixture=False)

    def test_does_not_accept_old_rounds(self):
        f = self.f
        with self.assertRaisesRegex(Deny, "^WRONG_SCOPE$"):
            f.verify(permit=dict(f.permit, scope="qa-sign", round=59,
                                 environment="qa-geral-celular-assinatura"),
                     expected=dict(f.expected, scope="qa-sign", round=59,
                                   environment="qa-geral-celular-assinatura"), fixture=False)


def simulate(name):
    with tempfile.TemporaryDirectory() as area:
        fixture = FakeReceipt(Path(area))
        if name == "with-mark":
            result = fixture.verify()
        elif name == "missing-mark":
            try:
                fixture.verify(marker=None)
            except Deny as error:
                if str(error) != "WRONG_MARKER":
                    raise
                result = False
            else:
                raise RuntimeError("A marca ausente nunca pode liberar a próxima etapa")
        else:
            raise ValueError("Unknown fixture")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write(f"approved={str(result).lower()}\n")


if __name__ == "__main__":
    simulate(sys.argv[1])
