// Shared focal scenario of the existing Clara/Miguel/Lucia QA bots.
// Remote execution is opt-in; the ordinary CI imports only the scenario.
import assert from 'node:assert/strict';
import {createHash,randomUUID} from 'node:crypto';
import {pathToFileURL} from 'node:url';
import {initializeApp,deleteApp} from 'firebase/app';
import {getAuth,signInWithEmailAndPassword,signOut} from 'firebase/auth';
import {doc,getDocFromServer,getFirestore,runTransaction,serverTimestamp,
  Timestamp,updateDoc,terminate} from 'firebase/firestore';

const PROJECT='atrio-catolico-qa-general';
const same=(a,b)=>assert.deepEqual(a,b);
const report=(label)=>console.log('PASS BOT-PERFIL-V4 '+label);
const isTime=x=>x instanceof Timestamp;
const only=(data,keys)=>same(Object.keys(data).sort(),[...keys].sort());
const withoutTimes=(data,keys)=>Object.fromEntries(Object.entries(data).filter(([k])=>!keys.includes(k)));
async function denied(fn){
  try { await fn(); } catch(error) {
    if(error.code==='permission-denied') return;
    throw error;
  }
  throw new Error('ACCESS_UNEXPECTEDLY_ALLOWED');
}
const get=(db,path)=>getDocFromServer(doc(db,path));
const read=async(db,path)=>{
  const s=await get(db,path);
  assert.ok(s.exists(),'DOCUMENT_MISSING');
  return s.data();
};

// Clara: publication; Miguel: visitor; Lucia: independent security review.
// Actual remote identities are Alice/Bob only; Lucia uses a guest context in
// remote mode and orchestrates withdrawal using the owner's authorized session.
export async function runThreeBotsProfileV4({clara,miguel,lucia,uid,
  visitorUid,auditorCanReadPublic,verifyPolicy=async()=>{}}){
  const paths={
    identity:'profiles/'+uid,
    public:'public_profiles/'+uid,
    prefs:'users/'+uid+'/private/preferences',
    details:'users/'+uid+'/private/profile_v3',
    links:'public_profiles/'+uid+'/interest_discussions/current',
    visitorPrivate:'profiles/'+visitorUid,
    visitorPublic:'public_profiles/'+visitorUid
  };
  const original=await read(clara,paths.identity);
  const originalPublic=await read(clara,paths.public);
  const visitorPrivate=await read(miguel,paths.visitorPrivate);
  const visitorPublic=await read(miguel,paths.visitorPublic);
  only(originalPublic,['displayName','bio','joinedAt','updatedAt']);
  same(originalPublic.displayName,original.displayName);
  same(originalPublic.bio,original.bio??'');
  same(originalPublic.joinedAt,original.createdAt);
  assert.ok(isTime(originalPublic.joinedAt)&&isTime(originalPublic.updatedAt));
  for(const k of ['prefs','details','links']) assert.ok(!(await get(clara,paths[k])).exists(),'PREEXISTING_OPTIONAL_DOCUMENT');
  same(await read(miguel,paths.public),originalPublic);
  await denied(()=>get(miguel,paths.identity));
  await denied(()=>get(lucia,paths.identity));
  report('preflight');
  const nonce='QA V4 '+randomUUID();
  const prefs={interests:['Oração','Formação'],participation:'',city:'',parish:'',
    consentVersion:'cadastro-v2-2026-11'};
  const details={saint:'Santa Teresinha',devotionPhrase:nonce,ageBand:'25–34',
    maritalStatus:'Casado(a)',visibleFields:['saint','ageBand'],publicInterests:['Oração'],
    consentVersion:'perfil-v3-2026-11'};
  const originalBase=withoutTimes(originalPublic,['updatedAt']);
  const projection={...originalBase,saint:details.saint,devotionPhrase:nonce,
    ageBand:details.ageBand,interests:details.publicInterests};
  const timed=x=>({...x,consentAt:serverTimestamp(),updatedAt:serverTimestamp()});
  const ref=k=>doc(clara,paths[k]);
  async function ownerTx(fn){
    await runTransaction(clara,async tx=>{
      const snapshots={};
      for(const k of ['identity','public','prefs','details','links']) snapshots[k]=await tx.get(ref(k));
      same(snapshots.identity.data(),original);
      assert.ok(!snapshots.links.exists(),'LINKS_PRESENT');
      await fn(tx,snapshots);
    },{maxAttempts:1});
  }
  let published=false,withdrawn=false,clean=false,failure;
  let observed;
  await verifyPolicy();
  try {
    // One transaction: no separate preference write can be left by a rejected publication.
    await ownerTx((tx,s)=>{
      same(s.public.data(),originalPublic);
      assert.ok(!s.prefs.exists()&&!s.details.exists(),'PREEXISTING_OPTIONAL_DOCUMENT');
      tx.set(ref('prefs'),timed(prefs));
      tx.set(ref('details'),timed(details));
      tx.set(ref('public'),{...projection,updatedAt:serverTimestamp()});
    });
    published=true;
    observed={prefs:await read(clara,paths.prefs),details:await read(clara,paths.details),
      public:await read(clara,paths.public)};
    same(withoutTimes(observed.prefs,['consentAt','updatedAt']),prefs);
    same(withoutTimes(observed.details,['consentAt','updatedAt']),details);
    same(withoutTimes(observed.public,['updatedAt']),projection);
    for(const k of ['prefs','details']) assert.ok(isTime(observed[k].consentAt)&&isTime(observed[k].updatedAt));
    assert.ok(isTime(observed.public.updatedAt));
    report('Clara consentimento e publicacao atomica');

    same(await read(miguel,paths.public),observed.public);
    assert.ok(!('maritalStatus' in observed.public));
    report('Miguel visibilidade seletiva');
    for(const actor of [miguel,lucia]){
      for(const k of ['identity','prefs','details','links']) await denied(()=>get(actor,paths[k]));
    }
    if(auditorCanReadPublic) same(await read(lucia,paths.public),observed.public);
    else await denied(()=>get(lucia,paths.public));
    // Attempt only the existing synthetic field with a valid server timestamp.
    // If a regression permits it, no unrelated value is changed and cleanup
    // fails closed on the changed snapshot instead of overwriting blindly.
    for(const actor of [miguel,lucia]){
      await denied(()=>updateDoc(doc(actor,paths.public),{devotionPhrase:nonce,updatedAt:serverTimestamp()}));
    }
    report('Lucia privacidade e escrita de terceiros');
  } catch(error){failure=error;}
  finally {
    if(published&&observed){
      try {
        await verifyPolicy();
        await ownerTx((tx,s)=>{
          same(s.public.data(),observed.public);
          same(s.prefs.data(),observed.prefs);
          same(s.details.data(),observed.details);
          tx.delete(ref('details'));
          tx.set(ref('public'),{...originalBase,updatedAt:serverTimestamp()});
        });
        withdrawn=true;
        report('Lucia revogacao atomica pela titular');
        const restored=await read(clara,paths.public);
        same(withoutTimes(restored,['updatedAt']),originalBase);
        await ownerTx((tx,s)=>{
          same(s.public.data(),restored);
          same(s.prefs.data(),observed.prefs);
          assert.ok(!s.details.exists(),'DETAILS_STILL_PRESENT');
          tx.delete(ref('prefs'));
        });
        for(const k of ['prefs','details','links']) assert.ok(!(await get(clara,paths[k])).exists(),'TEST_RESIDUE');
        same(await read(clara,paths.identity),original);
        same(withoutTimes(await read(miguel,paths.public),['updatedAt']),originalBase);
        same(await read(miguel,paths.visitorPrivate),visitorPrivate);
        same(await read(miguel,paths.visitorPublic),visitorPublic);
        await verifyPolicy();
        clean=true;
        report('Lucia limpeza e preservacao');
      } catch(error){failure=failure??error;}
    }
    if(!published||!withdrawn||!clean){
      // Ambiguous commit, concurrency or failed cleanup: never replay writes.
      console.log('BOT-PERFIL-V4 RECUPERACAO_MANUAL_NECESSARIA');
    }
  }
  if(failure) throw failure;
  assert.ok(published&&withdrawn&&clean,'INCOMPLETE_SCENARIO');
  report('TOTAL_APROVADO');
}

async function remote(){
  assert.equal(process.argv.length,3);
  assert.equal(process.argv[2],'--remote');
  assert.equal(process.env.ATRIO_QA_REMOTE_CONFIRM,PROJECT);
  for(const key of ['FIRESTORE_EMULATOR_HOST','FIREBASE_AUTH_EMULATOR_HOST','GOOGLE_APPLICATION_CREDENTIALS','FIREBASE_TOKEN'])
    assert.ok(!process.env[key],'UNEXPECTED_ENVIRONMENT');
  const key=process.env.ATRIO_QA_WEB_API_KEY;
  const ruleToken=process.env.ATRIO_QA_RULES_READ_TOKEN;
  const hash=process.env.ATRIO_QA_APPROVED_RULES_SHA256;
  assert.ok(key&&ruleToken&&/^[a-f0-9]{64}$/.test(hash??''),'QA_CONFIG_MISSING');
  const passwordA=process.env.ATRIO_QA_ALICE_PASSWORD;
  const passwordB=process.env.ATRIO_QA_BOB_PASSWORD;
  assert.ok(passwordA&&passwordB,'QA_PASSWORDS_MISSING');
  // Read-only policy gate. Never send source or credentials to stdout.
  const prefix='projects/'+PROJECT+'/';
  const getRules=async resource=>{
    assert.ok(resource.startsWith(prefix));
    const response=await fetch('https://firebaserules.googleapis.com/v1/'+resource,{
      headers:{Authorization:'Bearer '+ruleToken},redirect:'error',signal:AbortSignal.timeout(30000)
    });
    assert.ok(response.ok,'RULES_READ_FAILED');
    return response.json();
  };
  let pinnedRelease;
  async function verifyPolicy(){
    const release=await getRules(prefix+'releases/cloud.firestore');
    assert.equal(release.name,prefix+'releases/cloud.firestore');
    assert.ok(release.rulesetName.startsWith(prefix+'rulesets/'));
    if(pinnedRelease) assert.equal(release.rulesetName,pinnedRelease,'RELEASE_CHANGED');
    const rules=await getRules(release.rulesetName);
    assert.equal(rules.source.files.length,1);
    assert.equal(createHash('sha256').update(rules.source.files[0].content).digest('hex'),hash,'RULES_HASH_MISMATCH');
    pinnedRelease=release.rulesetName;
  }
  await verifyPolicy();
  const apps=[];
  const dbs=[];
  async function client(name,uid,email,password){
    const app=initializeApp({apiKey:key,projectId:PROJECT,authDomain:PROJECT+'.firebaseapp.com'},name);
    apps.push(app);
    if(uid){
      const auth=getAuth(app);
      const {user}=await signInWithEmailAndPassword(auth,email,password);
      const {claims}=await user.getIdTokenResult(true);
      assert.equal(user.uid,uid);
      assert.equal(claims.sub,uid);
      assert.equal(claims.aud,PROJECT);
      assert.equal(claims.iss,'https://securetoken.google.com/'+PROJECT);
      assert.equal(claims.email,email);
      assert.equal(claims.email_verified,true);
    }
    const db=getFirestore(app);dbs.push(db);return db;
  }
  try{
    const clara=await client('clara-qa-owner','qa-nav-alice','alice.navegacao@qa.invalid',passwordA);
    const miguel=await client('miguel-qa-visitor','qa-nav-bob','bob.navegacao@qa.invalid',passwordB);
    const lucia=await client('lucia-qa-guest');
    await runThreeBotsProfileV4({clara,miguel,lucia,uid:'qa-nav-alice',visitorUid:'qa-nav-bob',
      auditorCanReadPublic:false,verifyPolicy});
    console.log('QA_REMOTO_PERFIL_V4=APROVADO');
  }finally{
    await Promise.allSettled(dbs.map(terminate));
    await Promise.allSettled(apps.map(async app=>{await signOut(getAuth(app));await deleteApp(app);}));
  }
}

if(process.argv[1]&&import.meta.url===pathToFileURL(process.argv[1]).href){
  // Do not print raw SDK errors: they may include paths or account details.
  try{await remote();}catch{console.error('QA_REMOTO_PERFIL_V4=NAO_CONFIRMADO');process.exitCode=1;}
}
