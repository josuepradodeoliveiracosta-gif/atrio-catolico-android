#!/usr/bin/env python3
"""Inspect only explicitly reserved UID candidates; no mutation, login or user enumeration."""
import json
import subprocess
import urllib.request
import urllib.parse
import urllib.error

PROJECTS = {
    "atrio-catolico-qa-general": ("835727158563", ("fixture_triage", "fixture_activation")),
    "atrio-catolico": ("256733686427", ("guardian-v2-runner", "guardian-v2-writer", "guardian-v2-moderator", "guardian_triage", "guardian_activation")),
}
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def gc(project, *args, raw=False):
    result = subprocess.run(["gcloud", *args, "--project="+project, "--quiet",
                             *([] if raw else ["--format=json"])],
                            capture_output=True, text=True, timeout=60, check=True)
    return result.stdout.strip() if raw else json.loads(result.stdout)

def inspect(project, number, uids):
    p = gc(project, "projects", "describe", project)
    if p.get("projectId") != project or str(p.get("projectNumber")) != number:
        raise ValueError("project")
    if gc(project, "billing", "projects", "describe", project).get("billingEnabled") is not False:
        raise ValueError("billing")
    print("PROJETO CONFIRMADO; FATURAMENTO DESATIVADO")
    token = gc(project, "auth", "print-access-token", raw=True)
    query = urllib.parse.urlencode({"fields": "users(localId,disabled,customAttributes,providerUserInfo(providerId),email,displayName)"})
    req = urllib.request.Request(
        "https://identitytoolkit.googleapis.com/v1/projects/"+project+"/accounts:lookup?"+query,
        data=json.dumps({"localId":list(uids)}).encode(),
        headers={"Authorization":"Bearer "+token,"X-Goog-User-Project":project,"Content-Type":"application/json"},
        method="POST")
    with urllib.request.build_opener(NoRedirect()).open(req,timeout=30) as response:
        raw = response.read(65537)
    if len(raw)>65536:
        raise ValueError("size")
    obj = json.loads(raw)
    users = obj.get("users",[])
    if not isinstance(users,list):
        raise ValueError("users")
    found = {}
    for user in users:
        uid = user.get("localId")
        if uid not in uids or uid in found:
            raise ValueError("unexpected_uid")
        found[uid] = user
    for uid in uids:
        user = found.get(uid)
        if user is None:
            print(uid+": NAO_ENCONTRADO")
            continue
        print(uid+": ENCONTRADO")
        print("  DESATIVADA:", "SIM" if user.get("disabled") is True else "NAO" if user.get("disabled",False) is False else "INCONCLUSIVO")
        claims = json.loads(user.get("customAttributes","{}"))
        if not isinstance(claims,dict):
            raise ValueError("claims")
        role = claims.get("guardianQaRole")
        print("  CLAIM QA:", role if role in ("triage","activation") else "AUSENTE_OU_OUTRA")
        print("  CLAIMS ADICIONAIS:", len(set(claims)-{"guardianQaRole"}))
        providers = user.get("providerUserInfo",[])
        if not isinstance(providers,list):
            raise ValueError("providers")
        print("  PROVEDOR PASSWORD:", "SIM" if any(p.get("providerId")=="password" for p in providers) else "NAO")
        print("  TOTAL PROVEDORES:",len(providers))
        print("  EMAIL PRESENTE:", "SIM" if isinstance(user.get("email"),str) and user["email"] else "NAO")
        if project.endswith("-qa-general"):
            expected_role = "triage" if uid == "fixture_triage" else "activation"
            expected_name = "Guardian QA GERAL preparation: "+expected_role
            print("  METADADOS FIXTURE EXATOS:", "SIM" if claims=={"guardianQaRole":expected_role} and user.get("displayName")==expected_name else "NAO")
    print("ENCONTRADAS NO CONJUNTO CONSULTADO:",len(found))

def main():
    failures=0
    for project,(number,uids) in PROJECTS.items():
        print("\n==",project,"==")
        try:
            inspect(project,number,uids)
        except urllib.error.HTTPError as error:
            failures+=1
            print("CONSULTA INCONCLUSIVA: HTTP",error.code)
        except Exception:
            failures+=1
            print("CONSULTA INCONCLUSIVA")
    print("\nCONSULTAS INCONCLUSIVAS:",failures)
    print("MARCO03_IDENTIDADES_RESERVADAS_"+("PARCIAL" if failures else "OK"))
    print("AUSENCIA NOS UIDS CONSULTADOS NAO PROVA AUSENCIA EM TODO O AUTH")
    print("NENHUM LOGIN OU TOKEN DE USUARIO EMITIDO")
    print("NENHUMA CONFIGURACAO ALTERADA")
    print("NO_GO_DEPLOY_PRODUCAO")
    return 2 if failures else 0
if __name__ == "__main__":
    raise SystemExit(main())
