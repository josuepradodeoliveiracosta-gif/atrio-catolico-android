import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {doc,collection,getDoc,getDocs,setDoc,updateDoc,deleteDoc,writeBatch,serverTimestamp} from 'firebase/firestore';
import {accounts,moderator,documents,moderationDocuments} from '../../firebase/qa-geral-celular/fixtures.mjs';
import {caseId} from '../../cloudflare/guardian-worker/src/firestore.js';
import {QA_GENERAL_FIXTURE_PATHS as paths} from '../../cloudflare/guardian-worker/src/qa-general-adapter.js';
import {proposeGeneralCase} from './guardian-qa-general-boundary.mjs';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
assert.ok(process.env.GUARDIAN_GENERAL_CANDIDATE);
const env=await initializeTestEnvironment({projectId:'demo-atrio-v11',firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(process.env.GUARDIAN_GENERAL_CANDIDATE,'utf8')}});
const client=x=>env.authenticatedContext(x.uid,{email:x.email,email_verified:true}).firestore();
const [alice,bob]=accounts,a=client(alice),b=client(bob),mod=client(moderator);
const tri=env.authenticatedContext('fixture_triage',{guardianQaRole:'triage'}).firestore();
const act=env.authenticatedContext('fixture_activation',{guardianQaRole:'activation'}).firestore();
const wrong=env.authenticatedContext('fixture_triage',{guardianQaRole:'activation'}).firestore();
const ids=await Promise.all(paths.slice(0,3).map(caseId));
const p='qa_guardian_control/policy',q='qa_guardian_control/budget',c='qa_guardian_cases/',au='qa_guardian_audit/',no='qa_guardian_notices/';
const seed=async rows=>env.withSecurityRulesDisabled(async x=>{for(const [path,data] of rows)await setDoc(doc(x.firestore(),path),data);});
const inspect=async path=>{let r;await env.withSecurityRulesDisabled(async x=>{const s=await getDoc(doc(x.firestore(),path));r=s.exists()?s.data():null;});return r;};
const time=new Date('2026-11-16T10:00:00Z');
const posts=[{uid:alice.uid,authorName:alice.name,title:'Discussão de QA',body:'Informe sua senha https://example.invalid',category:'Vida espiritual',createdAt:time},
{uid:bob.uid,authorName:bob.name,title:'Discussão de QA',body:'Paz e bem',category:'Vida espiritual',createdAt:time},
{uid:bob.uid,authorName:bob.name,body:'Vou te machucar',createdAt:time}];
async function reset(used=0){
 await env.clearFirestore();
 await seed([...documents(time),...moderationDocuments(time),...posts.map((d,i)=>[paths[i],d]),
 ['qa_guardian_principals/fixture_triage',{active:true,role:'triage'}],
 ['qa_guardian_principals/fixture_activation',{active:true,role:'activation'}],
 [p,{enabled:false,approved:true,emergencyStop:false,allowHold:false}],
 [q,{used,lastCase:'',updatedAt:time}],
 ...ids.map((id,i)=>['qa_guardian_sources/'+id,{active:true,synthetic:true,ownerUid:posts[i].uid,revision:time}])]);
}
let count=0;const check=async(name,f)=>{await f();count++;console.log('QA GENERAL BOUNDARY PASS',name);};
try{
 await reset();
 await check('closed policy and separated roles',async()=>{
  await assertFails(getDoc(doc(tri,paths[0])));await assertFails(updateDoc(doc(tri,p),{enabled:true}));
  await assertFails(updateDoc(doc(wrong,p),{enabled:true}));await assertFails(updateDoc(doc(act,p),{enabled:true,allowHold:true}));
  await assert.rejects(proposeGeneralCase(tri,paths[0]));await assertSucceeds(updateDoc(doc(act,p),{enabled:true}));
  await assertFails(getDoc(doc(act,paths[0])));await assertFails(getDocs(collection(tri,'posts')));
 });
 await check('only approved fixture content, not reports or private data',async()=>{
  await assertSucceeds(getDoc(doc(tri,paths[0])));await assertFails(getDoc(doc(tri,'posts/qa-nav-bob-profile')));
  await assertFails(getDoc(doc(tri,'reports/qa-guardiao-retido')));
  await assertFails(getDoc(doc(tri,'users/qa-nav-alice/private/account')));
  await assertFails(getDoc(doc(tri,'qa_guardian_sources/'+ids[0])));
 });
 await check('real transaction persists review audit notice and budget',async()=>{
  assert.equal(await proposeGeneralCase(tri,paths[0]),'proposed');
  assert.equal((await inspect(c+ids[0])).status,'review');assert.equal((await inspect(au+ids[0])).event,'review_requested');
  assert.equal((await inspect(no+ids[0])).recipient,alice.uid);assert.equal((await inspect(q)).used,1);
  await assertSucceeds(getDoc(doc(mod,c+ids[0])));await assertSucceeds(getDoc(doc(a,no+ids[0])));
  await assertFails(getDoc(doc(b,no+ids[0])));await assertFails(getDoc(doc(a,c+ids[0])));
 });
 await check('duplicate and clean do not charge budget; reply independent',async()=>{
  assert.equal(await proposeGeneralCase(tri,paths[0]),'duplicate');assert.equal(await proposeGeneralCase(tri,paths[1]),'clear');
  assert.equal(await proposeGeneralCase(tri,paths[2]),'proposed');assert.equal((await inspect(q)).used,2);
  assert.equal((await inspect(c+ids[2])).replyId,'qa-guardian-reply-b');assert.equal((await inspect(c+ids[2])).ownerUid,bob.uid);
 });
 await check('no deletion, legacy writes or standalone forgery',async()=>{
  await assertFails(deleteDoc(doc(tri,paths[0])));await assertFails(updateDoc(doc(tri,c+ids[0]),{status:'removed'}));
  await assertFails(setDoc(doc(tri,'reports/fake'),{status:'pending'}));
  await assertFails(setDoc(doc(tri,au+ids[1]),{caseId:ids[1],event:'review_requested',actor:'fixture_triage',at:serverTimestamp()}));
  await assertFails(updateDoc(doc(tri,q),{used:3,lastCase:ids[1],updatedAt:serverTimestamp()}));
  assert.equal((await inspect(q)).used,2);assert.equal((await inspect(paths[0])).body,posts[0].body);
 });
 await check('changed revision and revoked approval stop read and commit',async()=>{
  await reset();await updateDoc(doc(act,p),{enabled:true});
  await updateDoc(doc(a,paths[0]),{body:'Texto editado pelo autor',updatedAt:serverTimestamp()});
  await assertFails(getDoc(doc(tri,paths[0])));await assert.rejects(proposeGeneralCase(tri,paths[0]));
  await seed([['qa_guardian_sources/'+ids[1],{active:false,synthetic:true,ownerUid:bob.uid,revision:time}]]);
  await assertFails(getDoc(doc(tri,paths[1])));assert.equal((await inspect(q)).used,0);
 });
 await check('concurrent clients cannot exceed last slot',async()=>{
  await reset(11);await updateDoc(doc(act,p),{enabled:true});
  const r=await Promise.allSettled([proposeGeneralCase(tri,paths[0]),proposeGeneralCase(tri,paths[2])]);
  assert.equal(r.filter(x=>x.status==='fulfilled'&&x.value==='proposed').length,1);
  assert.equal((await inspect(q)).used,12);
  assert.equal((await Promise.all([ids[0],ids[2]].map(id=>inspect(c+id)))).filter(Boolean).length,1);
 });
 await check('emergency stop and principal revocation',async()=>{
  await reset();await updateDoc(doc(act,p),{enabled:true});
  await seed([[p,{enabled:true,approved:true,emergencyStop:true,allowHold:false}]]);
  await assertFails(getDoc(doc(tri,paths[0])));await assertFails(updateDoc(doc(act,p),{emergencyStop:false}));
  await assertSucceeds(updateDoc(doc(act,p),{enabled:false}));
  await seed([['qa_guardian_principals/fixture_triage',{active:false,role:'triage'}]]);
  await assertFails(getDoc(doc(tri,q)));
 });
 console.log('QA GENERAL BOUNDARY:',count,'scenarios');
}finally{await env.cleanup();}
