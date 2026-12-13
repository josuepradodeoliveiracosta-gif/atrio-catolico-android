#!/usr/bin/env python3
"""Focused read-only WIF trust diagnostic; no token issuance or Firestore calls."""
import json
import re
import subprocess

P = "atrio-catolico"
N = "256733686427"
POOL = "guardian-v2-prod"
PROVIDER = "github-main"
REPO = "josuepradodeoliveiracosta-gif/atrio-catolico-android"
RID = "1432799501"
OWNER = REPO.split("/")[0]
OID = "347622360"
SA = "guardian-v2-runner@" + P + ".iam.gserviceaccount.com"
WF = REPO + "/.github/workflows/guardiao-v2-prod-runner.yml@refs/heads/main"
ISSUER = "https://token.actions.githubusercontent.com"
BASE = "iam.googleapis.com/projects/" + N + "/locations/global/workloadIdentityPools/" + POOL
KNOWN = {
    "repository": REPO, "repository_id": RID,
    "repository_owner": OWNER, "repository_owner_id": OID,
    "ref": "refs/heads/main", "workflow_ref": WF,
    "job_workflow_ref": WF, "sub": "repo:" + REPO + ":ref:refs/heads/main",
    "ref_type": "branch", "event_name": "schedule",
}
errors = []

def gc(label, *args, kind=dict):
    try:
        r = subprocess.run(["gcloud", *args, "--project="+P, "--format=json", "--quiet"],
                           capture_output=True, text=True, timeout=60, check=False)
        if r.returncode:
            raise ValueError("read_failed")
        obj = json.loads(r.stdout)
        if not isinstance(obj, kind):
            raise ValueError("type")
        return obj
    except Exception:
        errors.append(label)
        print(label + ": INCONCLUSIVO")
        return None

def status(label, value):
    print(label + ":", "SIM" if value else "NAO")

def mapping_kind(value):
    allowed = ["sub", "repository", "repository_id", "repository_owner",
               "repository_owner_id", "ref", "workflow_ref", "job_workflow_ref",
               "environment", "event_name"]
    if value is None:
        return "AUSENTE"
    if value in ["assertion."+a for a in allowed]:
        return value
    return "OUTRA_EXPRESSAO"

def classify_member(m):
    if not isinstance(m, str):
        return "INVALIDO"
    candidates = {
        "principalSet://"+BASE+"/attribute.repository_id/"+RID: "REPOSITORIO_ID_EXATO",
        "principalSet://"+BASE+"/attribute.repository/"+REPO: "REPOSITORIO_NOME_EXATO",
        "principalSet://"+BASE+"/attribute.repository_owner_id/"+OID: "OWNER_ID_EXATO",
        "principalSet://"+BASE+"/attribute.repository_owner/"+OWNER: "OWNER_NOME_EXATO",
        "principalSet://"+BASE+"/*": "POOL_INTEIRO",
        "principal://"+BASE+"/subject/repo:"+REPO+":ref:refs/heads/main": "SUBJECT_REPO_MAIN_EXATO",
    }
    if m in candidates:
        return candidates[m]
    if BASE in m:
        return "OUTRO_VINCULO_NO_POOL"
    return "OUTRO_PRINCIPAL"

def condition_report(cond):
    if not isinstance(cond, str) or not cond.strip():
        print("CONDICAO: AUSENTE")
        return
    # Narrow recognizer, never a CEL evaluator. Do not print unknown raw expressions.
    parts = cond.split("&&")
    print("PARTES SEPARADAS POR &&:", len(parts))
    seen = set()
    for i, part in enumerate(parts, 1):
        m = re.fullmatch(r"""\s*assertion\.([a-z_]+)\s*==\s*(['"])([^'"]*)\2\s*""", part)
        if not m:
            print("CLAUSULA", i, "EXPRESSAO_NAO_RECONHECIDA")
            continue
        claim, _, value = m.groups()
        if claim in KNOWN:
            result = "ESPERADO" if value == KNOWN[claim] else "DIVERGENTE"
            print("CLAUSULA", i, claim, result)
            seen.add(claim)
        elif claim in ("environment", "aud", "iss"):
            print("CLAUSULA", i, claim, "PRESENTE_REVISAR")
        else:
            print("CLAUSULA", i, "OUTRA_CLAIM_REVISAR")
    for key in ("repository_id", "repository_owner_id", "ref", "workflow_ref"):
        status("CLAIM SIMPLES "+key+" IDENTIFICADA", key in seen)
    print("NOTA: reconhecimento sintatico, nao avaliacao CEL.")

def main():
    project = gc("PROJETO", "projects", "describe", P)
    if not project or project.get("projectId") != P or str(project.get("projectNumber")) != N:
        raise SystemExit("INTERROMPIDO: PROJETO DIVERGENTE")
    print("PROJETO OFICIAL CONFIRMADO")
    account = gc("IAM CONTA", "iam", "service-accounts", "get-iam-policy", SA)
    if account is not None:
        for b in account.get("bindings", []):
            role = b.get("role")
            print("PAPEL CONTA:", role if role in ("roles/iam.workloadIdentityUser",
                "roles/iam.serviceAccountTokenCreator") else "OUTRO_REVISAR")
            status("CONDICIONAL", bool(b.get("condition")))
            for member in b.get("members", []):
                print("MEMBRO:", classify_member(member))
    pool = gc("POOL", "iam", "workload-identity-pools", "describe", POOL, "--location=global")
    if pool is not None:
        status("POOL ATIVO", pool.get("state")=="ACTIVE" and not pool.get("disabled", False))
    providers = gc("PROVEDORES", "iam", "workload-identity-pools", "providers", "list",
                   "--workload-identity-pool="+POOL, "--location=global", kind=list)
    if providers is not None:
        print("TOTAL PROVEDORES:", len(providers))
        print("OUTROS PROVEDORES ATIVOS:", sum(
            x.get("name","").split("/")[-1]!=PROVIDER and x.get("state")=="ACTIVE"
            and not x.get("disabled", False) for x in providers))
    p = gc("PROVEDOR ALVO", "iam", "workload-identity-pools", "providers", "describe", PROVIDER,
           "--workload-identity-pool="+POOL, "--location=global")
    if p is not None:
        status("PROVEDOR ATIVO", p.get("state")=="ACTIVE" and not p.get("disabled", False))
        types = [k for k in ("oidc","aws","saml","x509") if k in p]
        print("TIPO:", ",".join(types) or "NAO_IDENTIFICADO")
        oidc = p.get("oidc", {})
        issuer = oidc.get("issuerUri")
        print("EMISSOR:", "GITHUB_EXATO" if issuer==ISSUER else
              "GITHUB_COM_BARRA_FINAL" if issuer==ISSUER+"/" else
              "AUSENTE" if not issuer else "OUTRO_REVISAR")
        audiences = oidc.get("allowedAudiences", [])
        print("AUDIENCIAS EXPLICITAS:", len(audiences))
        mapping = p.get("attributeMapping", {})
        for key in ("google.subject","attribute.repository","attribute.repository_id",
                    "attribute.repository_owner","attribute.repository_owner_id",
                    "attribute.ref","attribute.workflow_ref","attribute.environment"):
            print("MAP", key, mapping_kind(mapping.get(key)))
        print("TOTAL MAPEAMENTOS:",len(mapping))
        condition_report(p.get("attributeCondition"))
    print("CONSULTAS INCONCLUSIVAS:",len(errors))
    print("MARCO03_RUNNER_DIAGNOSTICO_"+("PARCIAL" if errors else "OK"))
    print("NENHUMA CREDENCIAL EMITIDA")
    print("NENHUM DOCUMENTO CONSULTADO")
    print("NENHUMA CONFIGURACAO ALTERADA")
    print("NO_GO_ESCRITA_REAL")
    print("NO_GO_DEPLOY_PRODUCAO")
    return 2 if errors else 0

if __name__ == "__main__":
    raise SystemExit(main())
