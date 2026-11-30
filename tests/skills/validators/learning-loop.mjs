// Validação determinística, sem rede, inferência ou execução de propostas.
import assert from "node:assert/strict";
import {readFileSync,readdirSync,lstatSync} from "node:fs";
import {execFileSync} from "node:child_process";
const root="docs/skills-learning/";
const sha=x=>typeof x==="string"&&/^[0-9a-f]{40}$/.test(x);
const skills=["maestro","engenharia","seguranca","infraestrutura","qualidade","design","conhecimento"];
const allowedTargets=["docs/organizacao/SKILLS-ATRIO.md",...skills.map(n=>".agents/skills/atrio-"+n+"/SKILL.md")];
const keys=(o,ks)=>{assert.ok(o&&typeof o==="object"&&!Array.isArray(o),"objeto");assert.deepEqual(Object.keys(o).sort(),[...ks].sort(),"campos");};
const safe=(s,max)=>typeof s==="string"&&s.length>0&&s.length<=max&&!/[\x00-\x1f\x7f]/.test(s)&&!/(?:-----BEGIN [A-Z ]*PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AIza[0-9A-Za-z_-]{30,}|[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}|https?:\/\/)/i.test(s);
const pathOk=p=>typeof p==="string"&&p.length<=240&&/^[A-Za-z0-9_.\/-]+$/.test(p)&&!p.startsWith("/")&&!p.split("/").some(x=>!x||x==="."||x==="..")&&!/(?:^|\/)(?:\.env(?:\.|$)|secrets?(?:\/|\.|$)|.*\.(?:pem|key|jks|p12)$)/i.test(p);
function validate(x){
 keys(x,["schema_version","id","date","kind","work_sha","library_sha","primary","applied","evidence","finding","outcome","reason","proposal"]);
 assert.equal(x.schema_version,1);assert.ok(typeof x.id==="string"&&/^\d{4}-\d{2}-\d{2}-[a-z0-9-]{3,64}$/.test(x.id));assert.ok(typeof x.date==="string"&&/^\d{4}-\d{2}-\d{2}$/.test(x.date)&&x.id.startsWith(x.date+"-"));
 assert.ok(["work_review","historical_review"].includes(x.kind));assert.ok(sha(x.work_sha)&&sha(x.library_sha));assert.ok(skills.includes(x.primary));
 assert.ok(Array.isArray(x.applied)&&x.applied.length>0&&x.applied.length<=7&&x.applied[0]===x.primary&&new Set(x.applied).size===x.applied.length&&x.applied.every(s=>skills.includes(s)));
 assert.ok(Array.isArray(x.evidence)&&x.evidence.length>=1&&x.evidence.length<=5);for(const e of x.evidence){keys(e,["sha","path"]);assert.ok(sha(e.sha)&&pathOk(e.path));}
 assert.ok(safe(x.finding,600)&&safe(x.reason,400));assert.ok(["no_change","blocked","propose"].includes(x.outcome));
 if(x.outcome!=="propose"){assert.equal(x.proposal,null);return;}
 keys(x.proposal,["target","change","test_plan","risk","rollback_sha"]);
 assert.ok(allowedTargets.includes(x.proposal.target)&&safe(x.proposal.change,600)&&safe(x.proposal.test_plan,600)&&["low","medium"].includes(x.proposal.risk)&&x.proposal.rollback_sha===x.library_sha);
}
const seed=JSON.parse(readFileSync(root+"records/2026-11-30-pilot-intake.json","utf8"));
const proposal={...seed,outcome:"propose",proposal:{target:allowedTargets[0],change:"Clarificar responsabilidade.",test_plan:"Repetir caso sintético e controle.",risk:"low",rollback_sha:seed.library_sha}};
let tests=0;function good(v){validate(v);tests++}function bad(v){assert.throws(()=>validate(v));tests++}
good(seed);good(proposal);good({...seed,outcome:"blocked"});bad({...seed,work_sha:"main"});bad({...seed,applied:["maestro","maestro"]});bad({...seed,applied:["engenharia"]});bad({...seed,outcome:"approved"});bad({...proposal,proposal:{...proposal.proposal,target:"AGENTS.md"}});bad({...proposal,proposal:{...proposal.proposal,target:".github/workflows/atrio-skills-evals.yml"}});bad({...proposal,proposal:{...proposal.proposal,risk:"high"}});bad({...proposal,proposal:{...proposal.proposal,rollback_sha:seed.work_sha}});bad({...seed,evidence:[{sha:seed.work_sha,path:"../secret.txt"}]});bad({...seed,evidence:[{sha:seed.work_sha,path:".env"}]});bad({...seed,finding:"contato pessoa@example.invalid"});bad({...seed,proposal:proposal.proposal});bad({...seed,extra:"approved"});bad({...seed,evidence:[]});bad({...proposal,proposal:{...proposal.proposal,test_plan:""}});bad({...seed,finding:"https://example.invalid/private"});bad({...seed,finding:"x".repeat(601)});
const pilot=JSON.parse(readFileSync(root+"pilot.json","utf8"));
keys(pilot,["schema_version","mode","baseline_sha","pilot_library_sha","promotion","automatic_merge","automatic_protection_changes","external_ai_api"]);
assert.equal(pilot.schema_version,1);assert.equal(pilot.mode,"controlled_pilot");assert.equal(pilot.baseline_sha,"111bf14878655ffd79543a955b2d1f28d930aac7");assert.ok(sha(pilot.pilot_library_sha));assert.equal(pilot.promotion,"manual_review_and_explicit_authorization");for(const k of ["automatic_merge","automatic_protection_changes","external_ai_api"])assert.equal(pilot[k],false);
const gitExists=(spec)=>execFileSync("git",["cat-file","-e",spec],{stdio:"pipe"});
gitExists(pilot.baseline_sha+"^{commit}");gitExists(pilot.pilot_library_sha+"^{commit}");for(const p of allowedTargets)gitExists(pilot.pilot_library_sha+":"+p);
const ids=new Set();const files=readdirSync(root+"records").sort();assert.ok(files.length>0);
for(const file of files){assert.ok(/^\d{4}-\d{2}-\d{2}-[a-z0-9-]{3,64}\.json$/.test(file));const p=root+"records/"+file;const st=lstatSync(p);assert.ok(st.isFile()&&!st.isSymbolicLink()&&st.size<=8192);const x=JSON.parse(readFileSync(p,"utf8"));validate(x);assert.equal(file,x.id+".json");assert.ok(!ids.has(x.id));ids.add(x.id);gitExists(x.work_sha+"^{commit}");gitExists(x.library_sha+"^{commit}");for(const e of x.evidence){gitExists(e.sha+"^{commit}");gitExists(e.sha+":"+e.path);}if(x.proposal)gitExists(x.library_sha+":"+x.proposal.target);}
console.log(JSON.stringify({status:"pass",unit_tests:tests,records:ids.size,scope:"schema_reference_validation_only"},null,2));
