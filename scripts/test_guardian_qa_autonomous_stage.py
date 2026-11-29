import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from scripts import guardian_qa_autonomous_stage as s

class StageTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory()
        self.addCleanup(self.tmp.cleanup)
        self.root=Path(self.tmp.name)
        self.old="projects/"+s.PROJECT+"/rulesets/old"
        self.new="projects/"+s.PROJECT+"/rulesets/new"
        self.data=b"synthetic"
        self.m={"project":s.PROJECT,"oldRuleset":self.old,"candidateSha256":s.sha(self.data),"published":False}
        self.calls=[]
        self.disabled=True
        self.fail_post=False
        self.occupied=False
        self.changed=False
        self.patch=patch.object(s,"snapshot",return_value=(self.old,"baseline"))
        self.patch.start();self.addCleanup(self.patch.stop)
        self.hashpatch=patch.object(s,"BASE",s.sha(b"baseline"))
        self.hashpatch.start();self.addCleanup(self.hashpatch.stop)
    def call(self,method,url,body=None,missing=False):
        self.calls.append((method,url))
        if url==s.AUTH+":lookup":
            uid=body["localId"][0];role=s.ROLES[uid]
            return {"users":[{"localId":uid,"disabled":self.disabled,"displayName":s.MARK+role,"customAttributes":json.dumps({"guardianQaRole":role}),"email":"test@example.invalid","providerUserInfo":[{"providerId":"password"}]}]}
        if url==s.RELEASE:return {"rulesetName":self.new if self.changed else self.old}
        if url==s.RULES+"rulesets":
            if self.fail_post:raise s.Stop("ambiguous")
            return {"name":self.new}
        if url==s.RULES+"rulesets/new":return {"name":self.new,"source":{"files":[{"content":"synthetic"}]}}
        if url==s.FS+"app_config/community_feed":return {"fields":{"forumRetired":{"booleanValue":True}}}
        if missing:return {} if self.occupied else None
        raise AssertionError("unexpected")
    def execute(self,apply=False):
        s.stage(self.root,self.call,apply,verify=lambda:None,review=lambda root:(self.m,self.data))
    def creates(self):return sum(m=="POST" and u==s.RULES+"rulesets" for m,u in self.calls)
    def test_dry_run(self):
        self.execute();self.assertEqual(self.creates(),0)
    def test_stage_and_idempotent_receipt(self):
        self.execute(True);self.assertEqual(self.creates(),1)
        self.execute(True);self.assertEqual(self.creates(),1)
    def test_enabled_fixture_blocks(self):
        self.disabled=False
        with self.assertRaises(s.Stop):self.execute(True)
        self.assertEqual(self.creates(),0)
    def test_occupied_path_blocks(self):
        self.occupied=True
        with self.assertRaises(s.Stop):self.execute(True)
        self.assertEqual(self.creates(),0)
    def test_changed_release_blocks(self):
        self.changed=True
        with self.assertRaises(s.Stop):self.execute(True)
        self.assertEqual(self.creates(),0)
    def test_ambiguous_post_not_repeated(self):
        self.fail_post=True
        with self.assertRaises(s.Stop):self.execute(True)
        with self.assertRaises(s.Stop):self.execute(True)
        self.assertEqual(self.creates(),1)
    def test_invalid_manifest_blocks(self):
        with self.assertRaises((s.Stop,OSError)):s.reviewed(self.root)
if __name__=="__main__":unittest.main()
