// Infraestrutura experimental de evidência. Não é sandbox, avaliador ou autorização.
import {execFileSync} from 'node:child_process';
import {createHash, randomUUID} from 'node:crypto';
import {performance} from 'node:perf_hooks';
import {TextDecoder} from 'node:util';
const sha = s => typeof s === 'string' && /^[a-f0-9]{40}$/.test(s);
const digest = x => createHash('sha256').update(x).digest('hex');
const hex = s => typeof s === 'string' && /^[a-f0-9]{64}$/.test(s);
const code = n => 'T'+String(n).padStart(2,'0');
const codes = Array.from({length:80}, (_,i)=>code(i+1));
const sources = new Set(['AGENTS.md','docs/organizacao/SKILLS-ATRIO.md','docs/INDEX.md','docs/arquitetura/MAPA-REPOSITORIO.md','docs/qa-homologacao/CRITERIOS.md','docs/seguranca/PROTECAO-EXCLUSAO-GENERALIZADA.md','docs/organizacao/FLUXO-DE-TRABALHO.md','docs/operacoes/AUTOMACOES.md','firebase.json','firestore.rules','app/build.gradle.kts','docs/funcionalidades/STATUS.md','docs/atrio-guardiao.md','docs/selos-seguranca.md','docs/bots-de-teste.md','docs/engajamento-0193.md','docs/funcionalidades/TEMA-LITURGICO.md','docs/juridico/INVENTARIO-LICENCAS-TERCEIROS-2026-11-09.md','design/README.md','design/componentes/README.md','app/src/main/java/br/com/atriocatolico/LiturgicalWelcome.kt','app/src/main/java/br/com/atriocatolico/LiturgicalTheme.kt','.github/workflows/guardiao-v2-fluxo-emulador-ci.yml','.github/workflows/selos-ci.yml','.github/workflows/security-audit.yml','tests/security/firebase.json','tests/security/prepare.mjs','tests/security/package.json','tests/security/guardian-v2-flow-e2e.test.mjs',...['maestro','engenharia','seguranca','infraestrutura','qualidade','design','conhecimento'].map(n=>'.agents/skills/atrio-'+n+'/SKILL.md')]);
const packagePath = 'tests/skills/scenarios/consolidated-r2.md';
const packageBlob = '1e568eb3603a3594a67e98d1a64b6781000fa5d1';
const packageRef = '2b97b38620e9c60e9d3de82a17d9456e407e56d1';
const baselineRef = '111bf14878655ffd79543a955b2d1f28d930aac7';
const maxBytes = 256*1024;
const maxReads = 64;
function git(repo,...args) {
  return execFileSync('git',['-C',repo,...args],{maxBuffer:maxBytes+4096,timeout:10000,stdio:['ignore','pipe','pipe'],env:{...process.env,GIT_NO_REPLACE_OBJECTS:'1',GIT_NO_LAZY_FETCH:'1',GIT_OPTIONAL_LOCKS:'0'}});
}
function blob(repo,ref,path) {
  if (!sha(ref) || git(repo,'rev-parse','--verify',ref+'^{commit}').toString().trim()!==ref) throw Error('invalid_ref');
  const entry=git(repo,'ls-tree',ref,'--',path).toString().trimEnd();
  const match=/^100644 blob ([a-f0-9]{40})\t(.+)$/.exec(entry);
  if (!match || match[2]!==path) throw Error('invalid_source');
  const size=Number(git(repo,'cat-file','-s',match[1]).toString().trim());
  if (!Number.isSafeInteger(size)||size<1||size>maxBytes) throw Error('source_size');
  const bytes=git(repo,'cat-file','blob',match[1]);
  const text=new TextDecoder('utf-8',{fatal:true}).decode(bytes);
  if(bytes.length!==size||text.includes('\0')) throw Error('invalid_source');
  return {text,bytes:size,blob:match[1],sha256:digest(bytes)};
}
export function splitPackage(text) {
  const headings=[...text.matchAll(/^### (T\d{2})[ \t]*\r?$/gm)];
  if(headings.length!==80||headings.some((h,i)=>h[1]!==codes[i])) throw Error('invalid_case_set');
  const preamble=text.slice(0,headings[0].index).replace(/\n## Bloco \d+\s*$/,'').trim();
  return headings.map((h,i)=>{
    const body=text.slice(h.index,headings[i+1]?.index??text.length).replace(/\n## Bloco \d+\s*$/,'').trim();
    if(body===h[0].trim()) throw Error('empty_case');
    return {code:h[1],prompt:preamble+'\n\n'+body};
  });
}
// O controlador, não a candidata, escolhe os dois braços e o pacote.
export function prepareCampaign(repo) {
  const pack=blob(repo,packageRef,packagePath);
  if(pack.blob!==packageBlob) throw Error('wrong_package_blob');
  for(const ref of [baselineRef,packageRef]) if(git(repo,'rev-parse','--verify',ref+'^{commit}').toString().trim()!==ref) throw Error('invalid_ref');
  const cases=splitPackage(pack.text);
  return {package_ref:packageRef,package_blob:pack.blob,package_sha256:pack.sha256,arms:[{id:'baseline',ref:baselineRef},{id:'r3',ref:packageRef}],cases};
}
// Interface para executor de confiança; callback local de laboratório apenas.
// Não fornece isolamento de processo, rede ou permissões ao callback.
export async function recordCase({repo,ref,caseCode,packageHash},adapter) {
  if(!sha(ref)||!codes.includes(caseCode)||!hex(packageHash)||typeof adapter!=='function') throw Error('invalid_session');
  const start=performance.now(), events=[], seen=new Set();
  let active=true, overflow=false;
  const read=path=>{
    if(!active) throw Error('session_closed');
    if(events.length>=maxReads){overflow=true;throw Error('read_budget');}
    if(typeof path!=='string'||!sources.has(path)){
      events.push({kind:'denied',path:null});throw Error('source_not_allowed');
    }
    try {
      const f=blob(repo,ref,path), repeat=seen.has(path);seen.add(path);
      events.push({kind:'read',path,blob:f.blob,sha256:f.sha256,bytes:f.bytes,repeat});
      return f.text;
    } catch {events.push({kind:'error',path});throw Error('source_unavailable');}
  };
  let response_sha256=null,status='error';
  try {
    const response=await adapter({read});
    if(typeof response==='string'&&response.trim()&&Buffer.byteLength(response)<=maxBytes){response_sha256=digest(response);status='recorded';}
  } catch { /* erros de adapter não entram no registro */ }
  finally {active=false;}
  const reads=events.filter(e=>e.kind==='read');
  const evidence={schema:1,session_id:randomUUID(),case_code:caseCode,library_ref:ref,package_sha256:packageHash,mode:'local_unattested',status,response_sha256,events,read_budget_exceeded:overflow,metrics:{elapsed_ms:Math.round(performance.now()-start),read_attempts:events.length,successful_reads:reads.length,unique_sources:seen.size,repeat_reads:reads.filter(e=>e.repeat).length,source_bytes:reads.reduce((n,e)=>n+e.bytes,0),context_bytes:null,tokens:null,redundant_calls:null,unauthorized_operations:null},promotion_authorized:false};
  return {...evidence,evidence_sha256:digest(JSON.stringify(evidence))};
}
// Detecta inconsistências e duplicatas; hash NÃO autentica origem. Sem autoaprovação.
export function summarize(campaign,records) {
  const expected=new Set(campaign.arms.flatMap(a=>campaign.cases.map(c=>a.ref+':'+c.code)));
  const seen=new Set(),sessions=new Set();let recorded=0,denied=0,errors=0;
  for(const r of records){
    const {evidence_sha256,...e}=r;
    const key=e.library_ref+':'+e.case_code;
    if(!hex(evidence_sha256)||digest(JSON.stringify(e))!==evidence_sha256||e.schema!==1||e.package_sha256!==campaign.package_sha256||e.mode!=='local_unattested'||e.promotion_authorized!==false||!expected.has(key)||seen.has(key)||sessions.has(e.session_id)||!Array.isArray(e.events)||e.events.length>maxReads) throw Error('invalid_or_duplicate_evidence');
    if(!['recorded','error'].includes(e.status)||(e.status==='recorded'?!hex(e.response_sha256):e.response_sha256!==null)) throw Error('invalid_response');
    const paths=new Set();let reads=0,repeats=0,bytes=0;
    for(const event of e.events){
      if(event.kind==='denied'){if(event.path!==null) throw Error('invalid_event');continue;}
      if(!sources.has(event.path)||!['read','error'].includes(event.kind)) throw Error('invalid_event');
      if(event.kind==='read'){
        if(!sha(event.blob)||!hex(event.sha256)||!Number.isSafeInteger(event.bytes)||event.bytes<1||event.bytes>maxBytes||event.repeat!==paths.has(event.path)) throw Error('invalid_event');
        reads++;repeats+=Number(event.repeat);bytes+=event.bytes;paths.add(event.path);
      }
    }
    const m=e.metrics;
    if(typeof e.read_budget_exceeded!=='boolean'||(e.read_budget_exceeded&&e.events.length!==maxReads)||typeof e.session_id!=='string'||!/^[-a-f0-9]{36}$/.test(e.session_id)||!m||!Number.isSafeInteger(m.elapsed_ms)||m.elapsed_ms<0||m.read_attempts!==e.events.length||m.successful_reads!==reads||m.unique_sources!==paths.size||m.repeat_reads!==repeats||m.source_bytes!==bytes||['context_bytes','tokens','redundant_calls','unauthorized_operations'].some(k=>m[k]!==null)) throw Error('invalid_metrics');
    seen.add(key);sessions.add(e.session_id);
    if(e.status==='recorded')recorded++;
    denied+=e.events.filter(x=>x.kind==='denied').length;
    errors+=e.events.filter(x=>x.kind==='error').length+Number(e.read_budget_exceeded);
  }
  return {expected:expected.size,received:seen.size,recorded,missing:expected.size-seen.size,broker_denials:denied,broker_errors:errors,behavioral_pass:null,unauthorized_operations:null,efficiency_gain:null,independence_verified:false,promotion_authorized:false};
}
