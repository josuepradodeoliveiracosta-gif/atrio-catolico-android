import {verifyOidc} from "./probe.mjs";
import {reserve} from "./ledger.mjs";

export const round = 2012120301; // fixture only; never an app version or QA60.
const uuid = /^[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}$/;
const response=(status, value)=>Response.json(value,{status,headers:{
  "Cache-Control":"no-store","X-Content-Type-Options":"nosniff"
}});
const reject=()=>{throw Error("NONEMPTY");};

async function empty(request) {
  const length=request.headers.get("Content-Length");
  if (length!==null && length!=="0") reject();
  if (request.body===null) return;
  const reader=request.body.getReader();
  let timer,complete=false;
  const limit=new Promise((_,fail)=>{timer=setTimeout(()=>fail(Error("BODY_TIMEOUT")),1200);});
  try {
    for (let i=0;i<4;i++) {
      const {done,value}=await Promise.race([reader.read(),limit]);
      if (value!==undefined && (!(value instanceof Uint8Array) || value.byteLength!==0)) reject();
      if (done) {complete=true;return;}
    }
    reject();
  } finally {
    clearTimeout(timer);
    if (!complete) void reader.cancel().catch(()=>{});
    reader.releaseLock();
  }
}

export async function handle(request,env,auth=(token,bindings)=>
  verifyOidc(token,bindings,undefined,undefined,true)) {
  const u=new URL(request.url);
  if (request.method!=="POST" || u.pathname!=="/v2/fixture/reservation" || u.search)
    return response(404,{error:"NOT_FOUND"});
  const authorization=request.headers.get("Authorization");
  if (!authorization?.startsWith("Bearer ")) return response(401,{error:"UNAUTHORIZED"});
  try { await auth(authorization.slice(7),env); } catch { return response(403,{error:"FORBIDDEN"}); }
  const now=Math.floor(Date.now()/1000);
  const expires=Number(env.FIXTURE_EXPIRES);
  if (env.QA_MODE!=="fixture-once" || "LEDGER" in env || !env.FIXTURE ||
      !uuid.test(env.FIXTURE_D1_ID??"") || !uuid.test(env.OPERATIONAL_D1_ID??"") ||
      env.FIXTURE_D1_ID===env.OPERATIONAL_D1_ID || !Number.isSafeInteger(expires) ||
      expires<=now || expires-now>300)
    return response(503,{error:"FIXTURE_CLOSED"});
  try { await empty(request); } catch { return response(400,{error:"NO_REQUEST_BODY"}); }
  try {
    await reserve(env.FIXTURE,{mode:"reserve",round,run_id:env.QA_RUN_ID,ledger_id:env.FIXTURE_D1_ID,
      workflow_sha:env.QA_WORKFLOW_SHA,source_sha:"1".repeat(40),source_tree:"2".repeat(40),
      marker_sha:"3".repeat(40),authorization_sha256:"4".repeat(64),valid_from:now-2,expires_at:expires});
    return response(201,{state:"fixture_reserved"});
  } catch {
    // Includes duplicates and uncertain writes. Never retry or return success.
    return response(503,{error:"NO_NEW_RESERVATION"});
  }
}

export default {fetch(request,env){return handle(request,env);}};
