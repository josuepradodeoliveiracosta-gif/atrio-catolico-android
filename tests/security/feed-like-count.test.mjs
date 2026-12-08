import {strict as assert} from 'node:assert';
import {readFileSync} from 'node:fs';
import {assertFails, assertSucceeds, initializeTestEnvironment} from '@firebase/rules-unit-testing';
import {collection, doc, getDocFromServer, getDocsFromServer, serverTimestamp, setDoc} from 'firebase/firestore';
import {initializeApp, deleteApp} from 'firebase-admin/app';
import {getFirestore} from 'firebase-admin/firestore';
import {reconcileFeedLike, importFeedLikes} from '../../functions/feed-like-count.cjs';
import {reconcilePrayerNotice} from '../../functions/feed-prayer.cjs';

const projectId = 'demo-atrio-v11';
if (process.env.FIRESTORE_EMULATOR_HOST !== '127.0.0.1:8089') {
  throw new Error('Use only the local Firestore emulator on port 8089');
}
const env = await initializeTestEnvironment({
  projectId, firestore: {host: '127.0.0.1', port: 8089,
    rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8')},
});
const adminApp = initializeApp({projectId}, 'feed-like-count');
const admin = getFirestore(adminApp);
const alice = env.authenticatedContext('lacos-alice').firestore();
const bob = env.authenticatedContext('lacos-bob').firestore();
const guest = env.unauthenticatedContext().firestore();
const uid = 'lacos-alice';
const postId = 'lacos-test-post';
const post = 'feed_posts/' + postId;
const metric = post + '/metrics/engagement';
const action = `feed_post_actions/${uid}/items/${postId}`;
const bobAction = `feed_post_actions/lacos-bob/items/${postId}`;
const config = admin.doc('app_config/community_feed');
const read = (db, path) => getDocFromServer(doc(db, path));
const like = (db, path, liked) =>
  setDoc(doc(db, path), {liked, updatedAt: serverTimestamp()}, {merge: true});

try {
  await config.set({enabled: true, likeCountsReady: false});
  await admin.doc(post).set({format: 'post', published: true, destination: 'channel', authorUid: 'lacos-bob'});
  await assertSucceeds(like(alice, action, true));
  await assertFails(read(bob, action));
  await assertFails(read(bob, metric));
  await importFeedLikes(admin);
  await importFeedLikes(admin);
  await config.update({likeCountsReady: true, lacosActivityEnabled: true, lacosPrayerEnabled: true});
  const other = `feed_posts/${postId}-empty`;
  await admin.doc(other).set({format: 'post', published: true, destination: 'channel', authorUid: 'lacos-bob'});
  assert.equal((await assertSucceeds(read(alice, other + '/metrics/engagement'))).exists(), false);
  assert.equal((await assertSucceeds(read(bob, metric))).get('likeCount'), 1);
  await assertFails(read(guest, metric));
  await assertFails(getDocsFromServer(collection(bob, post + '/metrics')));
  await assertFails(read(alice, post + '/like_projection/' + uid));
  await assertFails(setDoc(doc(bob, metric), {likeCount: 900}));
  assert.equal((await admin.doc(metric).get()).get('likeCount'), 1);

  await Promise.all([like(alice, action, true), like(bob, bobAction, true)]);
  await Promise.all([
    reconcileFeedLike(admin, uid, postId),
    reconcileFeedLike(admin, 'lacos-bob', postId),
    reconcileFeedLike(admin, uid, postId),
  ]);
  assert.equal((await read(alice, metric)).get('likeCount'), 2);
  assert.equal((await read(bob, 'feed_notices/lacos-bob/items/likes:' + postId)).exists(), false,
    'a migração não deve notificar');
  const request = post + '/prayer_request/current';
  const prayer = post + '/prayers/lacos-alice';
  const prayerBody = () => ({createdAt: serverTimestamp()});
  await assertFails(setDoc(doc(alice, request), prayerBody()));
  await assertFails(setDoc(doc(alice, prayer), prayerBody()));
  await assertSucceeds(setDoc(doc(bob, request), prayerBody()));
  await assertFails(setDoc(doc(alice, post + '/prayers/lacos-bob'), prayerBody()));
  await assertSucceeds(setDoc(doc(alice, prayer), prayerBody()));
  await assertFails(setDoc(doc(alice, prayer), prayerBody()));
  await assertFails(read(bob, prayer));
  await assertFails(getDocsFromServer(collection(bob, post + '/prayers')));
  await assertFails(read(guest, request));
  await Promise.all([reconcilePrayerNotice(admin, postId, uid), reconcilePrayerNotice(admin, postId, uid)]);
  const prayerNotice = 'feed_notices/lacos-bob/items/prayers:' + postId;
  const prayerActivity = (await assertSucceeds(read(bob, prayerNotice))).data();
  assert.deepEqual(Object.keys(prayerActivity).sort(), ['createdAt', 'kind', 'postId', 'read']);
  assert.equal(prayerActivity.kind, 'prayer');
  await assertFails(read(alice, prayerNotice));
  await setDoc(doc(bob, prayerNotice), {read: true}, {merge: true});
  await reconcilePrayerNotice(admin, postId, uid);
  assert.equal((await read(bob, prayerNotice)).get('read'), true, 'retry não reabre aviso');

  await like(alice, action, false);
  await Promise.all([reconcileFeedLike(admin, uid, postId), reconcileFeedLike(admin, uid, postId)]);
  assert.equal((await read(bob, metric)).get('likeCount'), 1);
  await like(bob, bobAction, false);
  await reconcileFeedLike(admin, 'lacos-bob', postId);
  assert.equal((await read(alice, metric)).get('likeCount'), 0);

  await like(alice, action, true);
  await Promise.all([reconcileFeedLike(admin, uid, postId, true), reconcileFeedLike(admin, uid, postId, true)]);
  const notice = 'feed_notices/lacos-bob/items/likes:' + postId;
  const activity = (await assertSucceeds(read(bob, notice))).data();
  assert.deepEqual(Object.keys(activity).sort(), ['createdAt', 'kind', 'postId', 'read']);
  await assertFails(read(alice, notice));
  assert.equal(activity.kind, 'likes');
  await like(alice, action, false);
  await reconcileFeedLike(admin, uid, postId, true);
  await admin.doc('users/lacos-bob/blockedMembers/lacos-alice').set({uid});
  await assertFails(read(alice, metric));
  await assertFails(read(alice, post));
  await assertFails(read(alice, request));
  assert.equal((await read(bob, metric)).get('likeCount'), 0);
  await admin.doc('users/lacos-bob/blockedMembers/lacos-alice').delete();
  await admin.doc(post).update({destination: 'timeline'});
  await assertFails(read(alice, metric));
  await admin.doc(post).update({published: false});
  await assertFails(read(bob, metric));
  assert.equal((await admin.doc(metric).get()).get('likeCount'), 0);
  console.log('OK: migração, concorrência, deduplicação, zero e permissões do contador editorial');
} finally {
  await env.clearFirestore();
  await env.cleanup();
  await admin.terminate();
  await deleteApp(adminApp);
}
