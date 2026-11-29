import unittest
from scripts import guardian_qa_wif_commit_rotation as r

class RotationTests(unittest.TestCase):
    def provider(self,sha=r.OLD):
        condition=" && ".join("assertion."+k+" == '"+v+"'" for k,v in {**r.REQUIRED,"sha":sha}.items())
        return {"name":"projects/"+r.NUMBER+"/locations/global/workloadIdentityPools/"+r.POOL+"/providers/"+r.PROVIDER,"state":"ACTIVE","oidc":{"issuerUri":"https://token.actions.githubusercontent.com"},"attributeCondition":condition}
    def test_exact_old_and_new(self):
        p=self.provider()
        condition,sha=r.validate(p)
        self.assertEqual(sha,r.OLD)
        p["attributeCondition"]=condition.replace(r.OLD,r.NEW)
        self.assertEqual(r.validate(p)[1],r.NEW)
    def test_or_or_missing_guard_rejected(self):
        for value in [self.provider()["attributeCondition"]+" || true","assertion.sha == '"+r.OLD+"'"]:
            p=self.provider();p["attributeCondition"]=value
            with self.assertRaises(r.Stop):r.validate(p)
    def test_wrong_project_issuer_and_sha_rejected(self):
        for patch in [{"name":"other"},{"oidc":{"issuerUri":"https://example.invalid"}},{"state":"DELETED"},{"attributeCondition":self.provider("b"*40)["attributeCondition"]}]:
            with self.assertRaises(r.Stop):r.validate({**self.provider(),**patch})
if __name__=="__main__":unittest.main()
