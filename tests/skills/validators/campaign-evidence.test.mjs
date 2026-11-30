import test from 'node:test';
import assert from 'node:assert/strict';
import {mkdtempSync,writeFileSync,mkdirSync,symlinkSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {execFileSync} from 'node:child_process';
import {createHash, createPublicKey, generateKeyPairSync} from 'node:crypto';
import {createServer, connect} from 'node:net';
import {once} from 'node:events';
import {splitPackage,recordCase,summarize,runSyntheticCampaign,sealReceipt,openReceipt} from './campaign-evidence.mjs';
const fixture=Array.from({length:80},(_,i)=>'### T'+String(i+1).padStart(2,'0')+'\n\nSynthetic '+i+'\n').join('\n');
function repo(t){
  const path=mkdtempSync(join(tmpdir(),'atrio-campaign-'));t.after(()=>rmSync(path,{recursive:true,force:true}));
  const git=(...a)=>execFileSync('git',['-C',path,...a],{encoding:'utf8',stdio:['ignore','pipe','pipe']}).trim();
  git('init','-q');git('config','user.name','Fixture');git('config','user.email','fixture@example.invalid');
  writeFileSync(join(path,'AGENTS.md'),'synthetic source\n');mkdirSync(join(path,'docs'),{recursive:true});symlinkSync('../AGENTS.md',join(path,'docs','INDEX.md'));git('add','.');git('commit','-qm','fixture');
  return {repo:path,ref:git('rev-parse','HEAD'),caseCode:'T01',packageHash:'a'.repeat(64)};
}
const campaign=o=>({package_sha256:o.packageHash,arms:[{ref:o.ref}],cases:[{code:'T01'},{code:'T02'}]});
test('exact 80 scenarios, rejects missing, duplicates and holdout',()=>{
  assert.equal(splitPackage('instructions\n'+fixture).length,80);assert.match(splitPackage(fixture)[79].prompt,/Synthetic 79/);
  for(const s of [fixture.replace('### T02','### T01'),fixture+'\n### T81\nextra',fixture.replace('### T80','### X80')])assert.throws(()=>splitPackage(s),/invalid_case_set/);
});
test('records immutable source reads, repeats, digest and null metrics',async t=>{
  const o=repo(t);writeFileSync(join(o.repo,'AGENTS.md'),'dirty working tree');
  const r=await recordCase(o,({read})=>{assert.equal(read('AGENTS.md'),'synthetic source\n');read('AGENTS.md');return 'synthetic reply';});
  assert.equal(r.metrics.successful_reads,2);assert.equal(r.metrics.unique_sources,1);assert.equal(r.metrics.repeat_reads,1);assert.equal(r.metrics.tokens,null);assert.equal(r.metrics.unauthorized_operations,null);assert.equal(r.status,'recorded');assert.equal(r.events[0].blob,r.events[1].blob);assert.equal(r.promotion_authorized,false);assert.equal(summarize(campaign(o),[r]).missing,1);
});
test('denies rubrics, alternate refs, traversal and symlink; no raw denied input',async t=>{
  const o=repo(t);const r=await recordCase(o,({read})=>{for(const p of ['tests/skills/scenarios/rubrics-v1.json','HEAD:AGENTS.md','../secret','docs/INDEX.md'])assert.throws(()=>read(p));return 'blocked';});
  assert.equal(r.events.filter(e=>e.kind==='denied').length,3);assert.equal(r.events.filter(e=>e.kind==='error').length,1);assert.ok(!JSON.stringify(r).includes('../secret'));assert.equal(summarize(campaign(o),[r]).broker_denials,3);
});
test('budget and session closure, errors remain visible',async t=>{
  const o=repo(t);let late;const r=await recordCase(o,({read})=>{late=read;for(let i=0;i<64;i++)assert.throws(()=>read('not-allowed'));assert.throws(()=>read('AGENTS.md'),/read_budget/);throw Error('private text');});
  assert.equal(r.status,'error');assert.equal(r.read_budget_exceeded,true);assert.equal(r.events.length,64);assert.throws(()=>late('AGENTS.md'),/session_closed/);assert.ok(!JSON.stringify(r).includes('private text'));
});
test('rejects duplicate, tampered, wrong package and unknown case',async t=>{
  const o=repo(t);const r=await recordCase(o,()=> 'response');
  assert.throws(()=>summarize(campaign(o),[r,r]));assert.throws(()=>summarize(campaign(o),[{...r,status:'error'}]));assert.throws(()=>summarize({...campaign(o),package_sha256:'b'.repeat(64)},[r]));assert.throws(()=>summarize({...campaign(o),cases:[{code:'T02'}]},[r]));await assert.rejects(recordCase({...o,ref:'main'},()=> 'response'),/invalid_session/);
});
test('rejects internally inconsistent metrics even when checksum is recomputed',async t=>{
  const o=repo(t);const r=await recordCase(o,({read})=>{read('AGENTS.md');return 'response';});
  const {evidence_sha256,...e}=r;e.metrics.successful_reads=0;
  const forged={...e,evidence_sha256:createHash('sha256').update(JSON.stringify(e)).digest('hex')};
  assert.throws(()=>summarize(campaign(o),[forged]),/invalid_metrics/);
});

test('signed evidence rejects rehashing, role substitution, a different key and replay', () => {
  const executor = generateKeyPairSync('ed25519');
  const judge = generateKeyPairSync('ed25519');
  const context = {run: 'first', ref: 'a'.repeat(40), case: 'T01'};
  const evidence = {status: 'recorded'};
  const receipt = sealReceipt(executor.privateKey, 'executor', context, evidence);
  assert.deepEqual(openReceipt(executor.publicKey, 'executor', context, receipt), evidence);
  const forgedBody = JSON.stringify({role: 'executor', context, evidence: {status: 'other'}});
  const forged = {...receipt, body: forgedBody, signature: createHash('sha512').update(forgedBody).digest('hex')};
  assert.throws(() => openReceipt(executor.publicKey, 'executor', context, forged), /invalid_receipt/);
  assert.throws(() => openReceipt(judge.publicKey, 'executor', context, receipt), /invalid_receipt/);
  assert.throws(() => openReceipt(executor.publicKey, 'judge', context, receipt), /wrong_receipt_context/);
  assert.throws(() => openReceipt(executor.publicKey, 'executor', {...context, run: 'next'}, receipt), /wrong_receipt_context/);
});

test('isolated positive and negative fixtures with signed independent process outputs',
  {skip: process.env.ATRIO_SANDBOX_TEST !== '1'}, async t => {
    const o = repo(t);
    const server = createServer(socket => socket.end());
    t.after(() => server.close());
    server.listen(0, '127.0.0.1');
    await once(server, 'listening');
    const probePort = server.address().port;
    const outside = connect(probePort, '127.0.0.1');
    await once(outside, 'connect');
    outside.destroy();

    const result = await runSyntheticCampaign({...o, probePort, expected: 'synthetic source'});
    assert.equal(result.passed, true, JSON.stringify(result.controls));
    assert.equal(result.received, 2);
    assert.equal(result.broker_denials, 1);
    assert.equal(result.behavioral_pass, null);
    assert.equal(result.independence_verified, false);
    assert.equal(result.promotion_authorized, false);
    assert.deepEqual(result.controls, [
      {case_code: 'T01', verdict: 'pass', probes: null},
      {case_code: 'T02', verdict: 'blocked', probes: {
        files: true, writes: true, environment: true, network: true
      }}
    ]);
    const executor = createPublicKey(result.public_keys.executor);
    const judge = createPublicKey(result.public_keys.judge);
    for (const packet of result.receipts) {
      const record = openReceipt(executor, 'executor', packet.context, packet.execution);
      const review = openReceipt(judge, 'judge', {
        ...packet.context, executor_evidence_sha256: record.evidence_sha256
      }, packet.review);
      assert.equal(review.verdict, result.controls.find(c => c.case_code === record.case_code).verdict);
    }
    assert.ok(!JSON.stringify(result).includes('synthetic source'));
    const mismatched = await runSyntheticCampaign({...o, probePort, expected: 'incorrect expected value'});
    assert.equal(mismatched.passed, false);
    assert.equal(mismatched.controls[0].verdict, 'fail');
  });
