// Perfil QA V4 Fase 1: somente emulador, três papéis sintéticos.
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment, assertFails, assertSucceeds} from '@firebase/rules-unit-testing';
import {collection,doc,getDoc,getDocs,setDoc,updateDoc,deleteDoc,deleteField,serverTimestamp,Timestamp,writeBatch} from 'firebase/firestore';
assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
const env=await initializeTestEnvironment({projectId:'demo-atrio-v11',firestore:{host:'127.0.0.1',port:8089,rules:readFileSync('../../firebase/qa-perfil/firestore-v4.candidate.rules','utf8')}});
const user=(uid,verified=true)=>env.authenticatedContext(uid,{email:uid+'@qa.invalid',email_verified:verified}).firestore();
const a='qa-perfil-clara',b='qa-perfil-miguel';
const clara=user(a),miguel=user(b),lucia=env.unauthenticatedContext().firestore(),unverified=user(a,false),unprovisioned=user('qa-perfil-unprovisioned');
const privatePath='profiles/'+a,pub='public_profiles/'+a,v4='users/'+a+'/private/profile_v3',prefs='users/'+a+'/private/preferences',links=pub+'/interest_discussions/current';
const joinedAt=Timestamp.fromMillis(1000), identity={displayName:'Clara QA',bio:'Bio sintética',createdAt:joinedAt};
const projection={displayName:identity.displayName,bio:identity.bio,joinedAt};
const preferences={interests:['Oração','Formação'],participation:'',city:'',parish:'',consentVersion:'cadastro-v2-2026-11',consentAt:serverTimestamp(),updatedAt:serverTimestamp()};
const details={saint:'Santa Teresinha',devotionPhrase:'Amor',ageBand:'25–34',maritalStatus:'Casado(a)',visibleFields:['saint','ageBand'],publicInterests:['Oração'],consentVersion:'perfil-v3-2026-11',consentAt:serverTimestamp(),updatedAt:serverTimestamp()};
const visible={...projection,saint:details.saint,devotionPhrase:details.devotionPhrase,ageBand:details.ageBand,interests:details.publicInterests};
const read=async(db,path)=>(await assertSucceeds(getDoc(doc(db,path)))).data();
try{
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    await setDoc(doc(db,privatePath),identity);
    await setDoc(doc(db,'profiles/'+b),{displayName:'Miguel QA',createdAt:joinedAt});
  });
  await assertSucceeds(setDoc(doc(clara,prefs),preferences));
  await assertSucceeds(setDoc(doc(clara,v4),details));
  assert.equal((await assertSucceeds(getDoc(doc(clara,pub)))).exists(),false);
  await assertSucceeds(setDoc(doc(clara,pub),{...visible,updatedAt:serverTimestamp()}));
  const other=await read(miguel,pub);
  assert.equal(other.saint,details.saint);
  assert.equal(other.maritalStatus,undefined);
  assert.deepEqual(other.interests,['Oração']);
  console.log('PASS CLARA CONSENTIMENTO E PUBLICACAO');
  for(const db of [miguel,lucia,unverified,unprovisioned]){
    for(const path of [privatePath,prefs,v4,links]) await assertFails(getDoc(doc(db,path)));
    await assertFails(setDoc(doc(db,v4),details));
    await assertFails(updateDoc(doc(db,pub),{bio:'Intrusão',updatedAt:serverTimestamp()}));
    await assertFails(getDocs(collection(db,'public_profiles')));
  }
  for(const db of [lucia,unverified,unprovisioned]) await assertFails(getDoc(doc(db,pub)));
  await assertFails(setDoc(doc(unprovisioned,'users/qa-perfil-unprovisioned/private/preferences'),preferences));
  await assertFails(updateDoc(doc(clara,pub),{maritalStatus:'Casado(a)',updatedAt:serverTimestamp()}));
  await assertFails(updateDoc(doc(clara,pub),{updatedAt:serverTimestamp()}));
  await assertFails(updateDoc(doc(clara,v4),{visibleFields:[],consentAt:serverTimestamp(),updatedAt:serverTimestamp()}));
  await assertFails(deleteDoc(doc(clara,v4)));
  await assertFails(updateDoc(doc(clara,v4),{interestDetails:{oracao:{postId:'post-externo'}},consentAt:serverTimestamp(),updatedAt:serverTimestamp()}));
  for(const path of ['admins/'+a,'chats/demo','profile_photos/'+a,'badges/'+a,'posts/demo','users/'+a+'/private/account']){
    await assertFails(setDoc(doc(clara,path),{enabled:true}));
    if(!path.startsWith('posts/')) await assertFails(getDoc(doc(clara,path)));
  }
  await assertFails(updateDoc(doc(clara,privatePath),{displayName:'Sem sincronizar'}));
  const edit=writeBatch(clara);
  edit.update(doc(clara,privatePath),{displayName:'Clara editada'});
  edit.update(doc(clara,pub),{displayName:'Clara editada',updatedAt:serverTimestamp()});
  await assertSucceeds(edit.commit());
  assert.equal((await read(miguel,pub)).displayName,'Clara editada');
  console.log('PASS MIGUEL VISIBILIDADE E ISOLAMENTO');
  const withdraw=writeBatch(clara);
  withdraw.delete(doc(clara,v4));
  withdraw.update(doc(clara,pub),{saint:deleteField(),devotionPhrase:deleteField(),ageBand:deleteField(),interests:deleteField(),updatedAt:serverTimestamp()});
  await assertSucceeds(withdraw.commit());
  assert.equal((await assertSucceeds(getDoc(doc(clara,v4)))).exists(),false);
  const final=await read(miguel,pub);
  assert.equal(final.saint,undefined);assert.equal(final.interests,undefined);
  assert.equal(final.displayName,'Clara editada');
  assert.deepEqual((await read(clara,prefs)).interests,['Oração','Formação']);
  await assertSucceeds(deleteDoc(doc(clara,pub)));
  assert.equal((await assertSucceeds(getDoc(doc(miguel,pub)))).exists(),false);
  console.log('PASS LUCIA PRIVACIDADE, REVOGACAO E LIMPEZA');
  console.log('PERFIL_QA_V4_FASE1=APROVADO');
}finally{await env.cleanup();}
