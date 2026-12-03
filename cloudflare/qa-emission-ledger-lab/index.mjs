const ISSUER = 'https://token.actions.githubusercontent.com';
const AUD = 'atrio-qa-emission-ledger-lab-v1';
const HEX = /^[0-9a-f]{40}$/;
const ID = /^[1-9][0-9]{0,19}$/;
const ROUND = /^lab-[0-9a-f]{16}$/;
const fail = () => { throw new Error('DENIED'); };
const decode = s => {
  if (!/^[A-Za-z0-9_-]+$/.test(s)) fail();
  return Uint8Array.from(atob(s.replace(/-/g,'+').replace(/_/g,'/')), c => c.charCodeAt(0));
};
const json = s => JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(decode(s)));
const response = (status, body) => Response.json(body,{status,headers:{'Cache-Control':'no-store'}});
function policy(env) {
  const p = JSON.parse(env.LAB_POLICY);
  if (typeof p.repository !== 'string' || !/^[A-Za-z0-9_.-]+\/[A-Za-z0-9_.-]+$/.test(p.repository) || typeof p.repository_owner_id !== 'string' || !ID.test(p.repository_owner_id) || typeof p.repository_id !== 'string' || !ID.test(p.repository_id)) fail();
  const [owner, repo] = p.repository.split('/');
  const expectedSubject = `repo:${owner}@${p.repository_owner_id}/${repo}@${p.repository_id}:ref:${p.ref}`;
  if (p.mode !== 'lab' || !ROUND.test(p.round) || !HEX.test(p.sha) || !HEX.test(p.candidate_sha) || !HEX.test(p.candidate_tree) || !ID.test(p.repository_id) || !ID.test(p.actor_id) || typeof p.repository !== 'string' || typeof p.actor !== 'string' || !/^refs\/heads\/qa\/emission-d1-lab(?:-[a-z0-9-]+)?$/.test(p.ref) || p.workflow_ref !== `${p.repository}/.github/workflows/qa-emission-d1-lab.yml@${p.ref}` || p.sub !== expectedSubject) fail();
  return p;
}
export async function authenticate(token, p, fetchKeys = fetch, now = Math.floor(Date.now()/1000)) {
  if (typeof token !== 'string' || token.length > 16384) fail();
  const parts = token.split('.');
  if (parts.length !== 3) fail();
  const [h,b,s] = parts;
  const header = json(h), claims = json(b);
  if (header.alg !== 'RS256' || typeof header.kid !== 'string' || header.kid.length > 256 || header.crit || header.jku || header.jwk || header.x5u) fail();
  const r = await fetchKeys(`${ISSUER}/.well-known/jwks`,{redirect:'error',signal:AbortSignal.timeout(5000)});
  if (!r.ok) fail();
  const jwks = await r.json();
  const keys = jwks.keys.filter(k => k.kid === header.kid && k.kty === 'RSA' && (!k.alg || k.alg === 'RS256') && (!k.use || k.use === 'sig'));
  if (keys.length !== 1) fail();
  const key = await crypto.subtle.importKey('jwk',keys[0],{name:'RSASSA-PKCS1-v1_5',hash:'SHA-256'},false,['verify']);
  if (!await crypto.subtle.verify('RSASSA-PKCS1-v1_5',key,decode(s),new TextEncoder().encode(`${h}.${b}`))) fail();
  const expected = {iss:ISSUER,aud:AUD,repository:p.repository,repository_id:p.repository_id,repository_owner_id:p.repository_owner_id,actor:p.actor,actor_id:p.actor_id,ref:p.ref,ref_type:'branch',sub:p.sub,event_name:'workflow_dispatch',workflow_ref:p.workflow_ref,workflow_sha:p.sha,sha:p.sha,run_attempt:'1'};
  for (const [k,v] of Object.entries(expected)) if (claims[k] !== v) fail();
  if (typeof claims.run_id !== 'string' || !ID.test(claims.run_id) || !['iat','nbf','exp'].every(k=>Number.isSafeInteger(claims[k])) || claims.iat > now || claims.nbf > now || claims.exp <= now || claims.exp <= claims.iat || claims.exp-claims.iat > 600 || now-claims.iat > 600) fail();
  return claims.run_id;
}
// HTTP framing may expose a zero-byte POST as a non-null stream.
async function requireEmptyBody(req) {
  const length = req.headers.get('Content-Length');
  if (length !== null && length !== '0') fail();
  if (req.body === null) return;
  const reader = req.body.getReader();
  let timer, complete = false;
  const deadline = new Promise((_, reject) => { timer = setTimeout(() => reject(new Error('DENIED')), 2000); });
  try {
    // Limit both time and empty chunks. Never buffer or parse client data.
    for (let i = 0; i < 8; i++) {
      const {done, value} = await Promise.race([reader.read(), deadline]);
      if (value !== undefined && (!(value instanceof Uint8Array) || value.byteLength !== 0)) fail();
      if (done) { complete = true; return; }
    }
    fail();
  } finally {
    clearTimeout(timer);
    if (!complete) void reader.cancel().catch(() => {});
    reader.releaseLock();
  }
}
export function worker(fetchKeys = fetch) {
  return {async fetch(req, env) {
    const url = new URL(req.url);
    if (url.pathname !== '/v1/lab/reservation' || url.search || !['GET','POST'].includes(req.method)) return response(404,{error:'NOT_FOUND'});
    let p, run;
    try {
      p = policy(env);
      const auth = req.headers.get('Authorization') || '';
      if (!auth.startsWith('Bearer ')) fail();
      run = await authenticate(auth.slice(7),p,fetchKeys);
      // No client-selected round, hashes or identity. All fields come from policy/verified claims.
      await requireEmptyBody(req);
    } catch { return response(403,{error:'DENIED'}); }
    try {
      if (req.method === 'GET') {
        const row = await env.LEDGER.prepare('SELECT round,run_id,workflow_sha,candidate_sha,candidate_tree,receipt FROM lab_reservations WHERE round=? AND run_id=? AND workflow_sha=? AND candidate_sha=? AND candidate_tree=?').bind(p.round,run,p.sha,p.candidate_sha,p.candidate_tree).first();
        return row ? response(200,{state:'reserved',reservation:row}) : response(404,{error:'NOT_FOUND'});
      }
      const row = {round:p.round,run_id:run,workflow_sha:p.sha,candidate_sha:p.candidate_sha,candidate_tree:p.candidate_tree,receipt:crypto.randomUUID()};
      const result = await env.LEDGER.prepare('INSERT INTO lab_reservations(round,run_id,workflow_sha,candidate_sha,candidate_tree,receipt) VALUES(?,?,?,?,?,?)').bind(...Object.values(row)).run();
      if (result.success !== true || result.meta?.changes !== 1) return response(503,{error:'BLOCKED'});
      return response(201,{state:'reserved',reservation:row});
    } catch { return response(409,{error:'BLOCKED'}); }
  }};
}
export default worker();
