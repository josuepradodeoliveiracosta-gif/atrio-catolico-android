#!/usr/bin/env python3
"""Compose QA Geral candidate and compare dedicated rules only, emulator."""
import argparse
import os
from pathlib import Path
from guardian_qa_compose_rules import compose
ROOT=Path(__file__).resolve().parents[1]
def main():
    ap=argparse.ArgumentParser()
    ap.add_argument("--legacy",type=Path,required=True)
    ap.add_argument("--out",type=Path,required=True)
    a=ap.parse_args()
    if a.out.exists() or a.out.resolve()==a.legacy.resolve():raise SystemExit("exclusive_output_required")
    boundary=(ROOT/"tests/security/guardian-qa-general-boundary.rules").read_text()
    result,n=compose(a.legacy.read_text(),boundary)
    with os.fdopen(os.open(a.out,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600),"w") as f:f.write(result)
    print("QA GENERAL LEGACY ALLOWS:",n)
    print("CANDIDATE_ONLY; NO_GO_DEPLOY")
if __name__=="__main__":main()
