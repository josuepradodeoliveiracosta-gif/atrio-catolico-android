/**
 * Autorização do apoio ao desenvolvedor.
 * Somente Firestore Emulator; não altera dados ou regras de produção.
 */
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {initializeTestEnvironment, assertFails, assertSucceeds} from '@firebase/rules-unit-testing';
import {collection, doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, serverTimestamp, writeBatch} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'demo-atrio-v11',
  firestore: {host: '127.0.0.1', port: 8089, rules: readFileSync('firestore.rules', 'utf8')}
});
const founder = env.authenticatedContext('founder-support-test').firestore();
const other = env.authenticatedContext('other-support-test').firestore();
const admin = env.authenticatedContext('admin-support-test').firestore();
const anon = env.unauthenticatedContext().firestore();
const key = 'app_config/developer_support';
const auditKey = 'app_config/developer_support_audit';
const support = (pixKey = 'chave-apenas-para-teste') => ({
  enabled: true, pixKey, bankName: '', agency: '', account: '',
  message: 'Apoie voluntariamente o desenvolvimento do Átrio'
});
const audit = (updatedBy = 'founder-support-test') => ({updatedBy, updatedAt: serverTimestamp()});
function publish(db, data = support(), metadata = audit()) {
  const batch = writeBatch(db);
  batch.set(doc(db, key), data);
  batch.set(doc(db, auditKey), metadata);
  return batch.commit();
}
async function assertUnchanged(db, action) {
  const before = await Promise.all([getDoc(doc(db,key)), getDoc(doc(db,auditKey))]);
  await assertFails(action());
  const after = await Promise.all([getDoc(doc(db,key)), getDoc(doc(db,auditKey))]);
  assert.deepEqual(after.map(x => x.data()), before.map(x => x.data()));
}
let checks = 0;
async function check(label, run) { await run(); console.log('PASS APOIO', label); checks++; }

try {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'app_config/founder'), {uid: 'founder-support-test'});
    await setDoc(doc(db, 'admins/founder-support-test'), {enabled: true});
    await setDoc(doc(db, 'admins/admin-support-test'), {enabled: true});
  });
  await check('configuração ausente abre o estado vazio para membro autenticado', async () => {
    assert.equal((await assertSucceeds(getDoc(doc(other,key)))).exists(), false);
  });
  await check('documento legado com metadados não é legível por membros', async () => {
    await env.withSecurityRulesDisabled(ctx => setDoc(doc(ctx.firestore(),key), {...support(),...audit()}));
    await assertFails(getDoc(doc(other,key)));
    await assertFails(getDoc(doc(admin,key)));
    await assertSucceeds(getDoc(doc(founder,key)));
  });
  await check('membro e administrador não fundador não alteram publicação nem auditoria', async () => {
    await assertUnchanged(founder, () => publish(other));
    await assertUnchanged(founder, () => publish(admin));
  });
  await check('fundador não grava publicação sem registro privado no mesmo lote', () =>
    assertUnchanged(founder, () => setDoc(doc(founder,key), support())));
  await check('fundador normaliza legado e escreve metadados apenas no documento privado', async () => {
    await assertSucceeds(publish(founder));
    const publicView = await assertSucceeds(getDoc(doc(other,key)));
    assert.deepEqual(publicView.data(), support());
    const privateView = await assertSucceeds(getDoc(doc(founder,auditKey)));
    assert.equal(privateView.data().updatedBy, 'founder-support-test');
    assert.ok(privateView.data().updatedAt);
  });
  await check('membro, administrador não fundador e anônimo não leem a última edição', async () => {
    for (const db of [other,admin,anon]) await assertFails(getDoc(doc(db,auditKey)));
  });
  await check('anônimo não lê dados de apoio', () => assertFails(getDoc(doc(anon,key))));
  await check('ninguém pode enumerar app_config', () => assertFails(getDocs(collection(founder,'app_config'))));
  await check('outro administrador não consegue editar', () =>
    assertUnchanged(founder, () => updateDoc(doc(admin,key), {message:'Alteração não autorizada'})));
  await check('membro comum não consegue editar', () =>
    assertUnchanged(founder, () => updateDoc(doc(other,key), {pixKey:'chave-invalida'})));
  await check('chave ou banco são necessários ao ativar divulgação', () =>
    assertUnchanged(founder, () => publish(founder, support(''))));
  await check('banco incompleto é proibido', () =>
    assertUnchanged(founder, () => publish(founder, {...support(''),bankName:'Banco',agency:'123'})));
  await check('metadados e outros campos extras não entram no documento público', async () => {
    await assertUnchanged(founder, () => publish(founder, {...support(),...audit()}));
    await assertUnchanged(founder, () => publish(founder, {...support(),emailPrivado:'dado-sintetico'}));
  });
  await check('fundador não atribui a ação a outro usuário', () =>
    assertUnchanged(founder, () => publish(founder, support(), audit('other-support-test'))));
  await check('não é permitido manter dados bancários quando a divulgação está desligada', () =>
    assertUnchanged(founder, () => publish(founder, {...support(),enabled:false})));
  await check('fundador pode ocultar apoio apagando os dados publicados', async () => {
    const disabled = {...support(''),enabled:false,message:''};
    await assertSucceeds(publish(founder, disabled));
    assert.deepEqual((await assertSucceeds(getDoc(doc(other,key)))).data(), disabled);
  });
  await check('documento público não pode ser excluído pelo cliente', () =>
    assertUnchanged(founder, () => deleteDoc(doc(founder,key))));
  await check('fundador perde a edição e o acesso privado ao perder autorização admin', async () => {
    await env.withSecurityRulesDisabled(ctx =>
      setDoc(doc(ctx.firestore(), 'admins/founder-support-test'), {enabled:false})
    );
    await assertFails(publish(founder));
    await assertFails(getDoc(doc(founder,auditKey)));
  });
  console.log(`OK: ${checks} verificações de autorização da seção Apoie o desenvolvedor`);
} finally { await env.cleanup(); }
