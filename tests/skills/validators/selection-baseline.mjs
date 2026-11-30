// Átrio Skills: lexical selection diagnostic, not a model evaluation.
// Run at repository root: node tests/skills/validators/selection-baseline.mjs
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
const names=["maestro","engenharia","seguranca","infraestrutura","qualidade","design","conhecimento"];
const matrix=JSON.parse(readFileSync("tests/skills/scenarios/cases-v1.json","utf8"));
if(!/^[a-f0-9]{40}$/.test(matrix.source_commit))throw Error("invalid pinned SHA");
const skills=names.map(name=>({name,content:execFileSync("git",["show",matrix.source_commit+":.agents/skills/atrio-"+name+"/SKILL.md"],{encoding:"utf8"})}));
process.stdout.write(JSON.stringify(runSelection(matrix,skills),null,2)+"\n");
