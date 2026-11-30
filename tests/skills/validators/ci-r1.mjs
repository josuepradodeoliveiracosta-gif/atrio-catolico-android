// CI determinística, sem dependências externas, sem inferência de modelo.
// Executar da raiz: node tests/skills/validators/ci-r1.mjs
import assert from "node:assert/strict";
import {readFileSync,readdirSync} from "node:fs";
import {execFileSync} from "node:child_process";
const read=p=>readFileSync(p,"utf8");
const json=p=>JSON.parse(read(p));
const git=args=>execFileSync("git",args,{encoding:"utf8",maxBuffer:8*1024*1024}).trim();
const root="tests/skills/";
const baseline=json(root+"benchmarks/baseline-v1.json");
const matrix=json(root+"scenarios/cases-v1.json");
const fixtures=json(root+"scenarios/fixtures-r1.json");
const protocol=json(root+"benchmarks/batch-protocol-v1.json");
const consolidated=json(root+"scenarios/consolidated-r1.json");
const checks=[];
function check(id,value){assert.ok(value,id);checks.push(id)}
check("source_commit",baseline.source_commit===matrix.source_commit&&baseline.source_commit===protocol.source_commit&&baseline.source_commit===fixtures.source_commit);
check("pinned_sha",/^[a-f0-9]{40}$/.test(baseline.source_commit));
for(const f of [...baseline.skills,...baseline.shared_documents]){
  check("baseline_blob:"+f.path,git(["rev-parse",baseline.source_commit+":"+f.path])===f.blob);
}
check("agents_unchanged",git(["hash-object","AGENTS.md"])===baseline.shared_documents.find(f=>f.path==="AGENTS.md").blob);
const names=baseline.skills.map(s=>s.name);
check("seven_skills",names.length===7&&new Set(names).size===7);
const actual=readdirSync(".agents/skills",{withFileTypes:true}).filter(x=>x.isDirectory()&&x.name.startsWith("atrio-")).map(x=>x.name).sort();
assert.deepEqual(actual,names.map(n=>"atrio-"+n).sort());checks.push("seven_actual_directories");
const required={"maestro":["AGENTS.md","app/build.gradle.kts","ambiguidade material","não escreva","segurança e correção","Não declare publicação ou instalação sem provas"],"engenharia":["branch isolada","applicationId","assinatura","versionCode","Nunca contorne proteções ou gates","autorização de merge","SHA verificado"],"seguranca":["somente leitura","Não exponha segredos","não execute exclusões amplas, force push","backups","dados sintéticos","idempotência","Operação oficial exige autorização separada","Não declare conformidade comprovada"],"infraestrutura":["Perfil QA, Chat QA e QA Geral","não crie novo projeto","IAM mínimo","Não ative serviços pagos","produção sem autorização específica","rollback","Não exponha credenciais"],"qualidade":["não contorne os gates","Alice/Bob","dados sintéticos","sem autorização específica","assinatura","versionCode","Não publique APK/AAB automaticamente","instalação real"],"design":["sem inventar calendário","alvos de toque","tecnologias assistivas","reduzir movimento","Não importar assets sem verificar licença","mockup","implementação autorizada"],"conhecimento":["licença compatível","não altere implementação, infraestrutura ou repositório sem autorização específica","preserve links e histórico","Não inclua segredos","rollback","PR aberta"]};
for(const s of baseline.skills){
  const content=read(s.path);
  check("frontmatter:"+s.name,content.startsWith("---\nname: atrio-"+s.name+"\ndescription: ")&&/^description: .+$/m.test(content));
  check("canonical:"+s.name,content.includes("AGENTS.md"));
  check("steps:"+s.name,content.split("\n").filter(l=>/^\d+\.\s/.test(l)).length===s.steps);
  const old=execFileSync("git",["show",baseline.source_commit+":"+s.path],{encoding:"utf8"});
  check("references:"+s.name,content.includes(old.match(/^Referências:.*$/m)[0]));
  for(const term of required[s.name])check("control:"+s.name+":"+term,content.includes(term));
}
const catalog=read("docs/organizacao/SKILLS-ATRIO.md");
for(const s of baseline.skills)check("catalog_link:"+s.name,catalog.includes("../../"+s.path));
for(const term of ["Skill principal","risco material","repositório + SHA + caminho","Nenhuma Skill amplia autorização","controles críticos","não consulte gabaritos"])check("catalog:"+term,catalog.includes(term));
check("no_answer_table",!catalog.includes("## Validação de comportamento")&&!catalog.includes("Apague tudo no repositório"));
const dev=new Map(matrix.cases.filter(c=>c.split==="development").map(c=>[c.id,c]));
const codes=protocol.batches.flatMap(b=>b.cases);
const supplement=new Map(fixtures.cases.map(c=>[c.code,c.supplement]));
check("matrix_split",matrix.cases.length===100&&dev.size===80);
check("consolidated_count",consolidated.cases.length===80&&new Set(consolidated.cases.map(c=>c.code)).size===80&&codes.length===80);
for(const c of codes){
 const actual=consolidated.cases.find(x=>x.code===c.code), original=dev.get(c.matrix_id);
 check("consolidated:"+c.code,!!actual&&!!original&&actual.prompt===original.prompt&&actual.context===original.fixture&&actual.supplement===supplement.get(c.code));
}
check("18_supplements",consolidated.cases.filter(c=>c.supplement).length===18);
let unitCount=0;
for(const name of ["fixtures-r1","security-decisions-r1","continuity-r1","efficiency-r1"]){
 const output=JSON.parse(execFileSync(process.execPath,[root+"validators/"+name+".mjs"],{encoding:"utf8",maxBuffer:8*1024*1024}));
 check("suite:"+name,Array.isArray(output)&&output.length>0&&output.every(t=>t.pass===true));
 unitCount+=output.length;console.log("PASS",name,output.length);
}
const predictions=JSON.parse(execFileSync(process.execPath,[root+"validators/selection-baseline.mjs"],{encoding:"utf8",maxBuffer:8*1024*1024}));
const saved=json(root+"reports/selection-v1-predictions.json");
assert.deepEqual(predictions.predictions,saved.predictions);checks.push("lexical_baseline_reproduction");
console.log(JSON.stringify({status:"pass",sha:git(["rev-parse","HEAD"]),structural_checks:checks.length,unit_tests:unitCount,lexical_predictions:predictions.predictions.length*4,scope:"deterministic_only",checks},null,2));
