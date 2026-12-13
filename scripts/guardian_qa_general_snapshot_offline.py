#!/usr/bin/env python3
"""Optional operator-only offline replay of a private snapshot; no cloud calls."""
import argparse
import hashlib
import os
from pathlib import Path
from guardian_qa_general_remote_rules_ci import run_regression
from guardian_qa_general_disabled_identities import Stop
EXPECTED="74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568"
def main():
    p=argparse.ArgumentParser()
    p.add_argument("snapshot",type=Path)
    a=p.parse_args()
    if any(os.environ.get(k) for k in ("QA_RULES_ACCESS_TOKEN","GOOGLE_APPLICATION_CREDENTIALS","GUARDIAN_FIREBASE_SERVICE_ACCOUNT_JSON","FIREBASE_TOKEN","GOOGLE_OAUTH_ACCESS_TOKEN","FIRESTORE_EMULATOR_HOST","GUARDIAN_V2_ENABLED")):
        raise SystemExit("unexpected_credentials_or_flags")
    data=a.snapshot.read_bytes()
    if hashlib.sha256(data).hexdigest()!=EXPECTED:
        raise SystemExit("snapshot_hash_mismatch")
    try:
        run_regression(data)
    except Stop as e:
        raise SystemExit(str(e))
    print("OFFLINE_SNAPSHOT_REGRESSION_OK; NO_GO_DEPLOY")
if __name__=="__main__":main()
