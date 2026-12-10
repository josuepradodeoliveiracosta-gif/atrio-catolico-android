import unittest

from scripts.qa_presign_guard import Deny, REPO
from scripts.qa_rules_snapshot import OWNER_ID
from scripts.qa_v2_artifact_origin import PRODUCER_PATH, PRODUCER_QA64_PATH, PRODUCER_QA65_PATH, PRODUCER_QA66_PATH, PRODUCER_QA67_PATH, PRODUCER_QA68_PATH, PRODUCER_QA69_PATH, PRODUCER_QA70_PATH, PRODUCER_QA71_PATH, PRODUCER_QA72_PATH, PRODUCER_QA73_PATH, PRODUCER_QA74_PATH, PRODUCER_QA75_PATH, PRODUCER_QA76_PATH, PRODUCER_QA77_PATH, verify_origin


class OriginTest(unittest.TestCase):
    def test_foreign_source_expired_artifact_and_changed_run_are_denied(self):
        sha = "b"*40
        env = dict(QA_BUILD_RUN_ID="3", QA_BUILD_ARTIFACT_ID="6", QA_ROUND="63",
                   GITHUB_RUN_ID="4", SOURCE_SHA=sha, GH_TOKEN="fixture-only")
        run = dict(id=3, head_repository={"full_name":REPO}, head_sha=sha, run_attempt=1,
                   status="completed", conclusion="success", path=PRODUCER_PATH,
                   event="workflow_dispatch", head_branch="main", actor={"id":OWNER_ID})
        meta = dict(id=6, expired=False, name="qa-v2-unsigned-63-encrypted",size_in_bytes=200,
                    workflow_run=dict(id=3, head_sha=sha, head_repository_id=1432799501))
        def get(path, token):
            self.assertEqual(token,"fixture-only")
            return {"/actions/runs/3":run,"/actions/artifacts/6":meta}[path]
        self.assertEqual(verify_origin(env,get),(3,6))
        for record,key,value,message in ((run,"head_sha","c"*40,"ARTIFACT_RUN_MISMATCH"),
                                          (run,"run_attempt",2,"ARTIFACT_RUN_MISMATCH"),
                                          (run,"path",".github/workflows/build-apk.yml","ARTIFACT_RUN_MISMATCH"),
                                          (run,"event","pull_request","ARTIFACT_RUN_MISMATCH"),
                                          (run,"head_branch","other","ARTIFACT_RUN_MISMATCH"),
                                          (run,"actor",{"id":7},"ARTIFACT_RUN_MISMATCH"),
                                          (meta,"name","qa-v2-unsigned-62-encrypted","ARTIFACT_PROVENANCE"),
                                          (meta,"expired",True,"ARTIFACT_PROVENANCE"),
                                          (meta,"workflow_run",{"id":4},"ARTIFACT_PROVENANCE")):
            saved=record[key]
            record[key]=value
            with self.subTest(key=key), self.assertRaisesRegex(Deny,message):
                verify_origin(env,get)
            record[key]=saved

    def test_origin_is_pinned_to_the_exact_producer_of_each_round(self):
        source = "b" * 40
        env = dict(QA_BUILD_RUN_ID="3", QA_BUILD_ARTIFACT_ID="6", QA_ROUND="65",
                   GITHUB_RUN_ID="4", SOURCE_SHA=source, GH_TOKEN="fixture-only")
        run = dict(id=3, head_repository={"full_name": REPO}, head_sha=source, run_attempt=1,
                   status="completed", conclusion="success", path=PRODUCER_QA65_PATH,
                   event="workflow_dispatch", head_branch="main", actor={"id": OWNER_ID})
        meta = dict(id=6, expired=False, name="qa-v2-unsigned-65-encrypted", size_in_bytes=200,
                    workflow_run=dict(id=3, head_sha=source, head_repository_id=1432799501))

        def get(path, token):
            self.assertEqual(token, "fixture-only")
            return {"/actions/runs/3": run, "/actions/artifacts/6": meta}[path]

        self.assertEqual(verify_origin(env, get), (3, 6))
        for round_number, wrong_path in ((63, PRODUCER_QA65_PATH), (64, PRODUCER_QA65_PATH), (65, PRODUCER_QA64_PATH)):
            env["QA_ROUND"] = str(round_number)
            meta["name"] = f"qa-v2-unsigned-{round_number}-encrypted"
            run["path"] = wrong_path
            with self.subTest(round_number=round_number), self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
                verify_origin(env, get)
        env["QA_ROUND"] = "66"
        meta["name"] = "qa-v2-unsigned-66-encrypted"
        run["path"] = PRODUCER_QA65_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA66_PATH
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "67"
        meta["name"] = "qa-v2-unsigned-67-encrypted"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA67_PATH
        self.assertEqual(verify_origin(env, get), (3, 6))
        meta["name"] = "qa-v2-unsigned-66-encrypted"
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        env["QA_ROUND"] = "68"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA68_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-68-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "69"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA69_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-69-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "70"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA70_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-70-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "71"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA71_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-71-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "72"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA72_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-72-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "73"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA73_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-73-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "74"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA74_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-74-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "75"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA75_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-75-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "76"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA76_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-76-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_ROUND"] = "77"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_MISMATCH"):
            verify_origin(env, get)
        run["path"] = PRODUCER_QA77_PATH
        with self.assertRaisesRegex(Deny, "ARTIFACT_PROVENANCE"):
            verify_origin(env, get)
        meta["name"] = "qa-v2-unsigned-77-encrypted"
        self.assertEqual(verify_origin(env, get), (3, 6))
        env["QA_BUILD_RUN_ID"] = "4"
        with self.assertRaisesRegex(Deny, "ARTIFACT_RUN_COLLISION"):
            verify_origin(env, get)
        env["QA_BUILD_RUN_ID"] = "3"
        env["QA_ROUND"] = "78"
        with self.assertRaisesRegex(Deny, "ARTIFACT_ROUND_UNSUPPORTED"):
            verify_origin(env, get)
