import {strict as assert} from 'node:assert';
import {readFileSync} from 'node:fs';
import {assertFails, assertSucceeds, initializeTestEnvironment} from '@firebase/rules-unit-testing';
import {collection, deleteDoc, doc, getDocFromServer, getDocsFromServer, runTransaction, setDoc} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'demo-atrio-v11',
  firestore: {host: '127.0.0.1', port: 8089,
    rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8')},
});
const a = env.authenticatedContext('liturgy-daily-a').firestore();
const twin = env.authenticatedContext('liturgy-daily-a').firestore();
const b = env.authenticatedContext('liturgy-daily-b').firestore();
const anon = env.unauthenticatedContext().firestore();
const uid = 'liturgy-daily-a';
const ref = (db, owner = uid) => doc(db, `users/${owner}/private/daily_liturgy_feed`);
const flag = (dailyLiturgyEnabled, enabled = true) => env.withSecurityRulesDisabled(c =>
  setDoc(doc(c.firestore(), 'app_config/community_feed'), {enabled, dailyLiturgyEnabled}));
async function stored(owner = uid) {
  let data;
  await env.withSecurityRulesDisabled(async c => { data = (await getDocFromServer(ref(c.firestore(), owner))).data(); });
  return data;
}
const day = 20800;
const claim = (db, date, owner = uid) => runTransaction(db, async tx => {
  const target = ref(db, owner);
  const state = await tx.get(target);
  if ((state.get('epochDay') ?? -1) >= date) return false;
  tx.set(target, {epochDay: date});
  return true;
});

try {
  await flag(false);
  await assertFails(getDocFromServer(ref(a)));
  await assertFails(setDoc(ref(a), {epochDay: day}));
  assert.equal(await stored(), undefined);
  await flag(true, false);
  await assertFails(setDoc(ref(a), {epochDay: day}));
  await flag(true);
  await assertFails(getDocFromServer(ref(anon)));
  await assertFails(setDoc(ref(b), {epochDay: day}));
  await assertFails(setDoc(ref(a), {epochDay: day, title: 'dado extra'}));
  await assertFails(setDoc(ref(a), {epochDay: '2026-12-06'}));
  assert.equal(await stored(), undefined);
  const concurrent = await Promise.all([claim(a, day), claim(twin, day)]);
  assert.equal(concurrent.filter(Boolean).length, 1);
  assert.deepEqual(await stored(), {epochDay: day});
  await assertFails(getDocFromServer(ref(b)));
  await assertFails(getDocsFromServer(collection(a, `users/${uid}/private`)));
  await assertFails(deleteDoc(ref(a)));
  await assertFails(setDoc(ref(a), {epochDay: day})); // repetição fora de uma transação
  await assertFails(setDoc(ref(a), {epochDay: day - 1}));
  assert.deepEqual(await stored(), {epochDay: day});
  assert.equal(await assertSucceeds(claim(b, day, 'liturgy-daily-b')), true);
  assert.equal(await assertSucceeds(claim(a, day + 1)), true);
  assert.equal(await assertSucceeds(claim(twin, day + 1)), false);
  assert.deepEqual(await stored('liturgy-daily-b'), {epochDay: day});
  await flag(false);
  await assertFails(getDocFromServer(ref(a)));
  await assertFails(setDoc(ref(a), {epochDay: day + 2}));
  assert.deepEqual(await stored(), {epochDay: day + 1});
  console.log('Liturgia no feed: concorrência, isolamento, avançar a data e desligamento aprovados.');
} finally {
  await flag(false);
  await env.cleanup();
}
