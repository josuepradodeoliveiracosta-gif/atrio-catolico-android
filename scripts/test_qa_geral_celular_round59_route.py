"""Structural checks of round 59 protected route; no real signing in CI."""
from pathlib import Path
import unittest
from unittest.mock import patch
from scripts import qa_geral_celular_round59_once as once

ROOT = Path(__file__).resolve().parents[1]
ROUTE = ROOT / ".github/workflows/qa-geral-celular-59-https.yml"


class Round59RouteTest(unittest.TestCase):
    def test_dispatch_only_and_founder(self):
        data = ROUTE.read_text()
        for job in ("build", "sign"):
            block = data.split("  " + job + ":\n", 1)[1].split("\n  sign:", 1)[0]
            for gate in ("github.event_name == 'workflow_dispatch'",
                         "inputs.confirm_delivery",
                         "inputs.highest_issued_code == '57'",
                         "(inputs.installed_code == '56' || inputs.installed_code == '57')",
                         "inputs.source_sha == 'f5b8261ad46b328b46d53ddf87c9296812e6333d'",
                         "github.ref == 'refs/heads/main'", "github.ref_protected",
                         "github.run_attempt == 1",
                         "github.actor == 'josuepradodeoliveiracosta-gif'"):
                self.assertIn(gate, block)
        self.assertIn("default: false", data)
        self.assertIn("CANDIDATE_TREE: 8381160420330d9f8a2ed38263ca2f83de68a969", data)
        self.assertIn('[[ "$INSTALLED_CODE" == "56" || "$INSTALLED_CODE" == "57" ]]', data)
        self.assertIn('[[ "$HIGHEST_ISSUED_CODE" == "57" ]]', data)
        self.assertEqual(data.count("environment: qa-geral-celular-assinatura"), 2)
        self.assertEqual(data.count("github.ref_protected"), 3)
        self.assertEqual(data.count("inputs.highest_issued_code == '57'"), 2)

    def test_separation_and_encrypted_artifacts(self):
        data = ROUTE.read_text()
        build, sign = data.split("  sign:\n", 1)
        self.assertNotIn("ATRIO_QA_CELULAR_KEYSTORE_BASE64", build)
        self.assertIn("scripts/qa_geral_celular_build59_https.sh candidate", build)
        self.assertIn('age -r "$QA_TRANSFER_RECIPIENT"', build)
        self.assertIn("qa59.apk.age", build)
        self.assertIn("qa59-transfer-cifrada", sign)
        verification = sign.split("      - name: Assinar somente", 1)[0]
        self.assertNotIn("ATRIO_QA_CELULAR_KEYSTORE_BASE64", verification)
        self.assertIn("sha256sum -c -", verification)
        self.assertIn("scripts.qa_geral_celular_round59 metadata", verification)
        self.assertIn("scripts.qa_geral_celular_round59 proof", sign)
        self.assertIn("63b26756491bb0103e44e561d63c5481c0d9a6e7374b322ff4e97e1cd5629e57", sign)
        self.assertIn("atrio-qa59.apk.age", sign)
        self.assertIn("retention-days: 1", sign)
        self.assertIn('for area in ("login", "cadastro", "boas-vindas", "participacao"):', build)

    def test_single_dispatch_checks_precede_sensitive_steps(self):
        data = ROUTE.read_text()
        self.assertIn("concurrency:\n", data)
        self.assertIn("'qa-geral-celular-emissao-59'", data)
        self.assertIn("cancel-in-progress: false", data)
        build, sign = data.split("  sign:\n", 1)
        guard = "run: python3 -m scripts.qa_geral_celular_round59_once"
        self.assertEqual(data.count(guard + "\n"), 2)
        self.assertLess(build.split("  build:\n", 1)[1].index(guard + "\n"), build.split("  build:\n", 1)[1].index("secrets.ATRIO_QA_CELULAR_GOOGLE_SERVICES_JSON"))
        self.assertLess(sign.index(guard), sign.index("secrets.ATRIO_QA_CELULAR_KEYSTORE_BASE64"))


class Round59OnceTest(unittest.TestCase):
    def setUp(self):
        self.sha = "a" * 40
        self.run = {"id": 123, "head_sha": self.sha, "head_branch": "main",
                    "event": "workflow_dispatch", "run_attempt": 1}

    def test_single_current_dispatch_allowed(self):
        once.validate_history({"total_count": 1, "workflow_runs": [self.run]}, 123, self.sha)

    def test_missing_or_duplicate_history_denied(self):
        for payload in (None, {}, {"total_count": 0, "workflow_runs": []},
                        {"total_count": 2, "workflow_runs": [self.run]},
                        {"total_count": 1, "workflow_runs": [self.run, self.run]},
                        {"total_count": True, "workflow_runs": [self.run]}):
            with self.subTest(payload=payload), self.assertRaises(ValueError):
                once.validate_history(payload, 123, self.sha)

    def test_wrong_run_branch_sha_event_and_attempt_denied(self):
        for key, value in (("id", 122), ("head_sha", "b"*40),
                           ("head_branch", "other"), ("event", "pull_request"),
                           ("run_attempt", 2)):
            with self.subTest(key=key), self.assertRaises(ValueError):
                once.validate_history({"total_count": 1, "workflow_runs": [dict(self.run, **{key: value})]},
                                      123, self.sha)

    def test_network_or_invalid_history_fails_closed(self):
        for error in (OSError("network"), ValueError("invalid"), KeyError("missing")):
            with patch.object(once, "check_current_dispatch", side_effect=error), patch.object(once.sys, "argv", ["guard"]):
                self.assertEqual(once.main(), 1)

    def test_preflight_empty_only(self):
        once.validate_preflight({"total_count": 0, "workflow_runs": []})
        for data in ({"total_count": 1, "workflow_runs": [self.run]}, None,
                     {"total_count": 0, "workflow_runs": [self.run]}):
            with self.assertRaises(ValueError):
                once.validate_preflight(data)

    def test_only_transient_queries_are_retried(self):
        import os
        env = {"GITHUB_REF": "refs/heads/main", "GITHUB_RUN_ATTEMPT": "1",
               "GITHUB_EVENT_NAME": "workflow_dispatch", "GITHUB_RUN_ID": "123",
               "GITHUB_SHA": self.sha}
        empty = {"total_count": 0, "workflow_runs": []}
        valid = {"total_count": 1, "workflow_runs": [self.run]}
        dup = {"total_count": 2, "workflow_runs": [self.run, self.run]}
        with patch.dict(os.environ, env, clear=True), patch.object(once, "sleep") as pause:
            with patch.object(once, "fetch_history", side_effect=[empty, valid]) as fetch:
                once.check_current_dispatch()
                self.assertEqual(fetch.call_count, 2)
            with patch.object(once, "fetch_history", return_value=dup) as fetch:
                with self.assertRaises(once.Refused):
                    once.check_current_dispatch()
                self.assertEqual(fetch.call_count, 1)
            with patch.object(once, "fetch_history", return_value=empty) as fetch:
                with self.assertRaises(once.Temporary):
                    once.check_current_dispatch()
                self.assertEqual(fetch.call_count, 4)
            self.assertEqual(pause.call_count, 4)

    def test_preflight_route_has_no_secrets_or_dispatch(self):
        data = ROUTE.read_text().split("  preflight:\n", 1)[1].split("  review:\n", 1)[0]
        self.assertIn("github.event_name == 'push'", data)
        self.assertIn("round59_once --preflight", data)
        self.assertNotIn("secrets.", data)
        self.assertNotIn("environment:", data)



class Round59HttpTest(unittest.TestCase):
    """Exercise the real HTTP parser and CLI with mocked transport, never the network."""

    def setUp(self):
        import os
        self.env = {"GITHUB_REF": "refs/heads/main", "GITHUB_RUN_ATTEMPT": "1",
                    "GITHUB_EVENT_NAME": "workflow_dispatch", "GITHUB_RUN_ID": "123",
                    "GITHUB_SHA": "a" * 40}
        self.run = {"id": 123, "head_sha": "a" * 40, "head_branch": "main",
                    "event": "workflow_dispatch", "run_attempt": 1}
        self.valid = {"total_count": 1, "workflow_runs": [self.run]}
        self.empty = {"total_count": 0, "workflow_runs": []}

    def response(self, payload=None, raw=None, url=None, status=200):
        import io
        import json
        response = io.BytesIO(raw if raw is not None else json.dumps(payload).encode())
        response.status = status
        response.geturl = lambda: once.RUNS_URL if url is None else url
        return response

    def exercise(self, replies, expected, code=None, preflight=False, changes=None,
                 calls=1):
        import contextlib
        import io
        import os
        env = dict(self.env)
        if preflight:
            env["GITHUB_EVENT_NAME"] = "push"
        env.update(changes or {})
        args = ["guard", "--preflight"] if preflight else ["guard"]
        stdout, stderr = io.StringIO(), io.StringIO()
        with patch.dict(os.environ, env, clear=True), patch.object(once.sys, "argv", args), \
                patch.object(once, "urlopen", side_effect=replies) as fetch, \
                patch.object(once, "sleep") as pause, \
                contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            self.assertEqual(once.main(), expected)
        self.assertEqual(fetch.call_count, calls)
        self.assertEqual(pause.call_count, max(0, calls - 1))
        for call in fetch.call_args_list:
            request = call.args[0]
            self.assertEqual(request.full_url, once.RUNS_URL)
            self.assertEqual(request.get_method(), "GET")
            self.assertIsNone(request.get_header("Authorization"))
            self.assertEqual(call.kwargs["timeout"], 15)
        if code:
            self.assertIn("Emissao 59 recusada: " + code, stderr.getvalue())
        self.assertNotIn("PRIVATE_TEST_MARKER", stdout.getvalue() + stderr.getvalue())

    def test_http_positive_and_preflight(self):
        self.exercise([self.response(self.valid)], 0)
        self.exercise([self.response(self.empty)], 0, preflight=True)
        self.exercise([self.response(self.valid)], 1, "PREFLIGHT_NOT_EMPTY", preflight=True)

    def test_transient_transport_recovers(self):
        from urllib.error import HTTPError, URLError
        for failure in (TimeoutError("PRIVATE_TEST_MARKER"),
                        URLError("PRIVATE_TEST_MARKER"),
                        HTTPError(once.RUNS_URL, 503, "PRIVATE_TEST_MARKER", {}, None),
                        HTTPError(once.RUNS_URL, 429, "PRIVATE_TEST_MARKER", {}, None)):
            with self.subTest(failure=type(failure).__name__):
                self.exercise([failure, self.response(self.valid)], 0, calls=2)
        self.exercise([self.response(self.empty), self.response(self.valid)], 0, calls=2)

    def test_http_invalid_fails_closed_without_retry(self):
        from urllib.error import HTTPError
        cases = [
            (HTTPError(once.RUNS_URL, 403, "PRIVATE_TEST_MARKER", {}, None), "HTTP_403"),
            (self.response(raw=b"PRIVATE_TEST_MARKER"), "JSON"),
            (self.response({"total_count": True, "workflow_runs": []}), "SCHEMA"),
            (self.response(self.valid, url="https://example.invalid/PRIVATE_TEST_MARKER"), "REDIRECT"),
            (self.response(self.valid, status=503), "HTTP_UNEXPECTED"),
            (self.response({"total_count": 2, "workflow_runs": [self.run, self.run]}), "NOT_EXCLUSIVE"),
            (self.response({"total_count": 1, "workflow_runs": [dict(self.run, id=124)]}), "RUN_IDENTITY"),
        ]
        for reply, code in cases:
            with self.subTest(code=code):
                self.exercise([reply], 1, code)

    def test_persistent_failure_and_local_refusals(self):
        self.exercise([self.response(self.empty) for _ in range(4)], 1, "NOT_VISIBLE", calls=4)
        self.exercise([TimeoutError("PRIVATE_TEST_MARKER") for _ in range(4)], 1, "NETWORK", calls=4)
        for changes, code in [
            ({"GITHUB_RUN_ATTEMPT": "2"}, "LOCAL_ATTEMPT"),
            ({"GITHUB_REF": "refs/heads/other"}, "LOCAL_REF"),
            ({"GITHUB_EVENT_NAME": "push"}, "LOCAL_EVENT"),
            ({"GITHUB_RUN_ID": "invalid"}, "LOCAL_IDENTITY"),
        ]:
            with self.subTest(code=code):
                self.exercise([], 1, code, changes=changes, calls=0)


if __name__ == "__main__":
    unittest.main()
