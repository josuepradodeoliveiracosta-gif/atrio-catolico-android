// QA Geral only. Candidate transport; not an HTTP route, token issuer or production IAM boundary.
// Firestore verifies the original Firebase ID token and applies the composed candidate Rules.
// Local JWT inspection is a rejection filter only; it never grants access.
import {classify,decide} from './policy.js';
import {readQaBoundedJson} from './qa-wif-probe.js';

const PROJECT='atrio-catolico-qa-general';
const ROOT='projects/'+PROJECT+'/databases/(default)/documents';
const BASE='https://firestore.googleapis.com/v1/'+ROOT+'/';
const POST='feed_posts/qa-guardian-feed-a';
const COMMENT=POST+'/comments/qa-guardian-feed-comment-b';
const DENY=()=>{throw Error('qa_general_feed_identity_denied');};
const own=(x,k)=>Object.hasOwn(x,k);
const exact=(x,ks)=>x!==null&&typeof x==='object'&&!Array.isArray(x)&&
 Object.getPrototypeOf(x)===Object.prototype&&Reflect.ownKeys(x).length===ks.length&&
 ks.every(k=>own(x,k)&&own(Object.getOwnPropertyDescriptor(x,k),'value'));

function tokenFilter(token,now){
 if(typeof token!=='string'||token.length>8192||!Number.isSafeInteger(now)||now<0)DENY();
 const parts=token.split('.');
 if(parts.length!==3||parts.some(p=>!p||!/^[A-Za-z0-9_-]+$/.test(p)))DENY();
 const decode=p=>JSON.parse(atob(p.replace(/-/g,'+').replace(/_/g,'/').padEnd(Math.ceil(p.length/4)*4,'=')));
 let header,claims;
 try{header=decode(parts[0]);claims=decode(parts[1]);}catch{DENY();}
 const t=Math.floor(now/1000);
 if(header?.alg!=='RS256'||typeof header.kid!=='string'||!header.kid||
    claims?.iss!=='https://securetoken.google.com/'+PROJECT||claims.aud!==PROJECT||
    claims.sub!=='fixture_triage'||claims.user_id!=='fixture_triage'||claims.guardianQaRole!=='triage'||
    claims.firebase?.sign_in_provider!=='password'||
    ![claims.iat,claims.exp,claims.auth_time].every(Number.isSafeInteger)||
    claims.iat>t||claims.auth_time>claims.iat||claims.exp<=t||
    claims.exp<=claims.iat||claims.exp-claims.iat>3600)DENY();
}

function contextFilter(c){
 if(!exact(c,['project','mode','approvedSynthetic','productionAuthorized','writesAuthorized'])||
    c.project!==PROJECT||c.mode!=='qa-general-feed-shadow'||c.approvedSynthetic!==true||
    c.productionAuthorized!==false||c.writesAuthorized!==false)DENY();
}

async function readFixture(path,token,fetcher){
 try{
  const r=await fetcher(BASE+path,{method:'GET',headers:{Authorization:'Bearer '+token,Accept:'application/json'},
   redirect:'manual',signal:AbortSignal.timeout(6500)});
  if(r?.status!==200)DENY();
  const doc=await readQaBoundedJson(r);
  if(doc?.name!==ROOT+'/'+path||!doc.fields||typeof doc.fields!=='object')DENY();
  return doc.fields;
 }catch{DENY();}
}

function messages(p,c){
 const s=(d,k)=>d[k]?.stringValue;
 const b=(d,k)=>d[k]?.booleanValue;
 const stamp=d=>typeof d.createdAt?.timestampValue==='string'&&Number.isFinite(Date.parse(d.createdAt.timestampValue));
 const body=s(p,'body'),comment=s(c,'body'),title=own(p,'title')?s(p,'title'):'';
 if(s(p,'authorUid')!=='qa-nav-alice'||s(p,'destination')!=='channel'||b(p,'published')!==true||
    (own(p,'hasImage')&&b(p,'hasImage')!==false)||!stamp(p)||
    s(c,'authorUid')!=='qa-nav-bob'||s(c,'parentId')!==''||
    (own(c,'removed')&&b(c,'removed')!==false)||!stamp(c)||
    typeof body!=='string'||body.length<1||body.length>3800||
    typeof title!=='string'||title.length>140||typeof comment!=='string'||comment.length<1||comment.length>2000)DENY();
 return [title+' '+body,comment];
}

// Fixed two GETs, no paths supplied by caller, no token storage, no retries.
// Separate reads are not a transaction: policy may change between reads.
// A second failure discards the entire result; Rules must authorize each GET.
// Clock injection is for offline tests; no clock or token is accepted from an HTTP route.
const MAX_SESSION_MS=15000;
export async function runQaGeneralFeedIdentity(context,token,fetcher=fetch,clock=Date.now){
 try{
  contextFilter(context);
  if(typeof clock!=='function')DENY();
  const started=clock();let last=started;
  tokenFilter(token,started);
  const checkWindow=()=>{
   const current=clock();
   if(!Number.isSafeInteger(current)||current<last||current-started>=MAX_SESSION_MS)DENY();
   tokenFilter(token,current);last=current;
  };
  checkWindow();
  const p=await readFixture(POST,token,fetcher);
  checkWindow();
  const c=await readFixture(COMMENT,token,fetcher);
  checkWindow();
  const decisions=messages(p,c).map(x=>decide(classify(x,{})));
  checkWindow();
  return {status:'qa_general_feed_read_only',documents:2,review:decisions.filter(x=>x!=='clear').length,
   clear:decisions.filter(x=>x==='clear').length,writes:0,productionAuthorized:false};
 }catch{DENY();}
}
