import contextlib
import io
import os
import unittest
from unittest.mock import patch
from scripts import guardian_qa_autonomous_wif_regression as w
from guardian_qa_general_remote_rules_ci import EXPECTED

class WifRegressionTests(unittest.TestCase):
    def test_invalid_context_no_read(self):
        with patch.dict(os.environ,{},clear=True),patch.object(w,"fetch_rules") as f,contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(w.main(),2)
            f.assert_not_called()
    def test_token_removed_before_private_regression(self):
        env={**EXPECTED,"GITHUB_SHA":"a"*40,"QA_RULES_ACCESS_TOKEN":"mock-token-only"}
        def regression(data):
            self.assertNotIn("QA_RULES_ACCESS_TOKEN",os.environ)
            self.assertEqual(data,b"snapshot")
        with patch.dict(os.environ,env,clear=True),patch.object(w,"reader",return_value="reader") as reader,patch.object(w,"fetch_rules",return_value=b"snapshot") as fetch,patch.object(w,"regress",side_effect=regression),contextlib.redirect_stdout(io.StringIO()) as log:
            self.assertEqual(w.main(),0)
            reader.assert_called_once_with("mock-token-only")
            fetch.assert_called_once_with("reader")
            self.assertIn("MARCO03_PRIVATE_WIF_REGRESSION_OK",log.getvalue())
            self.assertNotIn("mock-token-only",log.getvalue())
    def test_changed_snapshot_fails_closed(self):
        with patch.object(w,"build") as build:
            with self.assertRaises(w.Stop):w.regress(b"different")
            build.assert_not_called()
    def test_read_error_does_not_regress(self):
        env={**EXPECTED,"GITHUB_SHA":"a"*40,"QA_RULES_ACCESS_TOKEN":"mock-token-only"}
        with patch.dict(os.environ,env,clear=True),patch.object(w,"reader",return_value="reader"),patch.object(w,"fetch_rules",side_effect=w.Stop("read_denied")),patch.object(w,"regress") as regress,contextlib.redirect_stdout(io.StringIO()):
            self.assertEqual(w.main(),2)
            regress.assert_not_called()
if __name__=="__main__":unittest.main()
