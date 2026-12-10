import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {randomBytes} from 'node:crypto';
import {FieldPath, Firestore, Timestamp} from '@google-cloud/firestore';
import {assertFails, assertSucceeds, initializeTestEnvironment} from '@firebase/rules-unit-testing';
import {Bytes, collection, deleteField, doc, getDocFromServer, getDocsFromServer, query,
  serverTimestamp, setDoc, updateDoc, where, writeBatch} from 'firebase/firestore';
import {createCommunityTimelineHandler, createCommunityTimelineStore} from '../../firebase/qa-general/feed-community-timeline.mjs';
import {renderCommunityTimelineRules} from '../../firebase/qa-general/render-community-timeline.mjs';

assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8089');
const projectId = 'demo-atrio-v11';
const source = readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8');
const env = await initializeTestEnvironment({projectId, firestore:{host:'127.0.0.1',port:8089,
  rules:renderCommunityTimelineRules(source, {pilotOnly:process.env.ATRIO_TIMELINE_SCOPED === '1'})}});
const admin = new Firestore({projectId});
const alice = env.authenticatedContext('alice', {email_verified:true}).firestore();
const bob = env.authenticatedContext('bob', {email_verified:true}).firestore();
const guest = env.unauthenticatedContext().firestore();
const outside = env.authenticatedContext('outside', {email_verified:true}).firestore();
const path = id => 'feed_posts/' + id;
const read = (db, ref) => getDocFromServer(doc(db, ref));
const post = additions => ({authorUid:'alice', destination:'timeline', format:'post', body:'Conteúdo sintético',
  published:true, createdAt:serverTimestamp(), ...additions});
const cfg = admin.doc('app_config/community_feed');
const page = (db, byAuthor) => getDocsFromServer(query(collection(db,'feed_posts'), where('destination','==','timeline'),
  where('format','==','post'), where('published','==',true), where('audience','==','community'),
  ...(byAuthor ? [where('authorUid','==','alice')] : [])));

const handler = createCommunityTimelineHandler({enabled:true, verifyIdToken:async token => {
  if (!['alice', 'bob'].includes(token)) throw Error('invalid');
  return {uid:token, email_verified:true};
}, authorizedPage:createCommunityTimelineStore(admin,{FieldPath,Timestamp}), cursorKey:randomBytes(32)});
const request=(who,cursor)=>handler(new Request('http://127.0.0.1/v1/feed/community-timeline'+
  (cursor ? '?cursor='+cursor : ''), {headers:who ? {authorization:'Bearer '+who} : {}}));

try {
  await cfg.set({enabled:true});
  await assertSucceeds(setDoc(doc(alice,path('legacy')),post()));
  await assertFails(setDoc(doc(alice,path('off')),post({audience:'community'})));
  await assertFails(read(bob,path('legacy')));
  assert.equal((await request('bob')).status,403);

  await cfg.set({enabled:true,communityTimelineEnabled:true,depthEnabled:true,
    communityTimelinePilotMembers:['alice','bob'],
    communityTimelinePilotUntil:Timestamp.fromMillis(Date.now()+600000)});
  if (process.env.ATRIO_TIMELINE_SCOPED === '1')
    await assertFails(setDoc(doc(outside,path('outside')),post({authorUid:'outside',audience:'community'})));
  await assertFails(setDoc(doc(alice,path('question')),post({audience:'community',format:'question',title:'Pergunta'})));
  const open = path('visible');
  const batch = writeBatch(alice);
  batch.set(doc(alice,open),post({audience:'community',hasImage:true,depthRevision:'visible-v1',depthMinutes:1}));
  batch.set(doc(alice,open+'/media/image'),{contentType:'image/jpeg',bytes:Bytes.fromUint8Array(new Uint8Array([255,216,255,217]))});
  batch.set(doc(alice,open+'/extensions/depth'),{revision:'visible-v1',title:'Reflexão',body:'Texto complementar.',minutes:1});
  await assertSucceeds(batch.commit());
  await assertSucceeds(read(bob,open));
  await assertSucceeds(read(bob,open+'/media/image'));
  await assertSucceeds(read(bob,open+'/extensions/depth'));
  await assertFails(read(guest,open));
  if (process.env.ATRIO_TIMELINE_SCOPED === '1') await assertFails(read(outside,open));
  await assertFails(read(bob,path('legacy')));
  await assertFails(page(bob,false));
  assert.deepEqual((await assertSucceeds(page(bob,true))).docs.map(x=>x.id),['visible']);
  assert.deepEqual((await (await request('bob')).json()).ids,['visible']);
  assert.equal((await request(undefined)).status,403);

  await assertSucceeds(setDoc(doc(bob,open+'/comments/example'),{authorUid:'bob',parentId:'',body:'Comentário sintético',createdAt:serverTimestamp()}));
  const action=doc(bob,'feed_post_actions/bob/items/visible');
  await assertSucceeds(setDoc(action,{saved:true,liked:true,updatedAt:serverTimestamp()}));
  await assertSucceeds(updateDoc(action,{liked:false,updatedAt:serverTimestamp()}));
  await assertFails(updateDoc(doc(bob,open),{audience:deleteField()}));
  for (const [a,b] of [['alice','bob'],['bob','alice']]) {
    const block=admin.doc('users/'+a+'/blockedMembers/'+b);
    await block.set({createdAt:Timestamp.now()});
    assert.deepEqual((await (await request('bob')).json()).ids,[]);
    await assertFails(read(bob,open)); await assertFails(page(bob,true));
    await assertFails(read(bob,open+'/comments/example'));
    await assertFails(read(bob,open+'/media/image'));
    await assertFails(read(bob,open+'/extensions/depth'));
    await assertFails(updateDoc(action,{liked:true,updatedAt:serverTimestamp()}));
    await block.delete();
  }

  await assertSucceeds(updateDoc(doc(alice,open),{audience:deleteField()}));
  await assertFails(read(bob,open));
  assert.deepEqual((await (await request('bob')).json()).ids,[]);
  assert.equal((await admin.doc('feed_post_actions/bob/items/visible').get()).get('saved'),true);

  const seed = admin.batch();
  for (let i=0;i<25;i++) seed.set(admin.doc(path('page-'+String(i).padStart(2,'0'))),{
    authorUid:'alice',destination:'timeline',format:'post',audience:'community',published:true,
    body:'não pode sair no índice',createdAt:new Timestamp(1700000000,0)});
  await seed.commit();
  const first=(await (await request('bob')).json());
  assert.equal(first.ids.length,20);
  assert.deepEqual(Object.keys(first).sort(),['cursor','ids']);
  assert.equal((await request('alice',first.cursor)).status,400);
  assert.equal((await request('bob','invalid')).status,400);
  const second=await (await request('bob',first.cursor)).json();
  assert.equal(second.ids.length,5);
  assert.deepEqual(first.ids.concat(second.ids),
    Array.from({length:25},(_,i)=>'page-'+String(i).padStart(2,'0')));
  if (process.env.ATRIO_TIMELINE_SCOPED === '1') {
    await cfg.update({communityTimelinePilotUntil:Timestamp.fromMillis(Date.now()-600000)});
    await assertFails(read(bob,path('page-00')));
  }
  await cfg.set({enabled:true,communityTimelineEnabled:false});
  assert.equal((await request('bob')).status,403);
  await assertFails(read(bob,path('page-00')));
  assert.equal((await admin.doc(path('page-00')).get()).get('published'),true);
  console.log('Linha do tempo: lista, bloqueio bilateral, pertencimento, revogação, reconexão por cursor e rollback validados no emulador.');
} finally {
  await admin.terminate();
  await env.clearFirestore();
  await env.cleanup();
}
