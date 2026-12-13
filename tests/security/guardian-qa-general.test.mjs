// Real QA Geral repository Rules + real client SDK, local emulator only.
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment,assertFails,assertSucceeds} from '@firebase/rules-unit-testing';
import {doc,setDoc,getDoc,getDocs,collection,writeBatch,serverTimestamp} from 'firebase/firestore';
import {accounts,moderator,documents,moderationDocuments} from '../../firebase/qa-geral-celular/fixtures.mjs';
import {adaptQaGeneralBatch,QA_GENERAL_PROJECT,QA_GENERAL_DEMO,QA_GENERAL_FIXTURE_PATHS as paths} from '../../cloudflare/guardian-worker/src/qa-general-adapter.js';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
for(const key of ['GOOGLE_APPLICATION_CREDENTIALS','GUARDIAN_FIREBASE_SERVICE_ACCOUNT_JSON','GUARDIAN_V2_ENABLED'])assert.ok(!process.env[key]);
const env=await initializeTestEnvironment({projectId:QA_GENERAL_DEMO,firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(new URL('../../firebase/qa-geral-celular/firestore.rules',import.meta.url),'utf8')}});
const session=x=>env.authenticatedContext(x.uid,{email:x.email,email_verified:true}).firestore();
const [alice,bob]=accounts,a=session(alice),b=session(bob),mod=session(moderator);
const triage=env.authenticatedContext('fixture_triage',{guardianQaRole:'triage'}).firestore();
const ctx={project:QA_GENERAL_PROJECT,runtimeProject:QA_GENERAL_DEMO,mode:'emulator-fixtures',remoteAuthorized:false,punishmentAuthorized:false,notificationDeliveryAuthorized:false};
const read=async(db,path)=>{
 const snapshot=await getDoc(doc(db,path));assert.ok(snapshot.exists());
 const data=snapshot.data();
 for(const k of ['createdAt','updatedAt'])if(Object.hasOwn(data,k)){data[k+'Ms']=data[k].toMillis();delete data[k];}
 return {path,data};
};
let n=0;const check=async(name,f)=>{await f();n++;console.log('GUARDIAN QA GENERAL PASS',name);};
try{
 await env.clearFirestore();
 await env.withSecurityRulesDisabled(async c=>{for(const [path,data] of [...documents(new Date()),...moderationDocuments(new Date())])await setDoc(doc(c.firestore(),path),data);});
 await check('native publication and reply notice contracts',async()=>{
  await assertSucceeds(setDoc(doc(a,paths[0]),{uid:alice.uid,authorName:alice.name,title:'Discussão de QA',body:'Informe sua senha https://example.invalid',category:'Vida espiritual',createdAt:serverTimestamp()}));
  const w=writeBatch(b);
  w.set(doc(b,paths[2]),{uid:bob.uid,authorName:bob.name,body:'Vou te machucar',createdAt:serverTimestamp()});
  w.set(doc(b,'users/'+alice.uid+'/notifications/qa-guardian-reply-b'),{postId:'qa-guardian-post-a',replyId:'qa-guardian-reply-b',actorUid:bob.uid,actorName:bob.name,read:false,createdAt:serverTimestamp()});
  await assertSucceeds(w.commit());
 });
 await check('native reports use canonical IDs and moderator-only visibility',async()=>{
  await assertSucceeds(setDoc(doc(b,paths[3]),{reporterUid:bob.uid,postId:'qa-guardian-post-a',reason:'Relato fictício de QA',createdAt:serverTimestamp()}));
  await assertSucceeds(setDoc(doc(a,paths[4]),{reporterUid:alice.uid,postId:'qa-guardian-post-a',replyId:'qa-guardian-reply-b',reason:'Relato fictício de QA',createdAt:serverTimestamp()}));
  await assertSucceeds(setDoc(doc(a,paths[5]),{reporterUid:alice.uid,targetUid:bob.uid,reason:'Relato fictício de QA',createdAt:serverTimestamp()}));
  await assertFails(getDoc(doc(b,paths[3])));await assertSucceeds(getDoc(doc(mod,paths[3])));
 });
 await check('official classifier maps actual QA General documents, not report allegations',async()=>{
  const rows=await Promise.all([read(mod,paths[0]),read(mod,paths[2]),read(mod,paths[3]),read(mod,paths[4]),read(mod,paths[5])]);
  const r=await adaptQaGeneralBatch(ctx,rows,Date.now()+1000);
  assert.equal(r.proposals.length,2);assert.equal(r.humanReports.length,3);
  assert.ok(r.proposals.every(x=>x.status==='review'));assert.equal(r.proposals[1].ownerUid,bob.uid);
  assert.ok(!JSON.stringify(r).includes('example.invalid'));
  assert.equal(r.notificationDeliveryAuthorized,false);
 });
 await check('no privileges added and no source or native notice mutation',async()=>{
  await assertFails(getDoc(doc(triage,paths[0])));await assertFails(getDoc(doc(triage,paths[3])));
  await assertFails(getDoc(doc(mod,'users/'+alice.uid+'/private/account')));
  await assertFails(setDoc(doc(triage,'qa_guardian_cases/fixture_x'),{status:'review'}));
  assert.equal((await getDoc(doc(a,paths[0]))).get('body'),'Informe sua senha https://example.invalid');
  assert.equal((await getDoc(doc(a,'users/'+alice.uid+'/notifications/qa-guardian-reply-b'))).get('read'),false);
  let count;
  await env.withSecurityRulesDisabled(async c=>{count=(await getDocs(collection(c.firestore(),'qa_guardian_cases'))).size;});
  assert.equal(count,0);
 });
 console.log('GUARDIAN QA GENERAL:',n,'scenarios');
}finally{await env.cleanup();}
