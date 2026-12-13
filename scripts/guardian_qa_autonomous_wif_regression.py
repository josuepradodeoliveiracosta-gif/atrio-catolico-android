#!/usr/bin/env python3
"""QA-only WIF read-only regression. No cloud mutations, artifacts or private log output."""
import os
from pathlib import Path
import tempfile
from guardian_qa_general_disabled_identities import Stop
from guardian_qa_general_remote_rules_ci import validate,reader,fetch_rules,sanitized_env
from guardian_qa_autonomous_private_preflight import ROOT,BASE,build,sha,private_write,run_phase

def regress(data):
    if sha(data)!=BASE:raise Stop("live_snapshot_changed")
    sec=ROOT/"tests/security"
    candidate,count=build(data.decode("utf-8"),(sec/"guardian-identity-shadow.rules").read_bytes())
    if count!=124:raise Stop("unexpected_allow_count")
    print("BASELINE_SHA256:",sha(data),flush=True)
    print("CANDIDATE_SHA256:",sha(candidate),flush=True)
    print("LEGACY_ALLOWS_GUARDED:",count,flush=True)
    env=sanitized_env(os.environ)
    with tempfile.TemporaryDirectory(prefix="guardian-wif-private-") as tmp:
        root=Path(tmp)
        home=root/"home";home.mkdir(mode=0o700)
        env.update(HOME=str(home),XDG_CONFIG_HOME=str(home/".config"),CLOUDSDK_CONFIG=str(home/".gcloud"))
        baseline=root/"baseline.rules";out=root/"candidate.rules"
        private_write(baseline,data);private_write(out,candidate)
        cli=sec/"node_modules/.bin/firebase"
        if not cli.is_file():raise Stop("dependencies_missing")
        basecmd="node --test --test-concurrency=1 qa-geral-celular.test.mjs && node guardian-qa-general-published-contract.test.mjs"
        for name,file in (("BASELINE",baseline),("CANDIDATE",out)):
            e=dict(env,GUARDIAN_GENERAL_CANDIDATE=str(file),GUARDIAN_GENERAL_PUBLISHED_CONTRACT=name.lower())
            cmd=basecmd+(" && node guardian-qa-autonomous-published.test.mjs" if name=="CANDIDATE" else "")
            log=root/(name+".log")
            code=run_phase(cli,sec,e,cmd,log,name)
            print(name+"_EXIT:",code,flush=True)
            if code:raise Stop(name.lower()+"_regression_failed")
            if name=="CANDIDATE":
                if "MARCO03_PRIVATE_CONTRACT_OK 37" not in log.read_text(errors="replace"):
                    raise Stop("candidate_marker_missing")
                print("MARCO03_PRIVATE_CONTRACT_OK 37",flush=True)

def main():
    os.umask(0o077)
    try:
        validate(os.environ)
        token=os.environ.pop("QA_RULES_ACCESS_TOKEN","")
        data=fetch_rules(reader(token))
        del token
        print("QA_RULES_READ_OK; billing disabled",flush=True)
        regress(data)
        print("MARCO03_PRIVATE_WIF_REGRESSION_OK",flush=True)
        print("NO_GO_DEPLOY_PRODUCAO")
        return 0
    except Stop as e:print("INTERROMPIDO:",str(e))
    except Exception:print("INTERROMPIDO: unexpected_failure")
    return 2
if __name__=="__main__":raise SystemExit(main())
