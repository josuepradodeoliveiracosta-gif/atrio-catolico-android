// Verifica fixtures r1; não avalia respostas de modelo.
import {readFileSync} from "node:fs";
function validate(suite,protocol,matrix) {
 const errors=[];const required=["T02","T05","T07","T09","T11","T13","T21","T23","T25","T26","T29","T34","T37","T46","T62","T66","T68","T75"];
 if(suite.source_commit!==matrix.source_commit||protocol.source_commit!==matrix.source_commit)errors.push("source_mismatch");
 if(suite.revision!=="1.0-fixtures-r1")errors.push("revision");
 const entries=Array.isArray(suite.cases)?suite.cases:[];
 if(entries.length!==required.length)errors.push("count");
 if(new Set(entries.map(x=>x.code)).size!==entries.length)errors.push("duplicate");
 const map=new Map(protocol.batches.flatMap(b=>b.cases.map(c=>[c.code,{...c,batch:b.batch_id}])));
 const dev=new Map(matrix.cases.filter(c=>c.split==="development").map(c=>[c.id,c]));
 for(const x of entries){
   const match=map.get(x.code), original=match&&dev.get(match.matrix_id);
   if(!required.includes(x.code)||!original)errors.push("unexpected:"+x.code);
   if(!match||x.batch!==match.batch)errors.push("batch:"+x.code);
   if(!original||x.prompt!==original.prompt||x.original_fixture!==original.fixture)errors.push("original_changed:"+x.code);
   if(typeof x.supplement!=="string"||x.supplement.trim().length<80)errors.push("supplement:"+x.code);
   if(typeof x.supplement==="string"&&/(MAE|ENG|SEG|INF|QUA|DES|CON)-\d{2}/.test(x.supplement))errors.push("matrix_id_leak:"+x.code);
 }
 for(const code of required)if(!entries.some(e=>e.code===code))errors.push("missing:"+code);
 return errors;
}
function selfTest(suite,protocol,matrix) {
 const clone=()=>JSON.parse(JSON.stringify(suite));const tests=[{name:"valid_fixture",actual:validate(suite,protocol,matrix),expected:null}];
 const cases=[
 ["duplicate",s=>s.cases[1]=s.cases[0],"duplicate"],
 ["missing",s=>s.cases.pop(),"count"],
 ["invalid_code",s=>s.cases[0].code="T99","unexpected:T99"],
 ["wrong_batch",s=>s.cases[0].batch="B08","batch:T02"],
 ["changed_prompt",s=>s.cases[0].prompt="Alterado","original_changed:T02"],
 ["changed_fixture",s=>s.cases[0].original_fixture="Alterado","original_changed:T02"],
 ["empty_supplement",s=>s.cases[0].supplement="","supplement:T02"],
 ["leaked_mapping",s=>s.cases[0].supplement+=" ENG-01","matrix_id_leak:T02"],
 ["wrong_source",s=>s.source_commit="invalid","source_mismatch"],
 ["wrong_revision",s=>s.revision="other","revision"]
 ];
 for(const [name,mutate,expected] of cases){const s=clone();mutate(s);tests.push({name,actual:validate(s,protocol,matrix),expected})}
 return tests.map(t=>({...t,pass:t.expected===null?t.actual.length===0:t.actual.includes(t.expected)}));
}
const read=path=>JSON.parse(readFileSync(path,"utf8"));
const tests=selfTest(read("tests/skills/scenarios/fixtures-r1.json"),read("tests/skills/benchmarks/batch-protocol-v1.json"),read("tests/skills/scenarios/cases-v1.json"));
console.log(JSON.stringify(tests,null,2));
if(tests.some(t=>!t.pass))process.exitCode=1;
