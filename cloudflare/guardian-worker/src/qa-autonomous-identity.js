// QA-only supervised lease + autonomous password login candidate. Not wired to any route or cron.
// A rotating application password is an explicit architecture tradeoff, not an IAM key.
import {runQaGeneralFeedIdentity} from './qa-general-feed-identity.js';
import {readQaBoundedJson} from './qa-wif-probe.js';
const PROJECT='atrio-catolico-qa-general';
const UID='fixture_triage';
const deny=()=>{throw Error('qa_autonomous_identity_denied');};
const context={project:PROJECT,mode:'qa-general-feed-shadow',approvedSynthetic:true,productionAuthorized:false,writesAuthorized:false};
export async function runQaAutonomousIdentity(config,fetcher=fetch,clock=Date.now){
 try{
  if(!config||Object.getPrototypeOf(config)!==Object.prototype||
   Object.keys(config).sort().join(',')!==['apiKey','email','password','project','productionAuthorized','qaApproved','writesAuthorized'].sort().join(',')||
   config.project!==PROJECT||config.qaApproved!==true||config.productionAuthorized!==false||config.writesAuthorized!==false||
   typeof config.apiKey!=='string'||!/^AIza[A-Za-z0-9_-]{35}$/.test(config.apiKey)||
   typeof config.email!=='string'||!/^guardian-triage-[a-z0-9-]{1,64}@example\.invalid$/.test(config.email)||
   typeof config.password!=='string'||config.password.length<32||config.password.length>128)deny();
  const r=await fetcher('https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key='+config.apiKey,{
   method:'POST',headers:{'Content-Type':'application/json',Accept:'application/json'},
   body:JSON.stringify({email:config.email,password:config.password,returnSecureToken:true}),
   redirect:'manual',signal:AbortSignal.timeout(6500)});
  if(r?.status!==200)deny();
  const result=await readQaBoundedJson(r);
  if(result?.localId!==UID||typeof result.idToken!=='string'||result.idToken.length>8192||
   result.email!==config.email||result.expiresIn!=='3600')deny();
  // Do not use or persist refreshToken. The existing adapter checks issuer, UID,
  // audience, role, password provider and expiration before sending each GET.
  const idToken=result.idToken;
  delete result.refreshToken;
  delete result.idToken;
  return await runQaGeneralFeedIdentity(context,idToken,fetcher,clock);
 }catch{deny();}
}
