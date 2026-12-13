#!/usr/bin/env python3
"""Rotate only the SHA in the existing QA rules-reader WIF trust. No new grants or billing."""
import argparse
import json
import re
import subprocess
import urllib.request

PROJECT="atrio-catolico-qa-general"
NUMBER="835727158563"
POOL="guardian-general-rules-ci"
PROVIDER="github-rules-ci"
REPO="josuepradodeoliveiracosta-gif/atrio-catolico-android"
BRANCH="guardian-general-validation-no-apk"
OLD="6260e52235c529768222bd8237fd13a437b509d3"
NEW="9d48cb5604c4392e08da9ff28a8941118306a5d1"
REF="refs/heads/"+BRANCH
WORKFLOW=REPO+"/.github/workflows/guardiao-v2-qa-wif-manual.yml@"+REF
REQUIRED={"repository_id":"1432799501","repository_owner_id":"347622360","ref":REF,"workflow_ref":WORKFLOW,"event_name":"workflow_dispatch"}
FLAGS=["--project="+PROJECT,"--location=global","--workload-identity-pool="+POOL,"--quiet"]

class Stop(Exception):pass
def need(ok,label):
    if not ok:raise Stop(label)
def gc(*args,flags=None):
    r=subprocess.run(["gcloud",*args,*(flags or ["--project="+PROJECT,"--quiet"]),"--format=json"],capture_output=True,text=True,timeout=90,check=True)
    return json.loads(r.stdout)
def describe():
    return gc("iam","workload-identity-pools","providers","describe",PROVIDER,flags=FLAGS)
def validate(p):
    need(p.get("name")=="projects/"+NUMBER+"/locations/global/workloadIdentityPools/"+POOL+"/providers/"+PROVIDER,"provider_identity")
    need(p.get("disabled",False) is False and p.get("state")=="ACTIVE","provider_inactive")
    need(p.get("oidc",{}).get("issuerUri") in ("https://token.actions.githubusercontent.com","https://token.actions.githubusercontent.com/"),"issuer")
    condition=p.get("attributeCondition","")
    need(isinstance(condition,str) and len(condition)<4096,"condition_type")
    # Recognize only a conjunction of exact claim equalities. Never rewrite arbitrary CEL.
    stripped=condition.strip()
    if stripped.startswith("(") and stripped.endswith(")"):
        stripped=stripped[1:-1].strip()
    values={}
    for clause in stripped.split("&&"):
        m=re.fullmatch(r"\s*assertion\.([a-z_]+)\s*==\s*(['\"])([^'\"]+)\2\s*",clause)
        need(m is not None,"condition_requires_review")
        k,v=m.group(1),m.group(3)
        need(k not in values,"duplicate_condition")
        values[k]=v
    need(all(values.get(k)==v for k,v in REQUIRED.items()),"required_restrictions_missing")
    need(values.get("sha") in (OLD,NEW),"unexpected_sha")
    need(condition.count(values["sha"])==1,"ambiguous_sha")
    return condition,values["sha"]
def github_head():
    with urllib.request.urlopen("https://api.github.com/repos/"+REPO+"/branches/"+BRANCH,timeout=20) as r:
        data=r.read(100001)
    need(len(data)<=100000,"github_response")
    return json.loads(data)["commit"]["sha"]
def main():
    p=argparse.ArgumentParser()
    p.add_argument("--rotate",action="store_true")
    a=p.parse_args()
    try:
        project=gc("projects","describe",PROJECT)
        need(project.get("projectId")==PROJECT and str(project.get("projectNumber"))==NUMBER,"project_mismatch")
        need(gc("billing","projects","describe",PROJECT).get("billingEnabled") is False,"billing_not_disabled")
        before=describe();condition,current=validate(before)
        print("PROVEDOR WIF QA E RESTRICOES CONFERIDOS")
        head=github_head()
        print("SHA AUTORIZADO:",current)
        print("SHA BRANCH:",head)
        if not a.rotate:
            print("MARCO03_WIF_ROTATION_PREFLIGHT_OK")
            return 0
        need(head==NEW,"github_branch_not_promoted")
        if current==NEW:
            print("MARCO03_WIF_ROTATION_OK; JA ATUALIZADO")
            return 0
        new=condition.replace(OLD,NEW)
        need(validate(describe())==(condition,OLD),"provider_changed")
        gc("iam","workload-identity-pools","providers","update-oidc",PROVIDER,"--attribute-condition="+new,flags=FLAGS)
        after=describe();verified,sha=validate(after)
        need(verified==new and sha==NEW,"rotation_unconfirmed")
        for key in ("name","oidc","attributeMapping","disabled"):
            need(after.get(key)==before.get(key),"provider_metadata_changed")
        need(gc("billing","projects","describe",PROJECT).get("billingEnabled") is False,"billing_changed")
        print("MARCO03_WIF_ROTATION_OK")
        print("NENHUM NOVO VINCULO IAM; SOMENTE SHA SUBSTITUIDO")
        return 0
    except Stop as e:print("INTERROMPIDO:",str(e))
    except Exception:print("INTERROMPIDO: consulta ou atualizacao inconclusiva; conferir antes de repetir")
    return 2
if __name__=="__main__":raise SystemExit(main())
