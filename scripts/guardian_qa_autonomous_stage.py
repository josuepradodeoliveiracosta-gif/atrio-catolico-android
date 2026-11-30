#!/usr/bin/env python3
"""Stage an already reviewed private QA candidate; no release PATCH or login."""
import argparse
import json
import os
import stat
from pathlib import Path
from guardian_qa_general_disabled_identities import PROJECT,NUMBER,ROLES,MARK,AUTH,RULES,Stop,gcloud,verify_project,snapshot,lookup
from guardian_qa_general_stage import client,need,valid_ruleset,RELEASE,FS,FIXTURES
from guardian_qa_autonomous_private_preflight import BASE,ROOT,build,sha,private_write

CONFIRM="PREPARAR CANDIDATO QA AUTONOMO SEM PUBLICAR"
def load_private(path,limit):
    info=path.lstat()
    need(stat.S_ISREG(info.st_mode) and info.st_uid==os.getuid() and not (info.st_mode&0o077),"private_file_required")
    need(info.st_size<=limit,"private_file_size")
    return path.read_bytes()

def reviewed(root):
    need(not root.is_symlink() and root.is_dir() and root.stat().st_uid==os.getuid() and not (root.stat().st_mode&0o077),"private_directory_required")
    m=json.loads(load_private(root/"manifest.json",8192))
    need(set(m)=={"project","projectNumber","oldRuleset","baselineSha256","candidateSha256","published","emulatorApproved"},"manifest_fields")
    need(m["project"]==PROJECT and m["projectNumber"]==NUMBER and m["baselineSha256"]==BASE and m["published"] is False and m["emulatorApproved"] is True and valid_ruleset(m["oldRuleset"]),"manifest_gate")
    baseline=load_private(root/"baseline.rules",262144)
    stored=load_private(root/"candidate.rules",262144)
    built,count=build(baseline.decode("utf-8"),(ROOT/"tests/security/guardian-identity-shadow.rules").read_bytes())
    need(count==124 and built==stored and sha(stored)==m["candidateSha256"],"candidate_integrity")
    return m,stored

def disabled_fixture(u,uid,role):
    if not isinstance(u,dict):return False
    try:claims=json.loads(u.get("customAttributes","{}"))
    except (TypeError,ValueError):return False
    return (u.get("localId")==uid and u.get("disabled") is True and u.get("displayName")==MARK+role
        and claims=={"guardianQaRole":role} and isinstance(u.get("email"),str) and bool(u["email"])
        and not u.get("phoneNumber") and isinstance(u.get("providerUserInfo"),list)
        and [p.get("providerId") for p in u["providerUserInfo"]]==["password"])

def stage(root,call,apply,verify=verify_project,review=reviewed):
    m,data=review(root)
    receipt=root/"stage-receipt.json"
    pending=root/"stage-attempt.json"
    verify()
    old,source=snapshot(call)
    need(old==m["oldRuleset"] and sha(source.encode("utf-8"))==BASE,"release_changed")
    for uid,role in ROLES.items():
        need(disabled_fixture(lookup(call,uid),uid,role),"fixture_conflict_"+role)
    for i,path in enumerate(FIXTURES):
        need(call("GET",FS+path,missing=True) is None,"fixture_path_occupied_"+str(i+1))
    cfg=call("GET",FS+"app_config/community_feed").get("fields",{})
    need(cfg.get("forumRetired",{}).get("booleanValue") is True,"forum_not_retired")
    print("BASELINE, MANIFESTO E CANDIDATO CONFERIDOS")
    print("DUAS FIXTURES DESATIVADAS; OITO CAMINHOS LIVRES")
    def verify_stage(name):
        need(valid_ruleset(name) and name!=old,"staged_name")
        saved=call("GET",RULES+"rulesets/"+name.rsplit("/",1)[-1])
        files=saved.get("source",{}).get("files",[])
        need(saved.get("name")==name and len(files)==1 and files[0].get("content")==data.decode("utf-8"),"staged_integrity")
        need(call("GET",RELEASE).get("rulesetName")==old,"release_changed_after_stage")
        verify()
    if receipt.exists():
        saved=json.loads(load_private(receipt,8192))
        need(saved.get("project")==PROJECT and saved.get("oldRuleset")==old and saved.get("candidateSha256")==m["candidateSha256"] and saved.get("published") is False,"receipt_conflict")
        verify_stage(saved.get("candidateRuleset"))
        print("RULESET EXISTENTE CONFERIDO:",saved["candidateRuleset"])
        print("MARCO03_STAGE_AUTONOMO_OK")
        return
    need(not pending.exists(),"prior_attempt_requires_review")
    if not apply:
        print("MARCO03_STAGE_PREFLIGHT_OK; NENHUMA CRIACAO")
        return
    verify()
    need(call("GET",RELEASE).get("rulesetName")==old,"release_changed_before_stage")
    # Durable intent before POST. An ambiguous error must not trigger a duplicate.
    private_write(pending,json.dumps({"project":PROJECT,"oldRuleset":old,"candidateSha256":m["candidateSha256"]}).encode())
    result=call("POST",RULES+"rulesets",{"source":{"files":[{"name":"firestore.rules","content":data.decode("utf-8")}]}})
    name=result.get("name")
    need(valid_ruleset(name) and name!=old,"staged_name")
    print("RULESET CRIADO INATIVO:",name)
    verify_stage(name)
    private_write(receipt,json.dumps({**m,"candidateRuleset":name},indent=2).encode())
    print("MARCO03_STAGE_AUTONOMO_OK")
    print("RELEASE ORIGINAL PRESERVADO; NENHUMA CONTA HABILITADA")

def main():
    p=argparse.ArgumentParser()
    p.add_argument("directory",type=Path)
    p.add_argument("--stage",choices=[CONFIRM])
    a=p.parse_args()
    os.umask(0o077)
    try:
        verify_project()
        call=client(gcloud("auth","print-access-token",json_output=False))
        stage(a.directory,call,bool(a.stage))
        print("NO_GO_DEPLOY_PRODUCAO")
        return 0
    except Stop as e:print("INTERROMPIDO:",str(e))
    except Exception:print("INTERROMPIDO: resultado inconclusivo")
    print("NAO REPETIR POST SE HOUVER TENTATIVA PENDENTE")
    print("NO_GO_DEPLOY_PRODUCAO")
    return 2
if __name__=="__main__":raise SystemExit(main())
