"""Structural checks of round 57 protected route; no real signing in CI."""
from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
ROUTE = ROOT / ".github/workflows/qa-geral-celular-57-https.yml"


class Round57RouteTest(unittest.TestCase):
    def test_dispatch_only_and_founder(self):
        data = ROUTE.read_text()
        for job in ("build", "sign"):
            block = data.split("  " + job + ":\n", 1)[1].split("\n  sign:", 1)[0]
            for gate in ("github.event_name == 'workflow_dispatch'",
                         "inputs.confirm_delivery",
                         "inputs.highest_issued_code == '56'",
                         "(inputs.installed_code == '55' || inputs.installed_code == '56')",
                         "inputs.source_sha == '97a6cf2155e83545d0b7d27f975fc20e192c97ea'",
                         "github.ref == 'refs/heads/main'", "github.ref_protected",
                         "github.run_attempt == 1",
                         "github.actor == 'josuepradodeoliveiracosta-gif'"):
                self.assertIn(gate, block)
        self.assertIn("default: false", data)
        self.assertIn("CANDIDATE_TREE: bf5b49cff71ae828ea89f7ac860d1a67a93fe272", data)
        self.assertIn('[[ "$INSTALLED_CODE" == "55" || "$INSTALLED_CODE" == "56" ]]', data)
        self.assertIn('[[ "$HIGHEST_ISSUED_CODE" == "56" ]]', data)
        self.assertEqual(data.count("environment: qa-geral-celular-assinatura"), 2)
        self.assertEqual(data.count("github.ref_protected"), 2)
        self.assertEqual(data.count("inputs.highest_issued_code == '56'"), 2)

    def test_separation_and_encrypted_artifacts(self):
        data = ROUTE.read_text()
        build, sign = data.split("  sign:\n", 1)
        self.assertNotIn("ATRIO_QA_CELULAR_KEYSTORE_BASE64", build)
        self.assertIn("scripts/qa_geral_celular_build57_https.sh candidate", build)
        self.assertIn('age -r "$QA_TRANSFER_RECIPIENT"', build)
        self.assertIn("qa57.apk.age", build)
        self.assertIn("qa57-transfer-cifrada", sign)
        verification = sign.split("      - name: Assinar somente", 1)[0]
        self.assertNotIn("ATRIO_QA_CELULAR_KEYSTORE_BASE64", verification)
        self.assertIn("sha256sum -c -", verification)
        self.assertIn("scripts.qa_geral_celular_round57 metadata", verification)
        self.assertIn("scripts.qa_geral_celular_round57 proof", sign)
        self.assertIn("63b26756491bb0103e44e561d63c5481c0d9a6e7374b322ff4e97e1cd5629e57", sign)
        self.assertIn("atrio-qa57.apk.age", sign)
        self.assertIn("retention-days: 1", sign)
        self.assertIn('for area in ("login", "cadastro", "boas-vindas", "participacao"):', build)


if __name__ == "__main__":
    unittest.main()
