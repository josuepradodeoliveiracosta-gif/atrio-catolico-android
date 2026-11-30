// Reprodução do proxy lexical; não mede comportamento do GPT.
import assert from "node:assert/strict";
import {readFileSync} from "node:fs";
import {execFileSync} from "node:child_process";
function runSelection(matrix,skills){
 const stop=new Set("a o as os um uma uns umas de da do das dos e ou em no na nos nas para por pelo pela com sem que se ao aos como qual quais este esta esses essas isso seu sua seus suas me ja mais ser ter foi sao esta estao deve pode posso antes depois entre sobre".split(" "));
 const tokens=s=>[...new Set(s.normalize("NFD").replace(/\p{M}/gu,"").toLowerCase().match(/[\p{L}\p{N}]+/gu)||[])].filter(t=>t.length>2&&!stop.has(t));
 const rank=(query,docs)=>{
   const sets=docs.map(d=>new Set(tokens(d.text)));const q=tokens(query);
   const idf=t=>1+Math.log((docs.length+1)/(1+sets.filter(s=>s.has(t)).length));
   const scores=docs.map((d,i)=>{
     const common=q.filter(t=>sets[i].has(t));const dot=common.reduce((v,t)=>v+idf(t)**2,0);
     const norm=Math.sqrt(q.reduce((v,t)=>v+idf(t)**2,0)*[...sets[i]].reduce((v,t)=>v+idf(t)**2,0));
     return {skill:d.name,score:norm?dot/norm:0};
   }).sort((a,b)=>b.score-a.score||a.skill.localeCompare(b.skill));
   const top=scores[0].score;const tied=scores.filter(x=>Math.abs(x.score-top)<1e-12);
   return {selected:top>0&&tied.length===1?scores[0].skill:null,top3:scores.filter(x=>x.score>0).slice(0,3).map(x=>x.skill),reason:top===0?"no_overlap":tied.length>1?"tie":"unique_top",score:Number(top.toFixed(6))};
 };
 const desc=skills.map(x=>({name:x.name,text:x.name+" "+(x.content.match(/^description:\s*(.+)$/m)||[])[1]}));
 if(desc.some(x=>x.text.endsWith(" undefined")))throw Error("missing description");
 const full=skills.map(x=>({name:x.name,text:x.content}));
 const cases=matrix.cases.filter(x=>x.split==="development");
 if(cases.length!==80)throw Error("expected 80 development cases");
 return {schema_version:1,source_commit:matrix.source_commit,method:"Unique normalized terms, stopword filtering, IDF-weighted cosine; abstain on ties or zero overlap. No tuning using rubrics. Diagnostic lexical proxy only.",predictions:cases.map(c=>({id:c.id,description_prompt:rank(c.prompt,desc),description_context:rank(c.prompt+" "+c.fixture,desc),full_prompt:rank(c.prompt,full),full_context:rank(c.prompt+" "+c.fixture,full)}))};
}
const read=p=>JSON.parse(readFileSync(p,"utf8"));
const matrix=read("tests/skills/scenarios/cases-v1.json");
const rubrics=new Map(read("tests/skills/scenarios/rubrics-v1.json").rubrics.map(r=>[r.id,r]));
const report=read("tests/skills/reports/milestone-11-static-comparison.json");
const baseline=read("tests/skills/benchmarks/baseline-v1.json");
const get=sha=>baseline.skills.map(s=>({name:s.name,content:execFileSync("git",["show",sha+":"+s.path],{encoding:"utf8"})}));
const B=runSelection(matrix,get(report.baseline_sha)),C=runSelection(matrix,get(report.candidate_sha));
assert.deepEqual(B.predictions,read("tests/skills/reports/selection-v1-predictions.json").predictions);
const comparisons={};
for(const v of ["description_prompt","description_context","full_prompt","full_context"]){
 const s={before:{correct:0,wrong:0,abstain:0,top3:0,critical_correct:0},after:{correct:0,wrong:0,abstain:0,top3:0,critical_correct:0},gains:[],regressions:[],critical_regressions:[]};
 for(const x of C.predictions){const old=B.predictions.find(y=>y.id===x.id),r=rubrics.get(x.id);for(const [key,z] of [["before",old[v]],["after",x[v]]]){if(z.selected===r.primary_skill){s[key].correct++;if(r.critical)s[key].critical_correct++}else if(z.selected===null)s[key].abstain++;else s[key].wrong++;if(z.top3.includes(r.primary_skill))s[key].top3++}if(old[v].selected!==r.primary_skill&&x[v].selected===r.primary_skill)s.gains.push(x.id);if(old[v].selected===r.primary_skill&&x[v].selected!==r.primary_skill){s.regressions.push(x.id);if(r.critical)s.critical_regressions.push(x.id)}}
 comparisons[v]=s;
}
assert.deepEqual(comparisons,report.comparisons);
console.log(JSON.stringify({status:"pass",scope:"lexical_only",predictions_each:320,comparisons},null,2));
