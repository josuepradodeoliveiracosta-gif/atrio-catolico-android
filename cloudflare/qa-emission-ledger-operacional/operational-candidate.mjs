// Deployment candidate only. The currently deployed Worker is read-only.
import {verifyOperationalOidc} from "./probe.mjs";
import {reserve, claimSigning} from "./ledger.mjs";

const enc=new TextEncoder();
const digest=/^[a-f0-9]{64}$/;
const nonce=/^[a-f0-9]{32}$/;
const out=(status,body)=>Response.json(body,{status,headers:{
  "Cache-Control":"no-store","X-Content-Type-Options":"nosniff"
}});

async function small(request) {
  if (request.body===null) return "";
  const reader=request.body.getReader();
  const data=new Uint8Array(1024);
  let n=0,timer,done=false;
  const deadline=new Promise((_,reject)=>{ timer=setTimeout(()=>reject(Error("BODY_TIMEOUT")),1200); });
  try {
    for(let i=0;i<16;i++){
      const part=await Promise.race([reader.read(),deadline]);
      if(part.done){done=true;return new TextDecoder("utf-8",{fatal:true}).decode(data.subarray(0,n));}
      if(!(part.value instanceof Uint8Array)||n+part.value.length>data.length)throw Error("BODY_LIMIT");
      data.set(part.value,n);n+=part.value.length;
    }
    throw Error("BODY_LIMIT");
  } finally {
    clearTimeout(timer);
    if(!done)void reader.cancel().catch(()=>{});
    reader.releaseLock();
  }
}

async function loadKey(value) {
  if(typeof value!=="string"||value.length>512||!/^[A-Za-z0-9+/]+={0,2}$/.test(value))
    throw Error("NO_LEDGER_SIGNER");
  return crypto.subtle.importKey("pkcs8",Uint8Array.from(atob(value),c=>c.charCodeAt(0)),
    "Ed25519",false,["sign"]);
}
const base64=bytes=>btoa(String.fromCharCode(...new Uint8Array(bytes)));

export async function operational(request,env,auth=verifyOperationalOidc,keyLoader=loadKey) {
  const url=new URL(request.url);
  const mode=url.pathname==="/v2/reserve"?"reserve":url.pathname==="/v2/claim"?"claim":"";
  if(request.method!=="POST"||!mode||url.search) return out(404,{error:"NOT_FOUND"});
  if(env.OP_APPLICATION!=="operational-v2"||!env.OPS_LEDGER||
      typeof env.OP_POLICY!=="string"||env.OP_POLICY.length>4000) return out(503,{error:"CLOSED"});
  const authorization=request.headers.get("Authorization");
  if(!authorization?.startsWith("Bearer "))return out(401,{error:"UNAUTHORIZED"});
  try { await auth(authorization.slice(7),env,mode); } catch { return out(403,{error:"FORBIDDEN"}); }
  let plan;
  try {plan=JSON.parse(env.OP_POLICY);} catch {return out(503,{error:"CLOSED"});}
  if(plan?.scope!=="qa-one-approved-run"||plan.run_id!==env.QA_RUN_ID||
     plan.workflow_sha!==env.QA_WORKFLOW_SHA||plan.workflow_sha!==env.QA_EVENT_SHA||
     plan.ledger_id!==env.D1_LEDGER_ID) return out(503,{error:"CLOSED"});
  let input={};
  try {
    const text=await small(request);
    if(mode==="reserve"){
      input=JSON.parse(text);
      if(!input||typeof input!=="object"||Array.isArray(input)||
         Object.keys(input).join(",")!=="authorization_sha256"||
         typeof input.authorization_sha256!=="string"||!digest.test(input.authorization_sha256)||
         input.authorization_sha256!==plan.authorization_sha256)throw Error("WRONG_APPROVAL");
    } else {
      input=JSON.parse(text);
      if(!input||typeof input!=="object"||Array.isArray(input)||
         Object.keys(input).sort().join(",")!=="request_nonce,unsigned_apk_sha256"||
         typeof input.request_nonce!=="string"||!nonce.test(input.request_nonce)||
         typeof input.unsigned_apk_sha256!=="string"||!digest.test(input.unsigned_apk_sha256)||
         input.unsigned_apk_sha256!==plan.unsigned_apk_sha256)throw Error("WRONG_INPUT");
    }
  } catch { return out(400,{error:"BAD_REQUEST"}); }
  try {
    const key=await keyLoader(env.D1_ED25519_PRIVATE_PKCS8);
    // A signed receipt is constructed only after the single committed write.
    const verified=mode==="reserve" ? await reserve(env.OPS_LEDGER,{...plan,mode}) :
      {...await claimSigning(env.OPS_LEDGER,{...plan,mode}),request_nonce:input.request_nonce};
    const payload=enc.encode(JSON.stringify(verified));
    const signature=await crypto.subtle.sign("Ed25519",key,payload);
    return out(201,{payload:base64(payload),signature:base64(signature)});
  } catch {
    // A lost response, conflict or key failure never becomes approval.
    return out(503,{error:"NO_FRESH_GRANT"});
  }
}

export default {fetch(request,env){return operational(request,env);}};
