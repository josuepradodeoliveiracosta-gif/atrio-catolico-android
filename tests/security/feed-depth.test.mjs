import {strict as assert} from 'node:assert';
import {readFileSync} from 'node:fs';
import {assertFails, assertSucceeds, initializeTestEnvironment} from '@firebase/rules-unit-testing';
import {collection, deleteDoc, deleteField, doc, getDocFromServer, getDocsFromServer,
  serverTimestamp, setDoc, updateDoc, writeBatch} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'demo-atrio-v11',
  firestore: {host: '127.0.0.1', port: 8089,
    rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8')},
});
const author = env.authenticatedContext('depth-author').firestore();
const reader = env.authenticatedContext('depth-reader').firestore();
const friend = env.authenticatedContext('depth-friend').firestore();
const admin = env.authenticatedContext('depth-admin').firestore();
const anon = env.unauthenticatedContext().firestore();
const channel = 'feed_posts/depth-channel';
const timeline = 'feed_posts/depth-timeline';
const extension = '/extensions/depth';
const config = enabled => env.withSecurityRulesDisabled(c =>
  setDoc(doc(c.firestore(), 'app_config/community_feed'), {enabled: true, depthEnabled: enabled}));
const post = (destination, extra = {}) => ({authorUid: 'depth-author', destination,
  format: 'post', body: 'Resumo', published: true, createdAt: serverTimestamp(), ...extra});
const depth = revision => ({title: 'Um título', body: 'Um texto completo.', revision, minutes: 1});
const parentFields = revision => ({depthRevision: revision, depthMinutes: 1});
const removeFields = () => ({depthRevision: deleteField(), depthMinutes: deleteField()});
const create = (path, destination, rev, content = depth(rev), extra = {}) => writeBatch(author)
  .set(doc(author, path), post(destination, {...parentFields(rev), ...extra}))
  .set(doc(author, path + extension), content).commit();
const revise = (db, path, rev, content = depth(rev), extra = {}) => writeBatch(db)
  .update(doc(db, path), {...parentFields(rev), ...extra})
  .set(doc(db, path + extension), content).commit();
const read = (db, path) => getDocFromServer(doc(db, path));
async function unfiltered(path) {
  let snapshot;
  await env.withSecurityRulesDisabled(async c => { snapshot = await read(c.firestore(), path); });
  return snapshot;
}
const report = revision => ({reporterUid: 'depth-reader', targetUid: 'depth-author',
  targetId: 'depth-channel', targetType: 'depth', commentId: '', depthRevision: revision,
  status: 'pending', reason: 'Texto fictício denunciado', title: 'Um título', body: 'Um texto completo.',
  createdAt: serverTimestamp()});
const removeAsAdmin = reportId => writeBatch(admin)
  .update(doc(admin, channel), removeFields()).delete(doc(admin, channel + extension))
  .update(doc(admin, 'feed_reports', reportId), {status: 'reviewed', resolution: 'depthRemoved',
    reviewedBy: 'depth-admin', reviewedAt: serverTimestamp()}).commit();

try {
  await config(false);
  await env.withSecurityRulesDisabled(async c => {
    const db = c.firestore();
    await setDoc(doc(db, 'feed_channels/depth-author'), {name: 'Canal fictício'});
    await setDoc(doc(db, 'admins/depth-admin'), {enabled: true});
    await setDoc(doc(db, 'feed_friendships/depth-author/feed_friendship_edges/depth-friend'), {status: 'accepted'});
  });
  await assertFails(create(channel, 'channel', 'r1'));
  assert.equal((await unfiltered(channel)).exists(), false);
  await assertSucceeds(setDoc(doc(author, 'feed_posts/depth-old'), post('timeline')));
  await config(true);
  await assertFails(setDoc(doc(reader, 'app_config/community_feed'), {enabled: true, depthEnabled: false}));
  await assertFails(setDoc(doc(author, channel), post('channel', parentFields('r1'))));
  await assertFails(create(channel, 'channel', 'r1', depth('outro')));
  await assertFails(create(channel, 'channel', 'r1', {...depth('r1'), body: '    '}));
  await assertFails(create(channel, 'channel', 'r1', {...depth('r1'), body: 'a'.repeat(6001)}));
  await assertFails(create(channel, 'channel', 'r1', depth('r1'), {format: 'question', title: 'Questão?'}));
  assert.equal((await unfiltered(channel + extension)).exists(), false);
  await assertSucceeds(create(channel, 'channel', 'r1'));
  await assertSucceeds(create(timeline, 'timeline', 'r1'));
  assert.equal((await assertSucceeds(read(reader, channel))).get('body'), 'Resumo');
  assert.equal((await assertSucceeds(read(reader, channel))).get('depthMinutes'), 1);
  assert.equal((await assertSucceeds(read(friend, timeline + extension))).get('body'), 'Um texto completo.');
  await assertFails(read(anon, channel + extension));
  await assertFails(read(reader, timeline + extension));
  await assertFails(getDocsFromServer(collection(reader, channel + '/extensions')));
  await assertFails(revise(reader, channel, 'r2'));
  await assertFails(revise(author, channel, 'r2', depth('r2'), {body: 'Não pode mudar o post'}));
  await assertFails(updateDoc(doc(author, channel), parentFields('r2')));
  await assertFails(setDoc(doc(author, channel + extension), depth('r2')));
  await assertFails(deleteDoc(doc(author, channel + extension)));
  for (const [uid, target] of [['depth-author','depth-reader'], ['depth-reader','depth-author']]) {
    const block = `users/${uid}/blockedMembers/${target}`;
    await env.withSecurityRulesDisabled(c => setDoc(doc(c.firestore(), block), {createdAt: serverTimestamp()}));
    await assertFails(read(reader, channel + extension));
    await env.withSecurityRulesDisabled(c => deleteDoc(doc(c.firestore(), block)));
  }
  await assertFails(setDoc(doc(reader, 'feed_reports/depth-incorrect'), {...report('r1'), body: 'Incorreto'}));
  await assertFails(setDoc(doc(reader, 'feed_reports/depth-wrong-version'), report('r0')));
  await assertSucceeds(setDoc(doc(reader, 'feed_reports/depth-stale'), report('r1')));
  await assertSucceeds(revise(author, channel, 'r2'));
  await assertFails(removeAsAdmin('depth-stale'));
  assert.equal((await unfiltered(channel + extension)).get('revision'), 'r2');
  await assertSucceeds(setDoc(doc(reader, 'feed_reports/depth-current'), report('r2')));
  await assertSucceeds(removeAsAdmin('depth-current'));
  assert.equal((await assertSucceeds(read(reader, channel))).get('body'), 'Resumo');
  assert.equal((await unfiltered(channel + extension)).exists(), false);
  assert.equal((await unfiltered('feed_reports/depth-current')).get('resolution'), 'depthRemoved');

  await assertSucceeds(revise(author, 'feed_posts/depth-old', 'added'));
  await assertSucceeds(writeBatch(author).update(doc(author, 'feed_posts/depth-old'), removeFields())
    .delete(doc(author, 'feed_posts/depth-old' + extension)).commit());
  await assertFails(read(author, 'feed_posts/depth-old' + extension));
  await config(false);
  await assertFails(read(friend, timeline + extension));
  assert.equal((await assertSucceeds(read(friend, timeline))).get('body'), 'Resumo');
  assert.equal((await unfiltered(timeline + extension)).get('revision'), 'r1');
  await config(true);
  await assertSucceeds(updateDoc(doc(author, timeline), {published: false}));
  await assertFails(read(friend, timeline + extension));
  console.log('Aprofundar: publicação, leitura, revogação, moderação e desligamento aprovados.');
} finally {
  await env.cleanup();
}
