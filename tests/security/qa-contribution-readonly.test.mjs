import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {after, before, test} from 'node:test';
import {assertFails, assertSucceeds, initializeTestEnvironment} from '@firebase/rules-unit-testing';
import {collection, doc, getDocFromServer, getDocsFromServer, setDoc} from 'firebase/firestore';
import {accounts} from '../../firebase/qa-geral-celular/fixtures.mjs';

const projectId = 'demo-atrio-v11';
const base = readFileSync(new URL('../../firebase/qa-geral-celular/firestore.rules', import.meta.url), 'utf8');
const fragment = readFileSync(new URL('../../firebase/qa-geral-celular/contribution-readonly.rules.fragment', import.meta.url), 'utf8');
const anchor = '    match /{document=**} {';
assert.equal(base.split(anchor).length, 2);
assert.ok(!base.includes('/contribution_progress/'));

const host = '127.0.0.1', port = 8089;
const [alice, bob] = accounts;
let env;
const reading = (db, path) => getDocFromServer(doc(db, path));
const paths = [
  ['contribution_progress/' + alice.uid, {points: {conversation: 20}}],
  ['contribution_highlight_settings/' + alice.uid, {track: 'conversation'}],
  ['contribution_public/' + alice.uid, {track: 'conversation', level: 1}],
  ['contribution_config/feed_rollout', {}],
];
const session = (account, options = {}) => env.authenticatedContext(account.uid,
  {email: account.email, email_verified: true, ...options}).firestore();

before(async () => {
  const original = await initializeTestEnvironment({projectId, firestore: {host, port, rules: base}});
  try {
    const db = original.authenticatedContext(alice.uid, {email: alice.email, email_verified: true}).firestore();
    await assertFails(reading(db, paths[0][0]));
  } finally {
    await original.cleanup();
  }
  env = await initializeTestEnvironment({
    projectId, firestore: {host, port, rules: base.replace(anchor, fragment + anchor)}
  });
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async context => {
    const db = context.firestore();
    await Promise.all(paths.map(([p, fields]) => setDoc(doc(db, p), fields)));
  });
});
after(async () => { if (env) await env.cleanup(); });

test('perfil QA consegue ler progresso, seleção, projeção e estado de ativação', async () => {
  const db = session(alice);
  for (const [path, fields] of paths) assert.deepEqual((await assertSucceeds(reading(db, path))).data(), fields);
  // Ausência de progresso permite ao app mostrar trilhas a zero, sem criar pontuação.
  const absent = await assertSucceeds(reading(session(bob), 'contribution_progress/' + bob.uid));
  assert.equal(absent.exists(), false);
});

test('somente o titular lê a pontuação e a seleção privadas', async () => {
  const db = session(bob);
  for (const [path] of paths.slice(0, 2)) await assertFails(reading(db, path));
  assert.equal((await assertSucceeds(reading(db, paths[2][0]))).get('level'), 1);
  await assertFails(reading(db, 'contribution_public/nao-pertence-ao-qa'));
});

test('conta externa, não verificada ou anônima não lê nenhuma das quatro rotas', async () => {
  const denied = [env.unauthenticatedContext().firestore(), session(alice, {email_verified: false}),
    env.authenticatedContext('externo', {email: alice.email, email_verified: true}).firestore()];
  for (const db of denied) for (const [path] of paths) await assertFails(reading(db, path));
});

test('nenhum cliente lista, grava ou altera as rotas; o estado fica igual', async () => {
  const db = session(alice);
  for (const [path, original] of paths) {
    await assertFails(getDocsFromServer(collection(db, path.split('/')[0])));
    await assertFails(setDoc(doc(db, path), {points: {conversation: 999}}));
    assert.deepEqual((await reading(db, path)).data(), original);
  }
  await assertFails(reading(db, 'contribution_config/outro'));
});
