import sys
from pathlib import Path
import tempfile
import unittest
from unittest.mock import Mock,patch
sys.path.insert(0,str(Path(__file__).resolve().parent))
import guardian_qa_general_stage as m
class Stage(unittest.TestCase):
    def test_exact_source_required(self):
        with self.assertRaisesRegex(m.Stop,"published_snapshot_changed"):m.build_candidate("other","boundary")
    def test_candidate_digest_required(self):
        with patch.object(m,"digest",side_effect=[m.BASE,"bad"]),patch.object(m,"compose",return_value=("candidate",1)):
            with self.assertRaisesRegex(m.Stop,"candidate_not_approved"):m.build_candidate("source","boundary")
    def test_preflight_never_creates(self):
        call=Mock()
        with patch.object(m,"preflight",return_value=(m.PREFIX+"old","candidate")):
            m.stage(call,"boundary",False,verify=Mock())
        call.assert_not_called()
    def test_release_changed_blocks_creation(self):
        call=Mock(return_value={"rulesetName":m.PREFIX+"other"})
        with patch.object(m,"preflight",return_value=(m.PREFIX+"old","candidate")):
            with self.assertRaisesRegex(m.Stop,"release_changed_before_stage"):m.stage(call,"boundary",True,verify=Mock())
        self.assertEqual(call.call_count,1)
    def test_stage_never_patches_and_records_private_manifest(self):
        old=m.PREFIX+"old";new=m.PREFIX+"new"
        call=Mock(side_effect=[{"rulesetName":old},{"name":new},{"name":new,"source":{"files":[{"content":"candidate"}]}},{"rulesetName":old}])
        with tempfile.TemporaryDirectory() as tmp,patch.object(m,"preflight",return_value=(old,"candidate")),patch.object(m,"digest",return_value=m.CANDIDATE):
            m.stage(call,"boundary",True,verify=Mock(),home=Path(tmp))
            p=Path(tmp)/"guardian-general-stage-new.json"
            self.assertEqual(p.stat().st_mode&0o777,0o600)
            self.assertIn('"published": false',p.read_text())
        self.assertEqual([x.args[0] for x in call.call_args_list],["GET","POST","GET","GET"])
        self.assertEqual(call.call_args_list[1].args[1],m.RULES+"rulesets")
    def test_reserved_endpoint_and_wrong_project_denied(self):
        call=m.client("mock_token_not_for_real_network")
        for method,url,body in [("PATCH",m.RELEASE,{}),("POST",m.AUTH+":update",{}),("GET",m.FS+"users/private/account",None),("GET",m.RULES.replace(m.PROJECT,"atrio-catolico")+"releases/cloud.firestore",None)]:
            with self.assertRaisesRegex(m.Stop,"endpoint_denied"):call(method,url,body)
    def test_conflict_stops_before_signing(self):
        call=Mock()
        call.return_value={"name":"unexpected"}
        with patch.object(m,"snapshot",return_value=(m.PREFIX+"old","source")),patch.object(m,"build_candidate",return_value=("candidate",124)),patch.object(m,"lookup",return_value={}),patch.object(m,"verified",return_value=True):
            with self.assertRaisesRegex(m.Stop,"fixture_conflict_1"):m.preflight(call,"boundary",verify=Mock())
        self.assertEqual(call.call_count,1)
    def test_stage_preflight_does_not_need_signing(self):
        call=Mock(side_effect=[None]*len(m.FIXTURES)+[{"fields":{"enabled":{"booleanValue":True}}}])
        with patch.object(m,"snapshot",return_value=(m.PREFIX+"old","source")),patch.object(m,"build_candidate",return_value=("candidate",124)),patch.object(m,"lookup",return_value={}),patch.object(m,"verified",return_value=True):
            self.assertEqual(m.preflight(call,"boundary",verify=Mock()),(m.PREFIX+"old","candidate"))
        self.assertEqual(call.call_count,len(m.FIXTURES)+1)
        self.assertTrue(all(x.args[0]=="GET" for x in call.call_args_list))
    def test_signing_missing_does_not_issue_jwt(self):
        call=Mock(return_value={"permissions":[]})
        with self.assertRaisesRegex(m.Stop,"signJwt_not_authorized"):m.check_signing(call)
        self.assertEqual(call.call_count,1)
        self.assertEqual(call.call_args.args[1],m.IAM)
if __name__=="__main__":unittest.main()
