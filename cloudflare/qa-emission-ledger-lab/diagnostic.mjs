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
export async function authenticate(token, p, fetchKeys = fetch, now = Math.floor(Date.now()/1000), mark = () => {}) {
  mark('token_shape');
  if (typeof token !== 'string' || token.length > 16384) fail();
  const parts = token.split('.');
  if (parts.length !== 3) fail();
  mark('decode');
  const [h,b,s] = parts;
  const header = json(h), claims = json(b);
  mark('header');
  if (header.alg !== 'RS256' || typeof header.kid !== 'string' || header.kid.length > 256 || header.crit || header.jku || header.jwk || header.x5u) fail();
  mark('jwks_fetch');
  const r = await fetchKeys(`${ISSUER}/.well-known/jwks`,{redirect:'error',signal:AbortSignal.timeout(5000)});
  mark('jwks_status');
  if (!r.ok) fail();
  mark('jwks_json');
  const jwks = await r.json();
  mark('jwks_select');
  const keys = jwks.keys.filter(k => k.kid === header.kid && k.kty === 'RSA' && (!k.alg || k.alg === 'RS256') && (!k.use || k.use === 'sig'));
  if (keys.length !== 1) fail();
  mark('key_import');
  const key = await crypto.subtle.importKey('jwk',keys[0],{name:'RSASSA-PKCS1-v1_5',hash:'SHA-256'},false,['verify']);
  mark('signature');
  if (!await crypto.subtle.verify('RSASSA-PKCS1-v1_5',key,decode(s),new TextEncoder().encode(`${h}.${b}`))) fail();
  const expected = {iss:ISSUER,aud:AUD,repository:p.repository,repository_id:p.repository_id,repository_owner_id:p.repository_owner_id,actor:p.actor,actor_id:p.actor_id,ref:p.ref,ref_type:'branch',sub:p.sub,event_name:'workflow_dispatch',workflow_ref:p.workflow_ref,workflow_sha:p.sha,sha:p.sha,run_attempt:'1'};
  for (const [k,v] of Object.entries(expected)) { mark('claim_' + k); if (claims[k] !== v) fail(); }
  mark('run_and_time');
  if (typeof claims.run_id !== 'string' || !ID.test(claims.run_id) || !['iat','nbf','exp'].every(k=>Number.isSafeInteger(claims[k])) || claims.iat > now || claims.nbf > now || claims.exp <= now || claims.exp <= claims.iat || claims.exp-claims.iat > 600 || now-claims.iat > 600) fail();
  mark('verified');
  return claims.run_id;
}
// Diagnostic-only variant. No D1 binding is required or used.
// Keep the original authentication checks; never return a reservation.
export function diagnostic(fetchKeys = fetch, report = stage => console.log('ATRIO_LAB_DIAG:' + stage)) {
  return {async fetch(req, env) {
    const url = new URL(req.url);
    if (url.pathname !== '/v1/lab/reservation' || url.search || !['GET','POST'].includes(req.method)) return response(404,{error:'NOT_FOUND'});
    if (req.method === 'POST') return response(403,{error:'DENIED'});
    let stage = 'policy';
    try {
      const p = policy(env);
      stage = 'diagnostic_window';
      const now = Math.floor(Date.now()/1000);
      if (!Number.isSafeInteger(p.diagnostic_until) || p.diagnostic_until <= now || p.diagnostic_until > now + 900) fail();
      stage = 'bearer';
      const auth = req.headers.get('Authorization') || '';
      if (!auth.startsWith('Bearer ')) fail();
      await authenticate(auth.slice(7),p,fetchKeys,now,v => { stage = v; });
      stage = 'body';
      if (req.body !== null) fail();
      report('AUTHENTICATED');
      return response(503,{error:'BLOCKED'});
    } catch {
      report(stage);
      return response(403,{error:'DENIED'});
    }
  }};
}
export default diagnostic();
