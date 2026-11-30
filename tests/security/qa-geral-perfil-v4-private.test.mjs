// Only local Firestore Emulator. Tests on the private release and candidate.
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment, assertFails, assertSucceeds} from '@firebase/rules-unit-testing';
import {collection, doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, deleteField, serverTimestamp, Timestamp, writeBatch} from 'firebase/firestore';

assert.equal(process.env.FIRESTORE_EMULATOR_HOST, '127.0.0.1:8089');
const source = process.env.ATRIO_QA_RULES_FILE;
const mode = process.env.ATRIO_QA_RULES_MODE;
assert.ok(source && ['baseline','candidate'].includes(mode));
const env = await initializeTestEnvironment({projectId:'demo-atrio-v11',
  firestore:{host:'127.0.0.1',port:8089,rules:readFileSync(source,'utf8')}});
const user = (uid,email,verified=true) => env.authenticatedContext(uid,{email,email_verified:verified}).firestore();
const a='qa-nav-alice', b='qa-nav-bob';
const alice=user(a,'alice.navegacao@qa.invalid'), bob=user(b,'bob.navegacao@qa.invalid');
const moderator=user('qa-nav-moderador','moderador.navegacao@qa.invalid');
const outsiders=[bob,moderator,user(a,'bob.navegacao@qa.invalid'),
  user('qa-externo','alice.navegacao@qa.invalid'),user(a,'alice.navegacao@qa.invalid',false),
  env.unauthenticatedContext().firestore()];
const privatePath='profiles/'+a, prefsPath='users/'+a+'/private/preferences';
const v3='users/'+a+'/private/profile_v3', pub='public_profiles/'+a;
const links=pub+'/interest_discussions/current', post='posts/qa-v4-link';
const joinedAt=Timestamp.fromMillis(1000);
const identity={displayName:'Alice QA',bio:'Bio fictícia',createdAt:joinedAt};
const projection={displayName:identity.displayName,bio:identity.bio,joinedAt};
const prefs={interests:['Oração','Formação'],participation:'',city:'',parish:'',
  consentVersion:'cadastro-v2-2026-11',consentAt:serverTimestamp(),updatedAt:serverTimestamp()};
const details={saint:'Santa Teresinha',devotionPhrase:'Amor',ageBand:'25–34',maritalStatus:'Casado(a)',
  visibleFields:['saint','ageBand'],publicInterests:['Oração'],consentVersion:'perfil-v3-2026-11',
  consentAt:serverTimestamp(),updatedAt:serverTimestamp()};
const read = async (db,path) => (await assertSucceeds(getDoc(doc(db,path)))).data();
const adminWrite=async(path,data)=>env.withSecurityRulesDisabled(ctx=>setDoc(doc(ctx.firestore(),path),data));
try {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    await Promise.all([
      setDoc(doc(db,privatePath),identity),
      setDoc(doc(db,'profiles/'+b),{displayName:'Bob QA',createdAt:joinedAt}),
      setDoc(doc(db,'admins/qa-nav-moderador'),{enabled:true}),
      setDoc(doc(db,post),{uid:b,authorName:'Bob QA',title:'Discussão fictícia',body:'Texto de teste',category:'Vida espiritual',createdAt:joinedAt}),
      setDoc(doc(db,'app_config/community_feed'),{enabled:false,forumRetired:false})
    ]);
  });
  assert.deepEqual(await read(alice,privatePath),identity);
  for(const db of outsiders) await assertFails(getDoc(doc(db,privatePath)));
  // Existing name/bio projection and admin/role boundaries remain unchanged.
  await assertSucceeds(setDoc(doc(alice,pub),{...projection,updatedAt:serverTimestamp()}));
  assert.equal((await read(bob,pub)).bio,identity.bio);
  assert.equal((await read(moderator,pub)).bio,identity.bio);
  for(const db of outsiders) {
    await assertFails(updateDoc(doc(db,pub),{bio:'Alteração indevida',updatedAt:serverTimestamp()}));
    await assertFails(getDocs(collection(db,'public_profiles')));
  }
  await assertFails(setDoc(doc(alice,'admins/'+a),{enabled:true}));
  await assertFails(setDoc(doc(alice,'users/'+a+'/chatAgeEligibility/current'),{status:'eligible',minimumAge:18}));
  if(mode==='baseline') {
    await assertFails(getDoc(doc(alice,prefsPath)));
    await assertFails(getDoc(doc(alice,v3)));
    await assertFails(setDoc(doc(alice,prefsPath),prefs));
    await assertFails(setDoc(doc(alice,v3),details));
    await assertFails(updateDoc(doc(alice,pub),{saint:details.saint,updatedAt:serverTimestamp()}));
    console.log('PASS_BASELINE_DENIES_V4');
  } else {
    await assertSucceeds(setDoc(doc(alice,prefsPath),prefs));
    const publish=writeBatch(alice);
    publish.set(doc(alice,v3),details);
    publish.set(doc(alice,pub),{...projection,saint:details.saint,devotionPhrase:details.devotionPhrase,
      ageBand:details.ageBand,interests:details.publicInterests,updatedAt:serverTimestamp()});
    await assertSucceeds(publish.commit());
    const visible=await read(bob,pub);
    assert.equal(visible.saint,details.saint);
    assert.equal(visible.ageBand,details.ageBand);
    assert.equal(visible.maritalStatus,undefined);
    assert.deepEqual(visible.interests,['Oração']);
    const prefsBefore=await read(alice,prefsPath);
    for(const db of outsiders) {
      for(const path of [prefsPath,v3,links]) await assertFails(getDoc(doc(db,path)));
      await assertFails(setDoc(doc(db,v3),details));
      await assertFails(deleteDoc(doc(db,v3)));
      await assertFails(updateDoc(doc(db,pub),{saint:'Fraude',updatedAt:serverTimestamp()}));
    }
    for(const db of outsiders.slice(2)) await assertFails(getDoc(doc(db,pub)));
    await assertFails(updateDoc(doc(alice,v3),{dateOfBirth:'1994-02-03',consentAt:serverTimestamp(),updatedAt:serverTimestamp()}));
    await assertFails(updateDoc(doc(alice,v3),{visibleFields:[],consentAt:serverTimestamp(),updatedAt:serverTimestamp()}));
    await assertFails(updateDoc(doc(alice,pub),{maritalStatus:'Casado(a)',updatedAt:serverTimestamp()}));
    await assertFails(deleteDoc(doc(alice,v3)));
    const linkBatch=()=> {
      const tx=writeBatch(alice);
      tx.set(doc(alice,v3),{...details,interestDetails:{oracao:{question:'Como rezar?',postId:'qa-v4-link'}}});
      tx.set(doc(alice,pub),{...projection,saint:details.saint,devotionPhrase:details.devotionPhrase,
        ageBand:details.ageBand,interests:details.publicInterests,interestQuestions:{oracao:'Como rezar?'},updatedAt:serverTimestamp()});
      tx.set(doc(alice,links),{postIds:{oracao:'qa-v4-link'}});
      return tx;
    };
    await adminWrite('app_config/community_feed',{enabled:true,forumRetired:true});
    await assertFails(linkBatch().commit());
    await adminWrite('app_config/community_feed',{enabled:false,forumRetired:false});
    await assertSucceeds(linkBatch().commit());
    assert.equal((await read(alice,links)).postIds.oracao,'qa-v4-link');
    await assertFails(getDoc(doc(bob,links)));
    await assertFails(deleteDoc(doc(alice,pub)));
    const withdrawal=writeBatch(alice);
    withdrawal.delete(doc(alice,v3));
    withdrawal.delete(doc(alice,links));
    withdrawal.update(doc(alice,pub),{saint:deleteField(),devotionPhrase:deleteField(),ageBand:deleteField(),
      maritalStatus:deleteField(),interests:deleteField(),interestQuestions:deleteField(),updatedAt:serverTimestamp()});
    await assertSucceeds(withdrawal.commit());
    assert.equal((await assertSucceeds(getDoc(doc(alice,v3)))).exists(),false);
    assert.equal((await assertSucceeds(getDoc(doc(alice,links)))).exists(),false);
    const {updatedAt,...remaining}=await read(bob,pub);
    assert.ok(updatedAt);
    assert.deepEqual(remaining,projection);
    assert.deepEqual(await read(alice,privatePath),identity);
    assert.deepEqual(await read(alice,prefsPath),prefsBefore);
    await assertFails(updateDoc(doc(alice,pub),{saint:details.saint,updatedAt:serverTimestamp()}));
    console.log('PASS_CANDIDATE_V4_CONSENT_LINK_WITHDRAWAL_ISOLATION');
  }
} finally {
  await env.cleanup();
}
