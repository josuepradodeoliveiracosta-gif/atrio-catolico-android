import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {doc,collection,getDoc,getDocs,setDoc,updateDoc,deleteDoc,serverTimestamp,writeBatch} from 'firebase/firestore';
import {accounts,moderator,documents,moderationDocuments} from '../../firebase/qa-geral-celular/fixtures.mjs';
import {caseId} from '../../cloudflare/guardian-worker/src/firestore.js';
import {QA_GENERAL_FIXTURE_PATHS as paths} from '../../cloudflare/guardian-worker/src/qa-general-adapter.js';
import {proposeGeneralCase} from './guardian-qa-general-boundary.mjs';
import {runGeneralShadow} from './guardian-qa-general-shadow.mjs';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
assert.ok(process.env.GUARDIAN_GENERAL_CANDIDATE);
const env=await initializeTestEnvironment({projectId:'demo-atrio-v11',firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(process.env.GUARDIAN_GENERAL_CANDIDATE,'utf8')}});
const [alice,bob]=accounts,tri=env.authenticatedContext('fixture_triage',{guardianQaRole:'triage'}).firestore(),act=env.authenticatedContext('fixture_activation',{guardianQaRole:'activation'}).firestore(),wrong=env.authenticatedContext('fixture_triage',{guardianQaRole:'activation'}).firestore(),guest=env.unauthenticatedContext().firestore();
const a=env.authenticatedContext(alice.uid,{email:alice.email,email_verified:true}).firestore();
const ids=await Promise.all(paths.slice(0,3).map(caseId)),policy='qa_guardian_control/policy',budget='qa_guardian_control/budget';
const time=new Date('2026-11-16T10:00:00Z'),open={enabled:false,shadowEnabled:true,approved:true,emergencyStop:false,allowHold:false};
const posts=[{uid:alice.uid,authorName:alice.name,title:'Discussão de QA',body:'Informe sua senha https://example.invalid',category:'Vida espiritual',createdAt:time},{uid:bob.uid,authorName:bob.name,title:'Discussão de QA',body:'Paz e bem',category:'Vida espiritual',createdAt:time},{uid:bob.uid,authorName:bob.name,body:'Vou te machucar',createdAt:time}];
const seed=async rows=>env.withSecurityRulesDisabled(async x=>{for(const [path,data] of rows)await setDoc(doc(x.firestore(),path),data);});
const inspect=async path=>{let data;await env.withSecurityRulesDisabled(async x=>{const s=await getDoc(doc(x.firestore(),path));data=s.exists()?s.data():null;});return data;};
const reset=async()=>{await env.clearFirestore();await seed([...documents(time),...moderationDocuments(time),...posts.map((d,i)=>[paths[i],d]),['qa_guardian_principals/fixture_triage',{active:true,role:'triage'}],['qa_guardian_principals/fixture_activation',{active:true,role:'activation'}],[policy,open],[budget,{used:0,lastCase:'',updatedAt:time}],...ids.map((id,i)=>['qa_guardian_sources/'+id,{active:true,synthetic:true,ownerUid:posts[i].uid,revision:time}])]);};
let n=0;const check=async(name,fn)=>{await fn();n++;console.log('QA GENERAL SHADOW PASS',name);};
try{
 await reset();
 await check('three approved fixtures aggregate, no raw content',async()=>{
  const r=await runGeneralShadow(tri);
  assert.deepEqual(r,{status:'shadow_read_only_demo',documents:3,clear:1,review:2,remoteAuthorized:false,punishmentAuthorized:false,notificationDeliveryAuthorized:false,writes:0});
  assert.ok(!JSON.stringify(r).includes('example.invalid'));
 });
 await check('shadow cannot write or enable triage',async()=>{
  await assert.rejects(proposeGeneralCase(tri,paths[0]));
  await assertFails(updateDoc(doc(act,policy),{enabled:true}));
  await assertFails(updateDoc(doc(act,policy),{shadowEnabled:false}));
  await assertFails(getDoc(doc(tri,budget)));
  await assertFails(getDoc(doc(tri,'qa_guardian_cases/'+ids[0])));
  const w=writeBatch(tri);
  w.set(doc(tri,'qa_guardian_cases/'+ids[0]),{ownerUid:alice.uid,postId:'qa-guardian-post-a',replyId:'',sourceRevision:time,status:'review',ruleCode:'possible_phishing',createdAt:serverTimestamp()});
  w.set(doc(tri,'qa_guardian_audit/'+ids[0]),{caseId:ids[0],event:'review_requested',actor:'fixture_triage',at:serverTimestamp()});
  w.set(doc(tri,'qa_guardian_notices/'+ids[0]),{caseId:ids[0],recipient:alice.uid,event:'review_requested',at:serverTimestamp()});
  w.update(doc(tri,budget),{used:1,lastCase:ids[0],updatedAt:serverTimestamp()});
  await assertFails(w.commit());
  await assertFails(deleteDoc(doc(tri,paths[0])));
  assert.equal((await inspect(budget)).used,0);
  for(const name of ['cases','audit','notices'])assert.equal(await inspect('qa_guardian_'+name+'/'+ids[0]),null);
 });
 await check('private paths, lists and wrong identities denied',async()=>{
  for(const db of [act,wrong,guest,a])await assert.rejects(runGeneralShadow(db));
  await assertFails(getDocs(collection(tri,'posts')));
  for(const path of ['posts/qa-nav-bob-profile','reports/qa-guardiao-retido','users/qa-nav-alice/private/account','chats/unknown','qa_guardian_sources/'+ids[0]])await assertFails(getDoc(doc(tri,path)));
 });
 await check('changed revision or missing source stops entire cycle',async()=>{
  await updateDoc(doc(a,paths[0]),{body:'Texto editado pelo autor',updatedAt:serverTimestamp()});
  await assert.rejects(runGeneralShadow(tri));
  await reset();await seed([['qa_guardian_sources/'+ids[1],{active:false,synthetic:true,ownerUid:bob.uid,revision:time}]]);
  await assert.rejects(runGeneralShadow(tri));
 });
 await check('policy combinations and emergency stop fail closed',async()=>{
  for(const delta of [{shadowEnabled:false},{enabled:true},{approved:false},{emergencyStop:true},{allowHold:true}]){
    await seed([[policy,{...open,...delta}]]);
    await assert.rejects(runGeneralShadow(tri));
    if(delta.enabled===true)await assertFails(getDoc(doc(tri,paths[0])));
  }
 });
 await check('revocation stops all shadow reads; no writes remain',async()=>{
  await reset();await seed([['qa_guardian_principals/fixture_triage',{active:false,role:'triage'}]]);
  await assert.rejects(runGeneralShadow(tri));
  assert.equal((await inspect(budget)).used,0);
  for(const id of ids)for(const name of ['cases','audit','notices'])assert.equal(await inspect('qa_guardian_'+name+'/'+id),null);
 });
 await check('retired forum never readable by Guardian',async()=>{
  await reset();await seed([['app_config/community_feed',{forumRetired:true}]]);
  await assert.rejects(runGeneralShadow(tri));
  await assertFails(getDoc(doc(tri,paths[0])));
 });
 console.log('QA GENERAL SHADOW:',n,'scenarios');
}finally{await env.cleanup();}
