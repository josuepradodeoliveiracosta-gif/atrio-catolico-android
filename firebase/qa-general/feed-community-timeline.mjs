// Trusted, read-only discovery. The Android client retrieves each post again
// with the viewer's Firestore identity; this endpoint never returns post data.
import {createCipheriv, createDecipheriv, randomBytes} from 'node:crypto';

const idPattern = /^[A-Za-z0-9_-]{1,128}$/;
const limit = 20;
const scan = 60;
const ttl = 5 * 60 * 1000;
const denied = () => Object.assign(Error('timeline_unavailable'), {status: 403});
const invalid = () => Object.assign(Error('timeline_restart'), {status: 400});
const idsValid = values => values.every(x => typeof x === 'string' && idPattern.test(x));

function encode(key, uid, position, now) {
  const iv = randomBytes(12);
  const cipher = createCipheriv('aes-256-gcm', key, iv);
  cipher.setAAD(Buffer.from('atrio-community-timeline-v1'));
  const value = Buffer.from(JSON.stringify({uid, position, until: now + ttl}));
  return Buffer.concat([iv, cipher.update(value), cipher.final(), cipher.getAuthTag()]).toString('base64url');
}

function decode(key, uid, token, now) {
  if (typeof token !== 'string' || !/^[A-Za-z0-9_-]{40,700}$/.test(token)) throw invalid();
  try {
    const bytes = Buffer.from(token, 'base64url');
    if (bytes.toString('base64url') !== token) throw invalid();
    const decipher = createDecipheriv('aes-256-gcm', key, bytes.subarray(0, 12));
    decipher.setAAD(Buffer.from('atrio-community-timeline-v1'));
    decipher.setAuthTag(bytes.subarray(-16));
    const value = JSON.parse(Buffer.concat([decipher.update(bytes.subarray(12, -16)), decipher.final()]));
    const p = value.position;
    if (value.uid !== uid || !Number.isSafeInteger(value.until) || value.until <= now || value.until > now + ttl ||
        !p || !idsValid([p.id]) || !Number.isSafeInteger(p.seconds) || p.seconds < 0 ||
        !Number.isInteger(p.nanoseconds) || p.nanoseconds < 0 || p.nanoseconds >= 1e9) throw invalid();
    return p;
  } catch { throw invalid(); }
}

export function createCommunityTimelineStore(db, {FieldPath, Timestamp}) {
  if (!db || typeof db.runTransaction !== 'function') throw Error('timeline_store_required');
  return async ({uid, emailVerified}, after) => db.runTransaction(async tx => {
    const [setting, verification] = await tx.getAll(db.doc('app_config/community_feed'),
      db.doc('app_config/email_verification'));
    const cfg = setting.data();
    const email = verification.data();
    if (cfg?.communityTimelineEnabled !== true || (cfg.enabled !== true && cfg.forumRetired !== true) ||
        (email?.enabled === true && email.version === '2026-11-v1' && !emailVerified)) throw denied();

    let q = db.collection('feed_posts')
      .where('destination', '==', 'timeline').where('published', '==', true)
      .where('format', '==', 'post').where('audience', '==', 'community')
      .orderBy('createdAt', 'desc').orderBy(FieldPath.documentId(), 'asc')
      .select('authorUid', 'createdAt').limit(scan + 1);
    if (after) q = q.startAfter(new Timestamp(after.seconds, after.nanoseconds), after.id);
    const rows = (await tx.get(q)).docs;
    const candidates = rows.slice(0, scan);
    const authors = [...new Set(candidates.map(d => d.get('authorUid')).filter(a => a !== uid && idsValid([a])))];
    const blockPaths = authors.flatMap(a => ['users/' + uid + '/blockedMembers/' + a, 'users/' + a + '/blockedMembers/' + uid]);
    const blocking = blockPaths.length ? await tx.getAll(...blockPaths.map(p => db.doc(p))) : [];
    const blocked = new Set(authors.filter((_, index) => blocking[index * 2]?.exists || blocking[index * 2 + 1]?.exists));
    const ids = [];
    let index = 0;
    for (; index < candidates.length && ids.length < limit; index++) {
      const doc = candidates[index];
      const author = doc.get('authorUid');
      const when = doc.get('createdAt');
      if (idsValid([doc.id, author]) && Number.isSafeInteger(when?.seconds) && when.seconds >= 0 && !blocked.has(author)) {
        ids.push(doc.id);
      }
    }
    // Advance across filtered documents without returning their ID or timestamp.
    const tail = index < rows.length ? candidates[index - 1] : null;
    const time = tail?.get('createdAt');
    return {ids, next: tail && idsValid([tail.id]) && Number.isSafeInteger(time?.seconds) && time.seconds >= 0
      ? {id: tail.id, seconds: time.seconds, nanoseconds: time.nanoseconds} : null};
  }, {readOnly: true});
}

export function createCommunityTimelineHandler({enabled = false, verifyIdToken, authorizedPage, cursorKey, clock = Date.now}) {
  if (enabled && (!Buffer.isBuffer(cursorKey) || cursorKey.length !== 32 ||
      typeof verifyIdToken !== 'function' || typeof authorizedPage !== 'function')) {
    throw Error('timeline_not_configured');
  }
  const respond = (status, body) => Response.json(body, {status, headers: {'Cache-Control':'private, no-store'}});
  return async request => {
    if (!enabled || request.method !== 'GET' || new URL(request.url).pathname !== '/v1/feed/community-timeline') {
      return respond(404, {error:'not_found'});
    }
    try {
      const header = request.headers.get('authorization') || '';
      const token = /^Bearer ([A-Za-z0-9_.-]{1,8192})$/.exec(header)?.[1];
      if (!token) throw denied();
      let claims;
      try { claims = await verifyIdToken(token, true); } catch { throw denied(); }
      if (!idsValid([claims?.uid])) throw denied();
      const query = new URL(request.url).searchParams;
      if ([...query.keys()].some(k => k !== 'cursor') || query.getAll('cursor').length > 1) throw invalid();
      const now = clock();
      const uid = claims.uid;
      const after = query.has('cursor') ? decode(cursorKey, uid, query.get('cursor'), now) : null;
      const page = await authorizedPage({uid, emailVerified: claims.email_verified === true}, after);
      if (!Array.isArray(page?.ids) || page.ids.length > limit || !idsValid(page.ids)) throw Error('timeline_page_invalid');
      return respond(200, {ids:[...new Set(page.ids)], cursor:page.next ? encode(cursorKey, uid, page.next, now) : null});
    } catch (e) {
      return e?.status === 400 ? respond(400, {error:'restart'}) :
        e?.status === 403 ? respond(403, {error:'unavailable'}) : respond(503, {error:'unavailable'});
    }
  };
}
