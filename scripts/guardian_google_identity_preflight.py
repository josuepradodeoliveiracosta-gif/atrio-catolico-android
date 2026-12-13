#!/usr/bin/env python3
"""Metadata-only preflight for a possible native Google sign-in route.
Never generates a service-account ID token, signs in, or alters Firebase/IAM.
"""
import json
import re
import subprocess
import urllib.error
import urllib.request
import urllib.parse

QA = "atrio-catolico-qa-general"
PROJECTS = {QA:"835727158563", "atrio-catolico":"256733686427"}
SA = "guardian-general-rules-ci@" + QA + ".iam.gserviceaccount.com"
BASE = "https://identitytoolkit.googleapis.com/admin/v2/projects/"
CLIENT = re.compile(r"[A-Za-z0-9-]+\.apps\.googleusercontent\.com")

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def gc(project, *args, raw=False):
    r = subprocess.run(["gcloud", *args, "--project="+project, "--quiet",
                        *([] if raw else ["--format=json"])],
                       capture_output=True, text=True, timeout=60, check=True)
    return r.stdout.strip() if raw else json.loads(r.stdout)

def provider(project, token):
    fields=urllib.parse.urlencode({"fields":"name,enabled,clientId"})
    req=urllib.request.Request(BASE+project+"/defaultSupportedIdpConfigs/google.com?"+fields,
        headers={"Authorization":"Bearer "+token,"X-Goog-User-Project":project,
                 "Accept":"application/json"},method="GET")
    try:
        with urllib.request.build_opener(NoRedirect()).open(req,timeout=30) as res:
            data=res.read(65537)
    except urllib.error.HTTPError as e:
        if e.code==404:
            return "NAO_ENCONTRADO"
        raise
    if len(data)>65536:
        raise ValueError("response_size")
    obj=json.loads(data)
    if not isinstance(obj,dict) or type(obj.get("enabled")) is not bool:
        raise ValueError("provider_unknown")
    if not obj["enabled"]:
        return "DESATIVADO"
    client=obj.get("clientId")
    if not isinstance(client,str) or not CLIENT.fullmatch(client):
        return "ATIVO_CLIENTE_NAO_CONFIRMADO"
    return "ATIVO_CLIENTE_CONFIGURADO"

def main():
    failures=0
    states={}
    for project,number in PROJECTS.items():
        print("\n==",project,"==")
        try:
            p=gc(project,"projects","describe",project)
            if p.get("projectId")!=project or str(p.get("projectNumber"))!=number:
                raise ValueError("project_mismatch")
            if gc(project,"billing","projects","describe",project).get("billingEnabled") is not False:
                raise ValueError("billing_not_disabled")
            print("PROJETO CONFIRMADO; FATURAMENTO DESATIVADO")
            token=gc(project,"auth","print-access-token",raw=True)
            states[project]=provider(project,token)
            del token
            print("GOOGLE NATIVO:",states[project])
        except urllib.error.HTTPError as e:
            failures+=1
            print("CONSULTA INCONCLUSIVA: HTTP",e.code)
        except Exception:
            failures+=1
            print("CONSULTA INCONCLUSIVA")
    # Existing QA rules-reader only: inspect, do not mint a token or change its permissions.
    if states.get(QA)=="ATIVO_CLIENTE_CONFIGURADO":
        try:
            print("\n== IDENTIDADE QA EXISTENTE (METADADOS) ==")
            sa=gc(QA,"iam","service-accounts","describe",SA)
            if sa.get("email")!=SA:
                raise ValueError("account_mismatch")
            print("CONTA ATIVA:", "SIM" if sa.get("disabled",False) is False else "NAO")
            keys=gc(QA,"iam","service-accounts","keys","list","--iam-account="+SA,"--managed-by=user")
            if not isinstance(keys,list):
                raise ValueError("keys_type")
            print("CHAVES DE USUARIO:",len(keys))
            p=gc(QA,"projects","get-iam-policy",QA)
            sp=gc(QA,"iam","service-accounts","get-iam-policy",SA)
            direct=[b for b in p.get("bindings",[]) if "serviceAccount:"+SA in b.get("members",[])]
            print("PAPEIS DIRETOS NO PROJETO:",len(direct))
            for b in direct:
                role=b.get("role","")
                if role.startswith("projects/"+QA+"/roles/") or role.startswith("roles/"):
                    print("PAPEL:",role,"CONDICIONAL:",bool(b.get("condition")))
                else:
                    print("PAPEL: REVISAR")
            wif=[b for b in sp.get("bindings",[]) if b.get("role")=="roles/iam.workloadIdentityUser"]
            print("VINCULOS WIF NA CONTA:",len(wif))
            print("OUTROS VINCULOS NA CONTA:",len(sp.get("bindings",[]))-len(wif))
            role=gc(QA,"iam","roles","describe","roles/iam.workloadIdentityUser")
            perms=set(role.get("includedPermissions",[]))
            print("ROLE WIF INCLUI GET_OPEN_ID_TOKEN:", "SIM" if "iam.serviceAccounts.getOpenIdToken" in perms else "NAO")
            print("ROLE WIF INCLUI GET_ACCESS_TOKEN:", "SIM" if "iam.serviceAccounts.getAccessToken" in perms else "NAO")
            print("NOTA: metadados diretos nao provam autorizacao efetiva.")
        except Exception:
            failures+=1
            print("IDENTIDADE QA: CONSULTA INCONCLUSIVA")
    else:
        print("IDENTIDADE QA: SEM CONSULTA ADICIONAL; PRECONDICAO GOOGLE NAO CONFIRMADA")
    print("\nCONSULTAS INCONCLUSIVAS:",failures)
    print("MARCO03_GOOGLE_PREFLIGHT_"+("PARCIAL" if failures else "OK"))
    print("COMPATIBILIDADE DE TROCA DE TOKEN: NAO TESTADA")
    print("NENHUM LOGIN OU TOKEN DE CONTA DE SERVICO EMITIDO")
    print("NENHUM DOCUMENTO OU USUARIO CONSULTADO")
    print("NENHUMA CONFIGURACAO ALTERADA")
    print("NO_GO_ESCRITA_REAL")
    print("NO_GO_DEPLOY_PRODUCAO")
    return 2 if failures else 0

if __name__=="__main__":
    raise SystemExit(main())
