#!/usr/bin/env python3
"""Stage only the privately reviewed QA General candidate. Never PATCH a release.
No document writes, account activation, IAM changes or permanent keys.
"""
import argparse
import base64
import hashlib
import json
import os
import re
import subprocess
import time
import urllib.request
import urllib.error
from pathlib import Path
from guardian_qa_general_disabled_identities import (
    PROJECT,NUMBER,RULES,AUTH,ROLES,Stop,NoRedirect,gcloud,verify_project,
    snapshot,lookup,verified,
)
from guardian_qa_compose_rules import compose

ROOT=Path(__file__).resolve().parents[1]
BASE="74fbdc3589df5d028673ad7e263aa3ee94d5053a9349766b90cdbb66b5ed4568"
CANDIDATE="e7ebcb51623c4f228c7ea103a3dd53134aff8b94741207e4e9ece4657dbedc1f"
SA="guardian-general-rules-ci@"+PROJECT+".iam.gserviceaccount.com"
RELEASE=RULES+"releases/cloud.firestore"
PREFIX=f"projects/{PROJECT}/rulesets/"
FS=f"https://firestore.googleapis.com/v1/projects/{PROJECT}/databases/(default)/documents/"
IAM=f"https://iam.googleapis.com/v1/projects/{PROJECT}/serviceAccounts/{SA}:testIamPermissions"
APPS=f"https://firebase.googleapis.com/v1beta1/projects/{PROJECT}/androidApps"
SIGN=f"https://iamcredentials.googleapis.com/v1/projects/-/serviceAccounts/{SA}:signJwt"
FIXTURES=(
    "qa_guardian_control/policy","qa_guardian_control/budget",
    "qa_guardian_principals/fixture_triage","qa_guardian_principals/fixture_activation",
    "qa_guardian_sources/feed_shadow_a","qa_guardian_sources/feed_shadow_comment_b",
    "feed_posts/qa-guardian-feed-a",
    "feed_posts/qa-guardian-feed-a/comments/qa-guardian-feed-comment-b",
)
CONFIRM="PREPARAR RULESET QA GERAL SEM PUBLICAR"

def digest(s):return hashlib.sha256(s.encode("utf-8")).hexdigest()
def need(ok,reason):
    if not ok:raise Stop(reason)

def valid_ruleset(name):
    return isinstance(name,str) and re.fullmatch(re.escape(PREFIX)+r"[A-Za-z0-9_-]{1,160}",name) is not None

def client(token):
    need(isinstance(token,str) and len(token)>20 and not any(c.isspace() for c in token),"oauth_missing")
    opener=urllib.request.build_opener(NoRedirect())
    def call(method,url,body=None,missing=False):
        allowed=(method=="GET" and (url==RELEASE or
            re.fullmatch(re.escape(RULES)+r"rulesets/[A-Za-z0-9_-]{1,160}",url) or
            url==FS+"app_config/community_feed" or url in {FS+p for p in FIXTURES} or
            url==APPS or re.fullmatch(re.escape(APPS)+r"/1:[0-9]+:android:[a-fA-F0-9]+/config",url))) or (
            method=="POST" and url in {AUTH+":lookup",IAM,SIGN,RULES+"rulesets"})
        need(allowed,"endpoint_denied")
        need((method=="GET")== (body is None),"method_body_mismatch")
        # The only permitted optional 404s are exact synthetic document paths.
        need(not missing or (method=="GET" and url in {FS+p for p in FIXTURES}),"missing_flag_denied")
        req=urllib.request.Request(url,data=None if body is None else json.dumps(body).encode(),
            headers={"Authorization":"Bearer "+token,"X-Goog-User-Project":PROJECT,"Content-Type":"application/json"},method=method)
        try:
            with opener.open(req,timeout=30) as res:raw=res.read(1000001)
            need(len(raw)<=1000000,"response_limit")
            data=json.loads(raw);need(isinstance(data,dict),"invalid_response")
            return data
        except urllib.error.HTTPError as e:
            if missing and e.code==404:return None
            # No server body or URL in logs; might contain keys or private source.
            raise Stop("google_http_"+str(e.code)) from None
        except (OSError,ValueError):raise Stop("google_request_failed") from None
    return call

def build_candidate(source,boundary):
    need(digest(source)==BASE,"published_snapshot_changed")
    # Match Path.read_text newline normalization used by approved composer.
    normalized=source.replace("\r\n","\n").replace("\r","\n")
    candidate,n=compose(normalized,boundary)
    need(digest(candidate)==CANDIDATE,"candidate_not_approved")
    return candidate,n

def preflight(call,boundary,verify=verify_project):
    verify()
    old,source=snapshot(call)
    need(valid_ruleset(old),"release_unexpected")
    candidate,n=build_candidate(source,boundary)
    print("BASELINE E CANDIDATO CONFERIDOS; ALLOWS:",n)
    for uid,role in ROLES.items():
        need(verified(lookup(call,uid),uid,role),"auth_conflict_"+role)
    print("DUAS IDENTIDADES AUTH DESATIVADAS")
    for i,path in enumerate(FIXTURES):
        need(call("GET",FS+path,missing=True) is None,"fixture_conflict_"+str(i+1))
    print("OITO CAMINHOS SINTETICOS LIVRES")
    cfg=call("GET",FS+"app_config/community_feed").get("fields",{})
    enabled=cfg.get("enabled",{}).get("booleanValue") is True
    retired=cfg.get("forumRetired",{}).get("booleanValue") is True
    need(enabled or retired,"feed_closed")
    print("FEED ABERTO; FORUM APOSENTADO:",retired)
    return old,candidate

def check_signing(call):
    # Separate optional diagnostic. Not needed to create an inactive Ruleset.
    # No grant: operator must already be able to sign a short-lived custom token.
    perms=call("POST",IAM,{"permissions":["iam.serviceAccounts.signJwt"]})
    need("iam.serviceAccounts.signJwt" in perms.get("permissions",[]),"signJwt_not_authorized")
    print("PERMISSAO EXISTENTE DE ASSINATURA CONFIRMADA")
    # Discover SDK configuration, but never print or persist the key.
    apps=call("GET",APPS)
    need(not apps.get("nextPageToken"),"app_list_requires_review")
    ids=[a.get("appId","") for a in apps.get("apps",[]) if a.get("state","ACTIVE")=="ACTIVE"]
    ids=[x for x in ids if re.fullmatch("1:"+NUMBER+r":android:[a-fA-F0-9]+",x)]
    need(len(ids)==1,"android_app_selection_requires_review")
    raw=call("GET",APPS+"/"+ids[0]+"/config")
    try:cfg=json.loads(base64.b64decode(raw["configFileContents"],validate=True))
    except (KeyError,ValueError,TypeError):raise Stop("sdk_config_invalid") from None
    info=cfg.get("project_info",{})
    need(info.get("project_id")==PROJECT and str(info.get("project_number"))==NUMBER,"sdk_project_mismatch")
    keys={k.get("current_key") for c in cfg.get("client",[]) if c.get("client_info",{}).get("mobilesdk_app_id")==ids[0] for k in c.get("api_key",[]) if isinstance(k.get("current_key"),str)}
    need(len(keys)==1 and len(next(iter(keys)))>20,"sdk_key_missing_or_ambiguous")
    print("CONFIGURACAO FIREBASE QA CONFIRMADA (CHAVE NAO EXIBIDA)")
    # Signing a JWT alone does not log in or enable either account.
    now=int(time.time())
    payload={"iss":SA,"sub":SA,"aud":"https://identitytoolkit.googleapis.com/google.identity.identitytoolkit.v1.IdentityToolkit",
             "iat":now,"exp":now+120,"uid":"fixture_triage"}
    jwt=call("POST",SIGN,{"payload":json.dumps(payload,separators=(",",":"))}).get("signedJwt","")
    need(isinstance(jwt,str) and jwt.count(".")==2,"signing_unconfirmed")
    del jwt
    print("ASSINATURA TEMPORARIA SEM LOGIN CONFIRMADA")

def stage(call,boundary,apply,verify=verify_project,home=None):
    old,candidate=preflight(call,boundary,verify)
    if not apply:
        print("PREFLIGHT_OK; NO_GO_DEPLOY");return
    verify()
    need(call("GET",RELEASE).get("rulesetName")==old,"release_changed_before_stage")
    # Creates an immutable Ruleset only. It is not made effective until a
    # separate Release PATCH. No PATCH operation is present in this program.
    result=call("POST",RULES+"rulesets",{"source":{"files":[{"name":"firestore.rules","content":candidate}]}})
    name=result.get("name","")
    need(valid_ruleset(name) and name!=old,"staged_ruleset_unconfirmed")
    print("RULESET_CRIADO_NAO_PUBLICADO:",name)
    saved=call("GET",RULES+"rulesets/"+name[len(PREFIX):])
    files=saved.get("source",{}).get("files",[])
    need(saved.get("name")==name and len(files)==1 and isinstance(files[0].get("content"),str) and digest(files[0]["content"])==CANDIDATE,"staged_hash_mismatch")
    need(call("GET",RELEASE).get("rulesetName")==old,"release_changed_after_stage")
    verify()
    record={"project":PROJECT,"projectNumber":NUMBER,"oldRuleset":old,"candidateRuleset":name,"baselineSha256":BASE,"candidateSha256":CANDIDATE,"published":False}
    out=(home or Path.home())/("guardian-general-stage-"+name.split("/")[-1]+".json")
    with os.fdopen(os.open(out,os.O_WRONLY|os.O_CREAT|os.O_EXCL,0o600),"w") as f:json.dump(record,f,indent=2)
    print("MANIFESTO PRIVADO:",out)
    print("STAGE_OK; RELEASE ORIGINAL PRESERVADO; NO_GO_DEPLOY")
    print("AUTENTICACAO DE TRIAGEM AINDA PENDENTE; NAO ATIVAR")

def main():
    p=argparse.ArgumentParser()
    modes=p.add_mutually_exclusive_group()
    modes.add_argument("--stage",choices=[CONFIRM])
    modes.add_argument("--check-signing",action="store_true")
    args=p.parse_args()
    try:
        verify_project()
        boundary=(ROOT/"tests/security/guardian-qa-general-boundary.rules").read_text()
        call=client(gcloud("auth","print-access-token",json_output=False))
        if args.check_signing:
            preflight(call,boundary)
            check_signing(call)
        else:
            stage(call,boundary,bool(args.stage))
        return 0
    except Stop as e:print("INTERROMPIDO:",str(e))
    except Exception:print("INTERROMPIDO: unexpected_failure")
    print("Nenhuma publicacao ou ativacao solicitada; nao repetir criacao sem conferir o estado.")
    return 2
if __name__=="__main__":raise SystemExit(main())
