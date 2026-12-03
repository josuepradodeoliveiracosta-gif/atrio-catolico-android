const issuer = "https://token.actions.githubusercontent.com";
export const audience = "atrio-qa-ledger-operacional-probe-v1";
export const fixtureAudience = "atrio-qa-ledger-isolated-fixture-v1";
const owner = "josuepradodeoliveiracosta-gif";
const repository = owner + "/atrio-catolico-android";
const repoId = "1432799501";
const ownerId = "347622360";
const ref = "refs/pull/566/merge";
const subject = new Set([
  "repo:" + repository + ":pull_request",
  "repo:" + owner + "@" + ownerId + "/atrio-catolico-android@" + repoId + ":pull_request",
]);
const expected = Object.freeze({
  iss: issuer, aud: audience, repository, repository_id: repoId, repository_owner_id: ownerId,
  actor: owner, actor_id: ownerId, event_name: "pull_request", ref,
  head_ref: "test/qa-presign-fail-closed", base_ref: "main", run_attempt: "1",
  runner_environment: "github-hosted",
  workflow_ref: repository + "/.github/workflows/qa-operational-oidc-probe.yml@" + ref,
});

const clean = (status, payload) =>
  Response.json(payload, {status, headers: {"Cache-Control": "no-store",
    "X-Content-Type-Options":"nosniff"}});
const blocked = () => { throw new Error("IDENTITY_DENIED"); };
function decode(value) {
  if (typeof value !== "string" || !/^[A-Za-z0-9_-]+$/.test(value)) blocked();
  return Uint8Array.from(atob(value.replaceAll("-", "+").replaceAll("_", "/")), s => s.charCodeAt(0));
}
function object(value) {
  const data = JSON.parse(new TextDecoder("utf-8", {fatal:true}).decode(decode(value)));
  if (data === null || typeof data !== "object" || Array.isArray(data)) blocked();
  return data;
}

async function verifyScoped(token, boundary, scope, subjects, environment, getKeys, now) {
  if (typeof token !== "string" || token.length > 12000) blocked();
  const ham = v => typeof v==="string" && /^[a-f0-9]{40}$/.test(v);
  const run = v => typeof v==="string" && /^[1-9][0-9]{0,19}$/.test(v);
  if (!boundary || !run(boundary.QA_RUN_ID) || !ham(boundary.QA_WORKFLOW_SHA) ||
      !ham(boundary.QA_EVENT_SHA)) blocked();
  const parts=token.split(".");
  if (parts.length !== 3) blocked();
  const [h,p,s]=parts;
  const header=object(h), claims=object(p);
  if (header.alg!=="RS256" || typeof header.kid!=="string" || header.kid.length<1 ||
      header.kid.length>256 || "crit" in header || "jku" in header || "jwk" in header ||
      "x5u" in header || "x5c" in header) blocked();
  // Cheap checks can reject before network I/O, but cannot grant access.
  for (const [label,value] of Object.entries(scope))
    if (claims[label] !== value) blocked();
  if (!subjects.has(claims.sub) || (environment === null ? "environment" in claims : claims.environment !== environment) ||
      claims.run_id!==boundary.QA_RUN_ID || claims.workflow_sha!==boundary.QA_WORKFLOW_SHA ||
      claims.sha!==boundary.QA_EVENT_SHA ||
      !["iat","nbf","exp"].every(k=>Number.isSafeInteger(claims[k])) ||
      claims.iat>now || claims.nbf>now || claims.exp<=now ||
      claims.exp<=claims.iat || claims.exp-claims.iat>600 || now-claims.iat>600)
    blocked();
  const keysResponse=await getKeys(issuer+"/.well-known/jwks",{
    redirect:"error",signal:AbortSignal.timeout(5000),
  });
  if (!keysResponse.ok) blocked();
  const bundle=await keysResponse.json();
  if (!Array.isArray(bundle.keys) || bundle.keys.length>40) blocked();
  const matches=bundle.keys.filter(k=>k?.kid===header.kid&&k.kty==="RSA"&&
    (!k.alg||k.alg==="RS256")&&(!k.use||k.use==="sig"));
  if (matches.length!==1) blocked();
  const key=await crypto.subtle.importKey("jwk", matches[0],
    {name:"RSASSA-PKCS1-v1_5",hash:"SHA-256"},false,["verify"]);
  if (!await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, decode(s),
    new TextEncoder().encode(h+"."+p))) blocked();
}

export function verifyOidc(token, boundary, getKeys=fetch, now=Math.floor(Date.now()/1000), fixture=false) {
  const scope = fixture === true ? {...expected, aud:fixtureAudience,
    workflow_ref:repository + "/.github/workflows/qa-operational-oidc-fixture.yml@" + ref} : expected;
  return verifyScoped(token, boundary, scope, subject, null, getKeys, now);
}

export function verifyOperationalOidc(token, boundary, mode, getKeys=fetch, now=Math.floor(Date.now()/1000)) {
  if (mode!=="reserve" && mode!=="claim") blocked();
  const environment=mode==="reserve" ? "qa-emissao-autorizacao-v2" : "qa-emissao-assinatura-v2";
  const scope={iss:issuer,aud:"atrio-qa-operational-"+mode+"-v2",repository,
    repository_id:repoId,repository_owner_id:ownerId,actor:owner,actor_id:ownerId,
    event_name:"workflow_dispatch",ref:"refs/heads/main",run_attempt:"1",runner_environment:"github-hosted",
    workflow_ref:repository+"/.github/workflows/qa-emissao-qa-autorizada.yml@refs/heads/main",
    job_workflow_ref:repository+"/.github/workflows/qa-single-signing-candidate.yml@refs/heads/main",
    job_workflow_sha:boundary.QA_WORKFLOW_SHA};
  const subjects=new Set(["repo:"+repository+":environment:"+environment,
    "repo:"+owner+"@"+ownerId+"/atrio-catolico-android@"+repoId+":environment:"+environment]);
  return verifyScoped(token,boundary,scope,subjects,environment,getKeys,now);
}

export async function probe(request, env, verify=verifyOidc) {
  const url=new URL(request.url);
  if (request.method!=="GET" || url.pathname!=="/v2/probe" || url.search)
    return clean(404,{error:"NOT_FOUND"});
  const auth=request.headers.get("Authorization");
  if (!auth || !auth.startsWith("Bearer ")) return clean(401,{error:"UNAUTHORIZED"});
  try {
    await verify(auth.slice(7), env);
  } catch {
    return clean(403,{error:"FORBIDDEN"});
  }
  if (env.QA_MODE!=="probe-only") return clean(503,{error:"CLOSED"});
  try {
    const state=await env.LEDGER.prepare(
      "SELECT (SELECT COUNT(*) FROM qa_reservations) AS reservations,"+
      "(SELECT COUNT(*) FROM qa_signing_claims) AS signing_claims"
    ).first();
    if (state?.reservations!==0 || state?.signing_claims!==0)
      return clean(503,{error:"PROBE_CLOSED"});
    return clean(200,{ok:true,mode:"read-only",reservations:0,signing_claims:0});
  } catch {
    return clean(503,{error:"PROBE_CLOSED"});
  }
}
export default { fetch(request, env) { return probe(request, env); } };

/** Only for the protected rehearsal workflow. Its audiences cannot authorize live writes. */
export function verifyProtectedRehearsalOidc(token, boundary, mode, getKeys=fetch, now=Math.floor(Date.now()/1000)) {
  if (mode!=="reserve" && mode!=="claim") blocked();
  const environment=mode==="reserve"?"qa-emissao-autorizacao-v2":"qa-emissao-assinatura-v2";
  const scope={iss:issuer,aud:"atrio-qa-rehearsal-"+mode+"-v2",repository,
    repository_id:repoId,repository_owner_id:ownerId,actor:owner,actor_id:ownerId,
    event_name:"workflow_dispatch",ref:"refs/heads/main",run_attempt:"1",runner_environment:"github-hosted",
    workflow_ref:repository+"/.github/workflows/qa-v2-ensaio-final.yml@refs/heads/main"};
  const subjects=new Set(["repo:"+repository+":environment:"+environment,
    "repo:"+owner+"@"+ownerId+"/atrio-catolico-android@"+repoId+":environment:"+environment]);
  return verifyScoped(token,boundary,scope,subjects,environment,getKeys,now);
}
