import sys
from pathlib import Path
import unittest
from unittest.mock import Mock,MagicMock
sys.path.insert(0,str(Path(__file__).resolve().parent))
import guardian_qa_general_remote_rules_ci as m
from guardian_qa_general_disabled_identities import Stop

class RemoteRules(unittest.TestCase):
    def env(self):
        return dict(m.EXPECTED,GITHUB_SHA="a"*40)
    def test_context(self):
        m.validate(self.env())
        for key in m.EXPECTED:
            d=self.env();d[key]="other"
            with self.assertRaises(Stop):m.validate(d)
    def test_credentials_denied(self):
        d=self.env();d["GOOGLE_APPLICATION_CREDENTIALS"]="private.json"
        with self.assertRaises(Stop):m.validate(d)
    def test_billing_stops_before_rules(self):
        f=Mock(return_value={"projectId":m.PROJECT,"billingEnabled":True})
        with self.assertRaises(Stop):m.fetch_rules(f)
        self.assertEqual(f.call_count,1)
    def test_only_three_gets(self):
        name=f"projects/{m.PROJECT}/rulesets/x"
        f=Mock(side_effect=[{"projectId":m.PROJECT,"billingEnabled":False},
            {"name":f"projects/{m.PROJECT}/releases/cloud.firestore","rulesetName":name},
            {"name":name,"source":{"files":[{"content":"private rules"}]}}])
        self.assertEqual(m.fetch_rules(f),b"private rules")
        self.assertEqual(f.call_count,3)
        self.assertTrue(all(c.args[0]=="GET" for c in f.call_args_list))
    def test_allowlist_and_consumer(self):
        opener=Mock();res=MagicMock()
        res.__enter__.return_value.read.return_value=b'{}'
        opener.open.return_value=res
        f=m.reader("fake_test_token_not_for_network",opener)
        f("GET",m.BILLING);f("GET",m.RULES+"releases/cloud.firestore")
        for c in opener.open.call_args_list:
            self.assertEqual(c.args[0].get_header("X-goog-user-project"),m.PROJECT)
        for method,url in [("POST",m.BILLING),("GET","https://firestore.googleapis.com/v1/projects/x"),("GET",m.RULES+"rulesets/../../other"),("GET",m.RULES+"rulesets/x?foo=y")]:
            with self.assertRaises(Stop):f(method,url)
        self.assertEqual(opener.open.call_count,2)
    def test_sanitized_environment(self):
        d=m.sanitized_env({"PATH":"/bin","JAVA_HOME":"/java","QA_RULES_ACCESS_TOKEN":"secret","ACTIONS_ID_TOKEN_REQUEST_TOKEN":"secret","GITHUB_TOKEN":"secret","GOOGLE_APPLICATION_CREDENTIALS":"secret","GUARDIAN_V2_ENABLED":"true"})
        self.assertEqual(set(d),{"PATH","JAVA_HOME","CI","GCLOUD_PROJECT","GOOGLE_CLOUD_PROJECT"})
    def test_unknown_rules_fail_closed_without_execution(self):
        f=Mock()
        with self.assertRaisesRegex(Stop,"deployed_rules_variant_requires_review"):
            m.run_regression(b"private different source",f)
        f.assert_not_called()
    def test_regression_runs_three_fixed_local_phases(self):
        import io
        from contextlib import redirect_stdout
        data=(m.ROOT/"firebase/qa-geral-celular/firestore.rules").read_bytes()
        calls=[]
        def fake(args,**kwargs):
            calls.append((args,kwargs["env"]))
            kwargs["stdout"].write(b"PRIVATE_LINE_DO_NOT_PRINT\n")
            if len(calls)==1:Path(args[-1]).write_text("candidate private")
            return Mock(returncode=0)
        out=io.StringIO()
        with redirect_stdout(out):m.run_regression(data,fake)
        self.assertEqual(len(calls),4)
        self.assertNotIn("PRIVATE_LINE",out.getvalue())
        self.assertIn('"CANDIDATE": 0',out.getvalue())
        self.assertNotIn("GUARDIAN_GENERAL_CANDIDATE",calls[1][1])
        self.assertIn("GUARDIAN_GENERAL_CANDIDATE",calls[2][1])
        self.assertEqual(calls[3][0][-1],"node guardian-qa-general-boundary.test.mjs && node guardian-qa-general-shadow.test.mjs && node guardian-qa-general-feed-shadow.test.mjs")
    def test_published_variant_runs_native_contract_in_both_phases(self):
        from unittest.mock import patch
        data=b"private synthetic fixture for unit only"
        digest="74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568"
        calls=[]
        def fake(args,**kwargs):
            calls.append((args,kwargs["env"]))
            if len(calls)==1:Path(args[-1]).write_text("candidate")
            return Mock(returncode=0)
        with patch.object(m.hashlib,"sha256",return_value=Mock(hexdigest=Mock(return_value=digest))):
            m.run_regression(data,fake)
        self.assertEqual(len(calls),4)
        self.assertEqual(calls[1][1]["GUARDIAN_GENERAL_PUBLISHED_CONTRACT"],"baseline")
        self.assertEqual(calls[2][1]["GUARDIAN_GENERAL_PUBLISHED_CONTRACT"],"candidate")
        self.assertTrue(calls[1][1]["GUARDIAN_GENERAL_CANDIDATE"].endswith("/baseline.rules"))
        self.assertTrue(calls[2][1]["GUARDIAN_GENERAL_CANDIDATE"].endswith("/candidate.rules"))
        for i in (1,2):self.assertIn("node guardian-qa-general-published-contract.test.mjs",calls[i][0][-1])
    def test_live_snapshot_changed_stops_before_regression(self):
        from unittest.mock import patch
        with patch.dict(m.os.environ,dict(self.env(),QA_RULES_ACCESS_TOKEN="fake_test_token_not_for_network"),clear=True), patch.object(m,"fetch_rules",return_value=b"changed"), patch.object(m,"run_regression") as run:
            self.assertEqual(m.main(),2)
            run.assert_not_called()
if __name__=="__main__":unittest.main()
