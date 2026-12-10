import assert from 'node:assert/strict';
import {generateKeyPairSync,randomBytes} from 'node:crypto';
import {FieldPath,Firestore,Timestamp} from '@google-cloud/firestore';
import {createQaWorker} from '../../firebase/qa-general/feed-community-timeline-rest.mjs';

assert.equal(process.env.FIRESTORE_EMULATOR_HOST,'127.0.0.1:8089');
const project = 'atrio-catolico-qa-general', demo = 'demo-atrio-v11';
const admin = new Firestore({projectId:demo});
const clock = () => 1_800_000_000_000;
const instant = Math.floor(clock()/1000);
const {privateKey} = generateKeyPairSync('rsa',{modulusLength:2048});
const config = {
  TIMELINE_QA_ENABLED:'true', TIMELINE_QA_START:new Date(clock()-2000).toISOString(),
  TIMELINE_QA_END:new Date(clock()+30000).toISOString(), TIMELINE_QA_MEMBERS:'["alice","bob"]',
  TIMELINE_QA_CURSOR_KEY:randomBytes(32).toString('base64url'),TIMELINE_QA_FIREBASE_KEY:'F'.repeat(39),
  TIMELINE_QA_RATE:{limit:async()=>({success:true})},
  TIMELINE_QA_GOOGLE_CREDENTIAL:JSON.stringify({
    type:'service_account',project_id:project,private_key_id:'f'.repeat(40),
    client_email:'timeline-qa-reader@'+project+'.iam.gserviceaccount.com',token_uri:'https://oauth2.googleapis.com/token',
    private_key:privateKey.export({type:'pkcs8',format:'pem'}),
  }),
};
const b64 = v => Buffer.from(JSON.stringify(v)).toString('base64url');
const memberToken = (sub, p=project) => b64({alg:'RS256'})+'.'+b64({
  aud:p,iss:'https://securetoken.google.com/'+p,sub,auth_time:instant-50,exp:instant+200,
  firebase:{sign_in_provider:'password'},
})+'.signature';
let inputs=[], revoked=false;
const fetcher = async (url,opts) => {
  inputs.push(new URL(url).hostname);
  assert.equal(opts.redirect,'error');
  if (url.startsWith('https://identitytoolkit.googleapis.com/')) {
    const token=JSON.parse(opts.body).idToken;
    const localId=JSON.parse(Buffer.from(token.split('.')[1],'base64url')).sub;
    return Response.json({users:[{localId, validSince:String(instant-(revoked ? 5 : 100)),emailVerified:true}]});
  }
  if (url === 'https://oauth2.googleapis.com/token') {
    assert.equal(opts.body.get('grant_type'),'urn:ietf:params:oauth:grant-type:jwt-bearer');
    const claims=JSON.parse(Buffer.from(opts.body.get('assertion').split('.')[1],'base64url'));
    assert.equal(claims.scope,'https://www.googleapis.com/auth/datastore');
    return Response.json({access_token:'fake-qa',token_type:'Bearer'});
  }
  assert.match(url,new RegExp('^https://firestore.googleapis.com/v1/projects/'+project+'/databases/'));
  assert.equal(opts.headers.Authorization,'Bearer fake-qa');
  const response=await fetch(url.replace('https://firestore.googleapis.com','http://127.0.0.1:8089').replace(project,demo),{
    ...opts,headers:{...opts.headers,Authorization:'Bearer owner'},body:opts.body.replaceAll(project,demo),
  });
  const body=(await response.text()).replaceAll(demo,project);
  if (!response.ok) throw Error('emulator REST '+response.status+' '+body.slice(0,600));
  return new Response(body,{status:response.status});
};
const w=createQaWorker({fetcher,clock});
const request=(uid='bob',cursor='',override={},p=project)=>w.fetch(new Request(
  'https://qa.invalid/v1/feed/community-timeline'+(cursor?'?cursor='+cursor:''),
  {headers:uid?{authorization:'Bearer '+memberToken(uid,p)}:{}},
),{...config,...override});
try {
  const batch=admin.batch();
  batch.set(admin.doc('app_config/community_feed'),{enabled:true,communityTimelineEnabled:true,
    communityTimelinePilotMembers:['alice','bob'],communityTimelinePilotUntil:Timestamp.fromMillis(clock()+30000)});
  for (let i=0;i<22;i++) batch.set(admin.doc('feed_posts/post-'+String(i).padStart(2,'0')),{
    authorUid:'alice',destination:'timeline',format:'post',audience:'community',published:true,
    body:'Este campo não deve sair',createdAt:new Timestamp(1700000000,123456000),
  });
  batch.set(admin.doc('feed_posts/outside'),{
    authorUid:'outside',destination:'timeline',format:'post',audience:'community',published:true,
    createdAt:new Timestamp(1700000010,0),
  });
  await batch.commit();
  assert.equal((await request('bob','',{TIMELINE_QA_END:new Date(clock()).toISOString()})).status,404);
  assert.equal((await request('bob','',{TIMELINE_QA_RATE:undefined})).status,404);
  assert.equal((await request('')).status,403);
  assert.equal((await request('outside')).status,403);
  assert.equal((await request('bob','',{},'other-project')).status,403);
  assert.deepEqual(inputs,[]);
  revoked=true;
  assert.equal((await request()).status,403);
  assert.deepEqual(inputs,['identitytoolkit.googleapis.com']);
  revoked=false;
  const res=await request();
  assert.equal(res.status,200);
  assert.equal(res.headers.get('cache-control'),'private, no-store');
  const first=await res.json();
  assert.deepEqual(Object.keys(first).sort(),['cursor','ids']);
  assert.deepEqual(first.ids,Array.from({length:20},(_,i)=>'post-'+String(21-i).padStart(2,'0')));
  assert.equal((await request('alice',first.cursor)).status,400);
  assert.deepEqual((await (await request('bob',first.cursor)).json()).ids,['post-01','post-00']);
  for (const [a,b] of [['alice','bob'],['bob','alice']]) {
    const document=admin.doc('users/'+a+'/blockedMembers/'+b);
    await document.set({createdAt:Timestamp.now()});
    assert.deepEqual((await (await request()).json()).ids,[]);
    await document.delete();
  }
  await admin.doc('app_config/community_feed').update({communityTimelinePilotMembers:['alice','outside']});
  assert.equal((await request()).status,403);
  await admin.doc('app_config/community_feed').update({communityTimelinePilotMembers:['alice','bob'],communityTimelineEnabled:false});
  assert.equal((await request()).status,403);
  console.log('Worker QA: REST real no emulador, isolamento, expiração, revogação, paginação, bloqueio e rollback.');
} finally {
  for (const c of ['feed_posts','app_config','users']) {
    const rows = await admin.collection(c).orderBy(FieldPath.documentId()).get();
    await Promise.all(rows.docs.map(x=>x.ref.delete()));
  }
  await admin.terminate();
}
