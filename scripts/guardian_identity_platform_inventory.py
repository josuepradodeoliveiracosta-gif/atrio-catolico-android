#!/usr/bin/env python3
"""Metadata-only inventory. No user data, token exchange or cloud configuration changes."""
import json
import subprocess
import urllib.request
import urllib.error
import urllib.parse

PROJECTS = {"atrio-catolico-qa-general": "835727158563",
            "atrio-catolico": "256733686427"}
BASE = "https://identitytoolkit.googleapis.com/admin/v2/projects/"

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def gcloud(project, *args, raw=False):
    r = subprocess.run(["gcloud", *args, "--project="+project, "--quiet",
                        *([] if raw else ["--format=json"])],
                       capture_output=True, text=True, timeout=60, check=True)
    return r.stdout.strip() if raw else json.loads(r.stdout)

def get(project, token, suffix, params):
    request = urllib.request.Request(
        BASE+project+suffix+"?"+urllib.parse.urlencode(params),
        headers={"Authorization":"Bearer "+token,"X-Goog-User-Project":project,
                 "Accept":"application/json"}, method="GET")
    with urllib.request.build_opener(NoRedirect()).open(request, timeout=30) as r:
        data = r.read(262145)
    if len(data)>262144:
        raise ValueError("response_size")
    obj=json.loads(data)
    if not isinstance(obj,dict):
        raise ValueError("response_type")
    return obj

def inspect(project, number):
    p=gcloud(project,"projects","describe",project)
    if p.get("projectId")!=project or str(p.get("projectNumber"))!=number:
        raise ValueError("project_mismatch")
    billing=gcloud(project,"billing","projects","describe",project).get("billingEnabled")
    if type(billing) is not bool:
        raise ValueError("billing_unknown")
    print("FATURAMENTO:", "ATIVO" if billing else "DESATIVADO")
    # Existing operator authentication only. Never print or persist its token.
    token=gcloud(project,"auth","print-access-token",raw=True)
    config=get(project,token,"/config",{"fields":"name,subtype"})
    subtype=config.get("subtype")
    if subtype not in ("FIREBASE_AUTH","IDENTITY_PLATFORM"):
        print("MODALIDADE: INCONCLUSIVA")
        raise ValueError("subtype_unknown")
    print("MODALIDADE:",subtype)
    if subtype=="FIREBASE_AUTH":
        print("OIDC PERSONALIZADO: NAO DISPONIVEL NESTA MODALIDADE")
        return
    total=enabled=github=0
    page=None
    seen=set()
    for _ in range(100):
        params={"pageSize":100,"fields":"oauthIdpConfigs(name,enabled,issuer),nextPageToken"}
        if page: params["pageToken"]=page
        obj=get(project,token,"/oauthIdpConfigs",params)
        providers=obj.get("oauthIdpConfigs",[])
        if not isinstance(providers,list):
            raise ValueError("provider_list")
        for item in providers:
            if not isinstance(item,dict):
                raise ValueError("provider_type")
            total+=1
            if item.get("enabled") is True:
                enabled+=1
                if item.get("issuer") in ("https://token.actions.githubusercontent.com",
                                          "https://token.actions.githubusercontent.com/"):
                    github+=1
        page=obj.get("nextPageToken")
        if not page: break
        if not isinstance(page,str) or page in seen:
            raise ValueError("pagination")
        seen.add(page)
    else:
        raise ValueError("pagination_limit")
    print("PROVEDORES OIDC:",total)
    print("PROVEDORES OIDC ATIVOS:",enabled)
    print("PROVEDORES ATIVOS COM EMISSOR GITHUB:",github)
    print("NOTA: emissor nao comprova confianca nem troca de token")

def main():
    failures=0
    for project, number in PROJECTS.items():
        print("\n==",project,"==")
        try:
            inspect(project,number)
        except urllib.error.HTTPError as e:
            failures+=1
            print("CONSULTA INCONCLUSIVA: HTTP",e.code)
        except Exception:
            failures+=1
            print("CONSULTA INCONCLUSIVA: metadados indisponiveis")
    print("\nCONSULTAS INCONCLUSIVAS:",failures)
    print("MARCO03_AUTH_MODALIDADE_"+("PARCIAL" if failures else "OK"))
    print("NENHUM LOGIN DE FIXTURE OU TOKEN DE WORKLOAD EMITIDO")
    print("NENHUM DOCUMENTO OU USUARIO CONSULTADO")
    print("NENHUMA CONFIGURACAO ALTERADA")
    print("NO_GO_ESCRITA_REAL")
    print("NO_GO_DEPLOY_PRODUCAO")
    return 2 if failures else 0

if __name__=="__main__":
    raise SystemExit(main())
