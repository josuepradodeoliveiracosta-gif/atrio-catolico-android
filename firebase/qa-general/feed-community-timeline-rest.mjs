// Same discovery contract as the SDK emulator, with a dedicated QA-only REST adapter.
import {Buffer} from 'node:buffer';
import {createCommunityTimelineHandler} from './feed-community-timeline.mjs';

const PROJECT = 'atrio-catolico-qa-general';
const ROOT = 'projects/' + PROJECT + '/databases/(default)/documents';
const FIRESTORE = 'https://firestore.googleapis.com/v1/' + ROOT;
const ID = /^[A-Za-z0-9_-]{1,128}$/;
const unavailable = () => Error('qa_timeline_unavailable');
const denied = () => Object.assign(unavailable(), {status:403});
const string = (doc, key) => doc?.fields?.[key]?.stringValue;
const flag = (doc, key) => doc?.fields?.[key]?.booleanValue === true;
const path = (value, prefix) => typeof value === 'string' && value.startsWith(ROOT + '/' + prefix);

async function json(fetcher, url, options, max = 96_000, omitDenied = false) {
  const response = await fetcher(url, {
    ...options, redirect:'error', signal:AbortSignal.timeout(3500),
  });
  if (!response.ok) {
    await response.body?.cancel();
    if (omitDenied && response.status === 403) return null;
    if (response.status === 401 || response.status === 403) throw denied();
    throw unavailable();
  }
  if (!response.body) throw unavailable();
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
const PAGE = 20;
const PILOT_FIELDS = ['enabled','forumRetired','communityTimelineEnabled','communityTimelinePilotMembers','communityTimelinePilotUntil'];
const readAccess = token => ({method:'GET',headers:{Authorization:'Bearer ' + token}});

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
    const cursor = Buffer.from(env.TIMELINE_QA_CURSOR_KEY ?? '', 'base64url');
    if (cursor.length !== 32 || cursor.toString('base64url') !== env.TIMELINE_QA_CURSOR_KEY ||
        env.TIMELINE_QA_GOOGLE_CREDENTIAL || env.TIMELINE_QA_FIREBASE_KEY ||
        env.GOOGLE_APPLICATION_CREDENTIALS) return null;
    return {members,cursor};
  } catch { return null; }
}

// Decoding only rejects obviously wrong inputs. Authenticity/authorization
// come from forwarding the ORIGINAL token to Firestore Security Rules.
function tokenShape(cfg, token, now) {
  const parts = token.split('.');
  if (parts.length !== 3 || parts.some(x => !/^[A-Za-z0-9_-]+$/.test(x))) throw denied();
  const header = JSON.parse(Buffer.from(parts[0], 'base64url').toString('utf8'));
  const claims = JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8'));
  if (header.alg !== 'RS256' || claims.aud !== PROJECT || claims.iss !== 'https://securetoken.google.com/' + PROJECT ||
      !cfg.members.includes(claims.sub) || !Number.isSafeInteger(claims.auth_time) ||
      !Number.isSafeInteger(claims.exp) || claims.exp <= now || claims.auth_time > now ||
      claims.firebase?.tenant != null || claims.firebase?.sign_in_provider !== 'password') throw denied();
  return claims.sub;
}

function memberNames(config) {
  const values = config?.fields?.communityTimelinePilotMembers?.arrayValue?.values;
  return Array.isArray(values) ? values.map(x => x.stringValue) : [];
}

export function createRestTimelineStore({fetcher, token, allowedMembers, clock=Date.now}) {
  const configMask = PILOT_FIELDS.map(f => 'mask.fieldPaths=' + f).join('&');
  return {
    async confirmPilot() {
      const cfg = await json(fetcher,FIRESTORE + '/app_config/community_feed?' + configMask,readAccess(token),16_000);
      const members = memberNames(cfg);
      const until = timestamp(cfg?.fields?.communityTimelinePilotUntil?.timestampValue);
      if (!until || until.seconds * 1000 <= clock() || until.seconds * 1000 > clock() + 2 * 3600 * 1000 ||
          !flag(cfg,'communityTimelineEnabled') || (!flag(cfg,'enabled') && !flag(cfg,'forumRetired')) ||
          members.length !== allowedMembers.length || !allowedMembers.every(uid=>members.includes(uid))) throw denied();
    },
    async page(after) {
      const lists = await Promise.all(allowedMembers.map(async author => {
        const structuredQuery = {
          select:{fields:[{fieldPath:'authorUid'},{fieldPath:'createdAt'}]},
          from:[{collectionId:'feed_posts'}],
          where:{compositeFilter:{op:'AND',filters:[
            field('published','EQUAL',{booleanValue:true}),
            field('destination','EQUAL',text('timeline')),
            field('format','EQUAL',text('post')),
            field('audience','EQUAL',text('community')),
            field('authorUid','EQUAL',text(author)),
          ]}},
          orderBy:[{field:{fieldPath:'createdAt'},direction:'DESCENDING'},{field:{fieldPath:'__name__'},direction:'DESCENDING'}],
          limit:PAGE+1,
        };
        if (after) structuredQuery.startAt = {before:false,values:[
          {timestampValue:timestampString(after)},{referenceValue:ROOT + '/feed_posts/' + after.id},
        ]};
        // 403 is intentional for a blocked author. Never try a privileged
        // account or a more permissive query when Security Rules say no.
        const result = await json(fetcher,FIRESTORE + ':runQuery',post({structuredQuery},token),32_000,true);
        if (result === null) return [];
        if (!Array.isArray(result) || result.length > PAGE+3 || result.some(row=>row.error)) throw unavailable();
        return result.filter(x=>x.document).map(({document:d}) => {
          if (!path(d.name,'feed_posts/')) throw unavailable();
          const id = d.name.slice((ROOT + '/feed_posts/').length);
          const time = timestamp(d.fields?.createdAt?.timestampValue);
          if (!ID.test(id) || string(d,'authorUid') !== author || !time) throw unavailable();
          return {id,...time};
        });
      }));
      const candidates=lists.flat().sort((a,b)=>b.seconds-a.seconds || b.nanoseconds-a.nanoseconds ||
        (a.id < b.id ? 1 : a.id > b.id ? -1 : 0));
      const next=candidates.length>PAGE ? candidates[PAGE-1] : null;
      return {ids:candidates.slice(0,PAGE).map(p=>p.id),next};
    },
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
    let store;
    return createCommunityTimelineHandler({
      enabled:true,clock,cursorKey:cfg.cursor,
      verifyIdToken:async token => {
        const uid=tokenShape(cfg,token,Math.floor(clock()/1000));
        store=createRestTimelineStore({fetcher,token,allowedMembers:cfg.members,clock});
        await store.confirmPilot();
        // Each subsequent query still enforces the caller's actual Firestore
        // auth and email verification. This uid only binds the encrypted cursor.
        return {uid};
      },
      authorizedPage:async (_viewer,after) => {
        const result = await store.page(after);
        // If the pilot was disabled while paging, send no references.
        await store.confirmPilot();
        return result;
      },
    })(request);
  }};
}
