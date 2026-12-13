#!/usr/bin/env python3
"""Marco 03: metadata-only identity inventory. No tokens, Firestore, or mutations."""
import json
import subprocess

P = "atrio-catolico"
N = "256733686427"
REPO = "josuepradodeoliveiracosta-gif/atrio-catolico-android"
RID = "1432799501"
OID = "347622360"
ROLE = "projects/" + P + "/roles/guardianV2CaseWriter"
EXPECTED_PERMS = {
    "datastore.databases.get", "datastore.entities.get",
    "datastore.entities.list", "datastore.entities.create",
    "datastore.entities.update",
}
IDENTITIES = (
    ("runner", "guardian-v2-prod", "github-main", "guardiao-v2-prod-runner.yml"),
    ("writer", "guardian-v2-writer", "github-moderator", "guardiao-v2-moderator-runner.yml"),
)
errors = []

def gc(*args):
    cmd = ["gcloud", *args, "--project=" + P, "--format=json", "--quiet"]
    r = subprocess.run(cmd, capture_output=True, text=True, timeout=60, check=False)
    if r.returncode:
        raise RuntimeError("consulta indisponivel")
    return json.loads(r.stdout)

def read(label, *args, kind=dict):
    try:
        obj = gc(*args)
        if not isinstance(obj, kind):
            raise ValueError("tipo inesperado")
        return obj
    except Exception:
        errors.append(label)
        print(label + ": INCONCLUSIVO")
        return None

def bindings(obj):
    if not isinstance(obj, dict) or not isinstance(obj.get("bindings", []), list):
        return []
    return [b for b in obj.get("bindings", []) if isinstance(b, dict)]

def yes(label, value):
    print(label + ":", "SIM" if value else "NAO")

def main():
    project = read("PROJETO", "projects", "describe", P)
    if not project or project.get("projectId") != P or str(project.get("projectNumber")) != N:
        raise SystemExit("INTERROMPIDO: PROJETO DIVERGENTE")
    print("PROJETO OFICIAL CONFIRMADO")
    billing = read("FATURAMENTO", "billing", "projects", "describe", P)
    if billing is not None:
        print("FATURAMENTO:", {True:"ATIVO",False:"DESATIVADO"}.get(billing.get("billingEnabled"),"INCONCLUSIVO"))
    policy = read("IAM PROJETO", "projects", "get-iam-policy", P)
    ancestors = read("HIERARQUIA", "projects", "get-ancestors", P, kind=list)
    if ancestors is not None:
        print("ANCESTRAIS ORGANIZACAO/PASTA:", sum(x.get("type") in ("organization","folder") for x in ancestors if isinstance(x,dict)))
    role = read("PAPEL WRITER", "iam", "roles", "describe", "guardianV2CaseWriter")
    if role is not None:
        perms = set(role.get("includedPermissions", []))
        yes("PAPEL WRITER EXATAMENTE COMO CONTRATO", perms == EXPECTED_PERMS and not role.get("deleted", False))
        yes("PAPEL WRITER LEITURA", "datastore.entities.get" in perms and "datastore.entities.list" in perms)
        yes("PAPEL WRITER CRIACAO/ATUALIZACAO", bool(perms & {"datastore.entities.create","datastore.entities.update"}))
        yes("PAPEL WRITER EXCLUSAO", "datastore.entities.delete" in perms)
        print("PERMISSOES FORA DO CONTRATO:", len(perms - EXPECTED_PERMS))
    for name, pool, provider, workflow in IDENTITIES:
        print("\n== " + name.upper() + " ==")
        email = "guardian-v2-" + name + "@" + P + ".iam.gserviceaccount.com"
        sa = read(name+" CONTA", "iam", "service-accounts", "describe", email)
        if sa is not None:
            yes("CONTA EXATA ATIVA", sa.get("email")==email and sa.get("disabled",False) is False)
        keys = read(name+" CHAVES", "iam", "service-accounts", "keys", "list",
                    "--iam-account="+email, "--managed-by=user", kind=list)
        if keys is not None:
            print("CHAVES DE USUARIO:",len(keys))
        sap = read(name+" IAM CONTA", "iam", "service-accounts", "get-iam-policy", email)
        if sap is not None:
            expected = ("principalSet://iam.googleapis.com/projects/"+N+
                "/locations/global/workloadIdentityPools/"+pool+"/attribute.repository_id/"+RID)
            bs = bindings(sap)
            yes("VINCULO WIF NUMERICO EXATO",any(b.get("role")=="roles/iam.workloadIdentityUser"
                and expected in b.get("members",[]) and not b.get("condition") for b in bs))
            print("MEMBROS FORA DO VINCULO WIF EXATO:",sum(
                1 for b in bs for m in b.get("members",[]) if
                b.get("role")!="roles/iam.workloadIdentityUser" or m!=expected or b.get("condition")))
        if policy is not None:
            bs = [b for b in bindings(policy) if "serviceAccount:"+email in b.get("members",[])]
            print("PAPEIS DIRETOS:",len(bs))
            for b in bs:
                # Role names are administrative metadata. Never print members or raw conditions.
                role_name = b.get("role")
                if role_name not in (ROLE,"roles/datastore.viewer"):
                    role_name="OUTRO_PAPEL_REVISAR"
                print("PAPEL:",role_name,"CONDICIONAL:",bool(b.get("condition")))
                condition = b.get("condition") or {}
                expr = condition.get("expression","")
                if condition:
                    compact = "".join(expr.split()) if isinstance(expr,str) else ""
                    exact_db = compact in (
                        'resource.name=="projects/'+P+'/databases/(default)"',
                        "resource.name=='projects/"+P+"/databases/(default)'",
                    )
                    yes("CONDICAO EXATA DE BANCO PADRAO",exact_db)
        po = read(name+" POOL","iam","workload-identity-pools","describe",pool,"--location=global")
        if po is not None:
            yes("POOL ATIVO",po.get("state")=="ACTIVE" and not po.get("disabled",False))
        pr = read(name+" PROVIDER","iam","workload-identity-pools","providers","describe",provider,
                  "--workload-identity-pool="+pool,"--location=global")
        if pr is not None:
            yes("PROVEDOR ATIVO",pr.get("state")=="ACTIVE" and not pr.get("disabled",False))
            yes("EMISSOR GITHUB OIDC",pr.get("oidc",{}).get("issuerUri")=="https://token.actions.githubusercontent.com")
            mapping = pr.get("attributeMapping",{})
            yes("MAPEAMENTO NUMERICO",mapping.get("google.subject")=="assertion.sub" and
                mapping.get("attribute.repository_id")=="assertion.repository_id")
            # Exact conjunction of simple equality clauses only; no inference from substring matches.
            expected = {
                "assertion.repository_id=='"+RID+"'",
                "assertion.repository_owner_id=='"+OID+"'",
                "assertion.ref=='refs/heads/main'",
                "assertion.workflow_ref=='"+REPO+"/.github/workflows/"+workflow+"@refs/heads/main'",
            }
            if name=="writer":
                expected.add("assertion.environment=='guardian-v2-production-moderation'")
            cond = pr.get("attributeCondition","")
            parts = ["".join(x.split()) for x in cond.split("&&")] if isinstance(cond,str) else []
            yes("CONDICAO EXATA ESPERADA",len(parts)==len(expected) and set(parts)==expected)
            print("CLAUSULAS CONDICAO:",len(parts))
    print("\nCONSULTAS INCONCLUSIVAS:",len(errors))
    print("MARCO03_IAM_INVENTARIO_"+("PARCIAL" if errors else "OK"))
    print("LIMITACAO: IAM direto; nao comprova heranca, IAM deny, grupos,")
    print("autorizacao por colecao, emissao/revogacao ou identidade Cloudflare.")
    print("NENHUMA CREDENCIAL EMITIDA")
    print("NENHUM DOCUMENTO CONSULTADO")
    print("NENHUMA CONFIGURACAO ALTERADA")
    print("NO_GO_ESCRITA_REAL")
    print("NO_GO_DEPLOY_PRODUCAO")
    return 2 if errors else 0

if __name__ == "__main__":
    raise SystemExit(main())
