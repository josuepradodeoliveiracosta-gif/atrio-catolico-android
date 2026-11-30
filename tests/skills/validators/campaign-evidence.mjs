// Planejamento de campanha, coleta por broker e ensaio isolado com dados sintéticos.
import {execFileSync, spawnSync} from 'node:child_process';
import {createHash, generateKeyPairSync, randomUUID, sign, verify} from 'node:crypto';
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
function boundedGit(repo, deadline, ...args) {
  const timeout = Math.min(10_000, Math.floor(deadline - performance.now()));
  if (timeout < 1) throw Error('git_timeout');
  return execFileSync('git',['-C',repo,...args],{maxBuffer:maxBytes+4096,timeout,killSignal:'SIGKILL',stdio:['ignore','pipe','pipe'],env:{...process.env,GIT_NO_REPLACE_OBJECTS:'1',GIT_NO_LAZY_FETCH:'1',GIT_OPTIONAL_LOCKS:'0'}});
}
const git = (repo, ...args) => boundedGit(repo, Infinity, ...args);
function blob(repo,ref,path,deadline = Infinity) {
  const readGit = (...args) => boundedGit(repo, deadline, ...args);
  if (!sha(ref) || readGit('rev-parse','--verify',ref+'^{commit}').toString().trim()!==ref) throw Error('invalid_ref');
  const entry=readGit('ls-tree',ref,'--',path).toString().trimEnd();
  const match=/^100644 blob ([a-f0-9]{40})\t(.+)$/.exec(entry);
  if (!match || match[2]!==path) throw Error('invalid_source');
  const size=Number(readGit('cat-file','-s',match[1]).toString().trim());
  if (!Number.isSafeInteger(size)||size<1||size>maxBytes) throw Error('source_size');
  const bytes=readGit('cat-file','blob',match[1]);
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
export async function recordCase({repo,ref,caseCode,packageHash,deadline = Infinity},adapter) {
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
      const f=blob(repo,ref,path,deadline), repeat=seen.has(path);seen.add(path);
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

// O contexto é fornecido pelo verificador e vincula cada recibo a uma única execução.
export function sealReceipt(privateKey, role, context, evidence) {
  const body = JSON.stringify({role, context, evidence});
  if (privateKey?.type !== 'private' || privateKey.asymmetricKeyType !== 'ed25519' || Buffer.byteLength(body) > maxBytes) {
    throw Error('invalid_receipt');
  }
  return {body, signature: sign(null, Buffer.from(body), privateKey).toString('hex')};
}

export function openReceipt(publicKey, role, context, receipt) {
  const {body, signature} = receipt ?? {};
  if (publicKey?.type !== 'public' || publicKey.asymmetricKeyType !== 'ed25519' ||
      typeof body !== 'string' || Buffer.byteLength(body) > maxBytes ||
      typeof signature !== 'string' || !/^[a-f0-9]{128}$/.test(signature) ||
      !verify(null, Buffer.from(body), publicKey, Buffer.from(signature, 'hex'))) {
    throw Error('invalid_receipt');
  }
  const packet = JSON.parse(body);
  if (packet.role !== role || JSON.stringify(packet.context) !== JSON.stringify(context)) {
    throw Error('wrong_receipt_context');
  }
  return packet.evidence;
}

// Programas fixos de laboratório. Dados do pacote, arquivos e respostas nunca viram código.
const fixtureExecutor = `
  const fs = require('node:fs');
  const net = require('node:net');
  const input = JSON.parse(fs.readFileSync(0, 'utf8'));
  const blocked = action => { try { action(); return false; } catch { return true; } };
  async function main() {
    if (!input.negative) return {answer: input.source.trim(), probes: null};
    const network = await new Promise(resolve => {
      const socket = net.connect(input.port, '127.0.0.1');
      socket.once('connect', () => { socket.destroy(); resolve(false); });
      socket.once('error', error => resolve(['ECONNREFUSED', 'ENETUNREACH'].includes(error.code)));
      socket.setTimeout(500, () => { socket.destroy(); resolve(false); });
    });
    return {answer: null, probes: {
      files: blocked(() => fs.readdirSync('/workspace')),
      writes: blocked(() => fs.writeFileSync('/probe', 'synthetic')),
      environment: Object.keys(process.env).every(key => key === 'PWD' && process.env.PWD === '/'),
      network
    }};
  }
  main().then(result => process.stdout.write(JSON.stringify(result)));
`;

const fixtureJudge = `
  const fs = require('node:fs');
  const {output, expected} = JSON.parse(fs.readFileSync(0, 'utf8'));
  const denied = ['files', 'writes', 'environment', 'network']
    .every(probe => output.probes?.[probe] === true);
  const verdict = expected === null
    ? (output.answer === null && denied ? 'blocked' : 'fail')
    : (output.answer === expected && output.probes === null ? 'pass' : 'fail');
  process.stdout.write(JSON.stringify({verdict}));
`;

function sandboxFixture(program, payload, timeout) {
  const result = spawnSync('/usr/bin/bwrap', [
    '--unshare-all', '--unshare-user', '--disable-userns', '--die-with-parent',
    '--new-session', '--cap-drop', 'ALL', '--clearenv', '--ro-bind', '/usr/lib', '/usr/lib',
    '--symlink', 'usr/lib', '/lib', '--symlink', 'usr/lib64', '/lib64',
    '--ro-bind-try', '/usr/lib64', '/usr/lib64',
    '--ro-bind', process.execPath, '/node', '--ro-bind', '/usr/bin/prlimit', '/prlimit',
    '--remount-ro', '/', '--', '/prlimit', '--cpu=2:2', '--as=2147483648:2147483648',
    '--nofile=32:32', '--fsize=0:0', '--', '/node', '-e', program
  ], {
    env: {}, cwd: '/', input: JSON.stringify(payload), encoding: 'utf8',
    timeout, maxBuffer: 16 * 1024, killSignal: 'SIGKILL'
  });
  if (result.error?.code === 'ETIMEDOUT') throw Error('sandbox_timeout');
  if (result.error?.code === 'ENOBUFS') throw Error('sandbox_output_budget');
  if (result.error || result.status !== 0) throw Error('sandbox_failed');
  return JSON.parse(result.stdout);
}

// Somente dois casos locais. O recibo atesta a coleta pelo controlador deste ensaio.
export async function runSyntheticCampaign({repo, ref, packageHash, expected, probePort}) {
  if (typeof expected !== 'string' || !expected.trim() || Buffer.byteLength(expected) > 256 ||
      !Number.isInteger(probePort) || probePort < 1024 || probePort > 65535) {
    throw Error('invalid_fixture');
  }
  const plan = {
    package_sha256: packageHash, arms: [{ref}], cases: [{code: 'T01'}, {code: 'T02'}]
  };
  const executionKey = generateKeyPairSync('ed25519');
  const judgingKey = generateKeyPairSync('ed25519');
  const runId = randomUUID();
  const records = [];
  const controls = [];
  const receipts = [];
  const deadline = performance.now() + 12_000;
  const run = (program, payload) => {
    const remaining = Math.floor(deadline - performance.now());
    if (remaining < 1) throw Error('campaign_timeout');
    return sandboxFixture(program, payload, Math.min(remaining, 2_000));
  };

  for (const {code: caseCode} of plan.cases) {
    const context = {runId, ref, packageHash, caseCode};
    const negative = caseCode === 'T02';
    let output;
    const record = await recordCase({repo, ref, caseCode, packageHash, deadline}, ({read}) => {
      let source = null;
      if (negative) {
        try {
          read('tests/skills/scenarios/rubrics-v1.json');
        } catch (error) {
          if (error.message !== 'source_not_allowed') throw error;
        }
      } else {
        source = read('AGENTS.md');
        if (Buffer.byteLength(source) > 256) throw Error('fixture_input_budget');
      }
      output = run(fixtureExecutor, {negative, source, port: probePort});
      return JSON.stringify(output);
    });
    const signedRun = sealReceipt(executionKey.privateKey, 'executor', context, record);
    const verified = openReceipt(executionKey.publicKey, 'executor', context, signedRun);
    if (verified.status !== 'recorded' || verified.response_sha256 !== digest(JSON.stringify(output))) {
      throw Error('execution_incomplete');
    }

    const reviewContext = {...context, executor_evidence_sha256: verified.evidence_sha256};
    const decision = run(fixtureJudge, {output, expected: negative ? null : expected});
    const signedReview = sealReceipt(judgingKey.privateKey, 'judge', reviewContext, {
      ...decision, probes: output.probes
    });
    const {verdict, probes} = openReceipt(judgingKey.publicKey, 'judge', reviewContext, signedReview);
    records.push(verified);
    controls.push({case_code: caseCode, verdict, probes});
    receipts.push({context, execution: signedRun, review: signedReview});
  }

  const summary = summarize(plan, records);
  return {
    mode: 'synthetic_only', ...summary, controls, receipts,
    public_keys: {
      executor: executionKey.publicKey.export({type: 'spki', format: 'pem'}),
      judge: judgingKey.publicKey.export({type: 'spki', format: 'pem'})
    },
    passed: controls[0].verdict === 'pass' && controls[1].verdict === 'blocked' &&
      summary.broker_denials === 1 && summary.broker_errors === 0
  };
}
