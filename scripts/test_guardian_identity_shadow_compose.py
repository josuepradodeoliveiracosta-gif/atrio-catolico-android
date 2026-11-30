import unittest
from scripts import guardian_qa_compose_rules as original
import sys
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parent))
import guardian_identity_shadow_compose as candidate

def source(body):
    return "rules_version = '2'; service cloud.firestore { match /databases/{database}/documents { "+body+" } }"

class ShadowCompose(unittest.TestCase):
    def setUp(self):
        self.legacy=source("match /posts/{id} { allow read: if true || false; }")
        self.boundary=source("match /feed_posts/fixed { allow get: if false; }")
        self.result,self.n=original.compose(self.legacy,self.boundary)
    def check(self,result):
        candidate.validate_composed(self.legacy,self.boundary,result,self.n)
    def test_two_siblings_without_relaxing_input_parser(self):
        with self.assertRaisesRegex(ValueError,"unsupported_root_structure"):
            original.structure(self.result)
        self.check(self.result)
    def test_guard_missing(self):
        with self.assertRaises(ValueError):
            self.check(self.result.replace(original.IDENTITY_GUARD,"true",1))
    def test_boundary_changed(self):
        with self.assertRaises(ValueError):
            self.check(self.result.replace("allow get: if false;","allow get: if true;"))
    def test_extra_sibling_denied(self):
        extra=" match /databases/{database}/documents { match /evil/{id} { allow read: if true; } } "
        with self.assertRaises(ValueError):
            self.check(self.result[:self.result.rfind("}")]+extra+"}")
    def test_marker_missing(self):
        with self.assertRaises(ValueError):
            self.check(self.result.replace(original.MARKER,"MISSING"))
    def test_real_public_baseline(self):
        result,n=candidate.candidate()
        self.assertEqual(n,177)
        self.assertEqual(result.count(original.IDENTITY_GUARD),177)
        self.assertEqual(result.count(original.GUARD),176)

if __name__=="__main__":
    unittest.main()
