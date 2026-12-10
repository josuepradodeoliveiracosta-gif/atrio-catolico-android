// Same discovery contract as the SDK emulator, with a dedicated QA-only REST adapter.
import {Buffer} from 'node:buffer';
import {createPrivateKey, sign} from 'node:crypto';
import {createCommunityTimelineHandler} from './feed-community-timeline.mjs';

const PROJECT = 'atrio-catolico-qa-general';
const ROOT = 'projects/' + PROJECT + '/databases/(default)/documents';
const GOOGLE_TOKEN = 'https://oauth2.googleapis.com/token';
const FIRESTORE = 'https://firestore.googleapis.com/v1/' + ROOT;
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const KEY = /^[A-Za-z0-9_-]{35,100}$/;
const unavailable = () => Error('qa_timeline_unavailable');
const denied = () => Object.assign(unavailable(), {status:403});
const string = (doc, key) => doc?.fields?.[key]?.stringValue;
const flag = (doc, key) => doc?.fields?.[key]?.booleanValue === true;
const path = (value, prefix) => typeof value === 'string' && value.startsWith(ROOT + '/' + prefix);
const encode = value => Buffer.from(JSON.stringify(value)).toString('base64url');

async function json(fetcher, url, options, max = 96_000) {
  const response = await fetcher(url, {
    ...options, redirect:'error', signal:AbortSignal.timeout(3500),
  });
  if (!response.ok || !response.body) throw unavailable();
  const reader = response.body.getReader();
  const decoder = new TextDecoder('utf-8', {fatal:true});
  let data = '', size = 0;
  try {
    for (;;) {
      const {value, done} = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > max) { await reader.cancel(); throw unavailable(); }
      data += decoder.decode(value, {stream:true});
    }
    return JSON.parse(data + decoder.decode());
  } finally { reader.releaseLock(); }
}

const post = (body, token) => ({
  method:'POST', headers:{'Content-Type':'application/json', ...(token ? {Authorization:'Bearer ' + token} : {})},
  body:JSON.stringify(body),
});
function timestamp(value) {
  const m = /^(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)(?:\.(\d{1,9}))?Z$/.exec(value ?? '');
  if (!m) return null;
  const seconds = Date.parse(m[1] + 'Z') / 1000;
  return Number.isSafeInteger(seconds) && seconds >= 0
    ? {seconds, nanoseconds:Number((m[2] ?? '').padEnd(9, '0'))} : null;
}
function timestampString({seconds, nanoseconds}) {
  return new Date(seconds * 1000).toISOString().replace(/\.000Z$/, '.' + String(nanoseconds).padStart(9, '0') + 'Z');
}

const field = (fieldPath, op, value) => ({fieldFilter:{field:{fieldPath},op,value}});
const text = value => ({stringValue:value});
const settingsNames = [ROOT + '/app_config/community_feed', ROOT + '/app_config/email_verification'];

function parseConfig(env, now) {
  if (env.TIMELINE_QA_ENABLED !== 'true') return null;
  try {
    const begin = Date.parse(env.TIMELINE_QA_START);
    const end = Date.parse(env.TIMELINE_QA_END);
    if (!(begin <= now && now < end && end - begin <= 2 * 3600 * 1000)) return null;
    const parsedMembers = JSON.parse(env.TIMELINE_QA_MEMBERS ?? '[]');
    if (!Array.isArray(parsedMembers)) return null;
    const members = [...new Set(parsedMembers)];
    if (members.length < 2 || members.length > 4 || !members.every(x => typeof x === 'string' && ID.test(x))) return null;
    const credential = JSON.parse(env.TIMELINE_QA_GOOGLE_CREDENTIAL ?? 'null');
    const cursor = Buffer.from(env.TIMELINE_QA_CURSOR_KEY ?? '', 'base64url');
    if (credential?.type !== 'service_account' || credential.project_id !== PROJECT ||
        credential.client_email !== 'timeline-qa-reader@' + PROJECT + '.iam.gserviceaccount.com' ||
        credential.token_uri !== GOOGLE_TOKEN || !/^[0-9a-f]{40}$/.test(credential.private_key_id) ||
        cursor.length !== 32 || cursor.toString('base64url') !== env.TIMELINE_QA_CURSOR_KEY ||
        !KEY.test(env.TIMELINE_QA_FIREBASE_KEY ?? '')) return null;
    return {members, credential, cursor, key:env.TIMELINE_QA_FIREBASE_KEY};
  } catch { return null; }
}

async function verifiedUser(fetcher, cfg, token, now) {
  const parts = token.split('.');
  if (parts.length !== 3 || parts.some(x => !/^[A-Za-z0-9_-]+$/.test(x))) throw denied();
  const claims = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8'));
  if (claims.aud !== PROJECT || claims.iss !== 'https://securetoken.google.com/' + PROJECT ||
      !cfg.members.includes(claims.sub) || !Number.isSafeInteger(claims.auth_time) ||
      !Number.isSafeInteger(claims.exp) || claims.exp <= now || claims.auth_time > now ||
      claims.firebase?.tenant != null || claims.firebase?.sign_in_provider !== 'password') throw denied();
  const payload = await json(fetcher, 'https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=' + cfg.key,
    post({idToken:token}), 20_000);
  const member = payload.users?.length === 1 ? payload.users[0] : null;
  const validSince = Number(member?.validSince);
  if (member?.localId !== claims.sub || member.disabled === true || !Number.isSafeInteger(validSince) ||
      validSince > claims.auth_time) throw denied();
  return {uid:member.localId,email_verified:member.emailVerified === true};
}

async function readCredential(fetcher, credential, now) {
  const value = encode({alg:'RS256',typ:'JWT',kid:credential.private_key_id}) + '.' +
    encode({iss:credential.client_email,aud:GOOGLE_TOKEN,scope:'https://www.googleapis.com/auth/datastore',iat:now,exp:now + 300});
  const assertion = value + '.' + sign('RSA-SHA256',Buffer.from(value),createPrivateKey(credential.private_key)).toString('base64url');
  const parsed = await json(fetcher, GOOGLE_TOKEN, {
    method:'POST',headers:{'Content-Type':'application/x-www-form-urlencoded'},
    body:new URLSearchParams({grant_type:'urn:ietf:params:oauth:grant-type:jwt-bearer',assertion}),
  }, 12_000);
  if (parsed.token_type !== 'Bearer' || typeof parsed.access_token !== 'string' || !parsed.access_token) throw unavailable();
  return parsed.access_token;
}

function requestedDocuments(response, names) {
  if (!Array.isArray(response)) throw unavailable();
  const docs = new Map();
  for (const row of response) {
    const name = row.found?.name ?? row.missing;
    if (name === undefined && Object.hasOwn(row, 'transaction')) continue;
    if (!names.includes(name) || docs.has(name) || Boolean(row.found) === Boolean(row.missing)) throw unavailable();
    docs.set(name, row.found ?? null);
  }
  if (docs.size !== names.length) throw unavailable();
  return docs;
}

export function createRestTimelineStore({fetcher, token, allowedMembers, clock=Date.now}) {
  const call = (method, body) => json(fetcher, FIRESTORE + ':' + method, post(body,token));
  return async ({uid,emailVerified}, after) => {
    if (!allowedMembers.includes(uid)) throw denied();
    const settings = await call('batchGet', {
      documents:settingsNames, mask:{fieldPaths:['communityTimelineEnabled','enabled','forumRetired','version',
        'communityTimelinePilotMembers','communityTimelinePilotUntil']},
      newTransaction:{readOnly:{}},
    });
    const tx = Array.isArray(settings) && settings[0]?.transaction;
    if (typeof tx !== 'string' || !tx) throw unavailable();
    const docs = requestedDocuments(settings,settingsNames);
    const [feed,verification] = settingsNames.map(n => docs.get(n));
    const configuredMembers = feed?.fields?.communityTimelinePilotMembers?.arrayValue?.values;
    const until = timestamp(feed?.fields?.communityTimelinePilotUntil?.timestampValue);
    if (!Array.isArray(configuredMembers) || configuredMembers.length !== allowedMembers.length ||
        !allowedMembers.every(uid => configuredMembers.some(value => value.stringValue === uid)) ||
        !until || until.seconds * 1000 <= clock() || until.seconds * 1000 > clock() + 2 * 3600 * 1000) throw denied();
    if (!flag(feed,'communityTimelineEnabled') || (!flag(feed,'enabled') && !flag(feed,'forumRetired')) ||
        (flag(verification,'enabled') && string(verification,'version') === '2026-11-v1' && !emailVerified)) throw denied();
    const structuredQuery = {
      select:{fields:[{fieldPath:'authorUid'},{fieldPath:'createdAt'}]},
      from:[{collectionId:'feed_posts'}],
      where:{compositeFilter:{op:'AND',filters:[
        field('published','EQUAL',{booleanValue:true}),
        field('destination','EQUAL',text('timeline')),
        field('format','EQUAL',text('post')),
        field('audience','EQUAL',text('community')),
        field('authorUid','IN',{arrayValue:{values:allowedMembers.map(text)}}),
      ]}},
      orderBy:[{field:{fieldPath:'createdAt'},direction:'DESCENDING'},{field:{fieldPath:'__name__'},direction:'DESCENDING'}],
      limit:25,
    };
    if (after) structuredQuery.startAt = {before:false,values:[
      {timestampValue:timestampString(after)},{referenceValue:ROOT + '/feed_posts/' + after.id},
    ]};
    const raw = await call('runQuery',{structuredQuery,transaction:tx});
    if (!Array.isArray(raw) || raw.length > 27) throw unavailable();
    const candidates = raw.filter(x => x.document).map(({document:d}) => {
      if (!path(d.name,'feed_posts/')) throw unavailable();
      const id = d.name.slice((ROOT + '/feed_posts/').length);
      const author = string(d,'authorUid');
      const time = timestamp(d.fields?.createdAt?.timestampValue);
      if (!ID.test(id) || !allowedMembers.includes(author) || !time) throw unavailable();
      return {id,author,...time};
    });
    const others = [...new Set(candidates.map(p => p.author).filter(a => a !== uid))];
    const pair = author => [ROOT + '/users/' + uid + '/blockedMembers/' + author,
      ROOT + '/users/' + author + '/blockedMembers/' + uid];
    const clients = others.flatMap(pair);
    const blocks = clients.length ? requestedDocuments(await call('batchGet',{
      documents:clients, mask:{fieldPaths:['blockedAt']}, transaction:tx,
    }),clients) : new Map();
    const ids = [];
    let i = 0;
    for (; i < candidates.length && ids.length < 20; i++) {
      const p = candidates[i];
      if (p.author === uid || pair(p.author).every(n => blocks.get(n) === null)) ids.push(p.id);
    }
    const next = i < candidates.length || candidates.length === 25 ? candidates[i-1] : null;
    return {ids,next:next && {id:next.id,seconds:next.seconds,nanoseconds:next.nanoseconds}};
  };
}

export function createQaWorker({fetcher=fetch, clock=Date.now} = {}) {
  return {async fetch(request,env) {
    const disabled = () => Response.json({error:'not_found'},{status:404,headers:{'Cache-Control':'private, no-store'}});
    const cfg = parseConfig(env,clock());
    if (!cfg || request.method !== 'GET' || new URL(request.url).pathname !== '/v1/feed/community-timeline') return disabled();
    const limiter = env.TIMELINE_QA_RATE;
    if (typeof limiter?.limit !== 'function') return disabled();
    const limited = await limiter.limit({key:'timeline-qa-pilot'}).catch(() => null);
    if (!limited?.success) return Response.json({error:'unavailable'},{status:429,headers:{'Cache-Control':'private, no-store'}});
    return createCommunityTimelineHandler({
      enabled:true, clock, cursorKey:cfg.cursor,
      verifyIdToken:token => verifiedUser(fetcher,cfg,token,Math.floor(clock()/1000)),
      authorizedPage:async (viewer,after) => {
        const oauth = await readCredential(fetcher,cfg.credential,Math.floor(clock()/1000));
        return createRestTimelineStore({fetcher,token:oauth,allowedMembers:cfg.members,clock})(viewer,after);
      },
    })(request);
  }};
}
