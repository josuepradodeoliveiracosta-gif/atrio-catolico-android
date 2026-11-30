import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {
  initializeTestEnvironment, assertFails, assertSucceeds
} from '@firebase/rules-unit-testing';
import {
  collection, getDocs, doc, setDoc, getDoc, updateDoc, deleteDoc, deleteField, serverTimestamp, writeBatch
} from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'demo-atrio-v11',
  firestore: {
    host: '127.0.0.1',
    port: 8089,
    rules: readFileSync('firestore.rules', 'utf8')
  }
});
const owner = env.authenticatedContext('profile-v3-owner').firestore();
const visitor = env.authenticatedContext('profile-v3-visitor').firestore();
const anonymous = env.unauthenticatedContext().firestore();
const ownerPath = 'profiles/profile-v3-owner';
const preferencesPath = 'users/profile-v3-owner/private/preferences';
const v3Path = 'users/profile-v3-owner/private/profile_v3';
const publicPath = 'public_profiles/profile-v3-owner';

const profileData = {
  displayName: 'Pessoa de teste',
  createdAt: serverTimestamp()
};
const preferences = {
  interests: ['Oração', 'Formação'],
  participation: '',
  city: '',
  parish: '',
  consentVersion: 'cadastro-v2-2026-11',
  consentAt: serverTimestamp(),
  updatedAt: serverTimestamp()
};
const details = {
  saint: 'Santa Teresinha',
  devotionPhrase: 'Fazer o simples com amor.',
  ageBand: '25–34',
  maritalStatus: 'Casado(a)',
  visibleFields: ['saint', 'ageBand'],
  publicInterests: ['Oração'],
  consentVersion: 'perfil-v3-2026-11',
  consentAt: serverTimestamp(),
  updatedAt: serverTimestamp()
};

try {
  await env.clearFirestore();
  await assertSucceeds(setDoc(doc(owner, ownerPath), profileData));
  await assertSucceeds(setDoc(doc(owner, preferencesPath), preferences));
  await assertSucceeds(setDoc(doc(owner, v3Path), details));
  const joinedAt = (await assertSucceeds(getDoc(doc(owner, ownerPath)))).data().createdAt;
  const visible = {
    displayName: profileData.displayName,
    bio: '',
    joinedAt,
    updatedAt: serverTimestamp(),
    saint: 'Santa Teresinha',
    devotionPhrase: 'Fazer o simples com amor.',
    ageBand: '25–34',
    interests: ['Oração']
  };
  await assertSucceeds(setDoc(doc(owner, publicPath), visible));
  const publicView = (await assertSucceeds(getDoc(doc(visitor, publicPath)))).data();
  assert.deepEqual(publicView.interests, ['Oração']);
  assert.equal(publicView.ageBand, '25–34');
  assert.equal(publicView.maritalStatus, undefined);
  assert.equal(publicView.city, undefined);
  assert.equal(publicView.dateOfBirth, undefined);

  // Matriz de acesso: negar enumeração, leituras privadas e adulteração por terceiros.
  await assertSucceeds(getDoc(doc(owner, ownerPath)));
  await assertSucceeds(getDoc(doc(owner, preferencesPath)));
  await assertSucceeds(getDoc(doc(owner, v3Path)));
  for (const outsider of [visitor, anonymous]) {
    for (const path of [ownerPath, preferencesPath, v3Path, 'users/profile-v3-owner/private/account']) {
      await assertFails(getDoc(doc(outsider, path)));
    }
    for (const path of ['profiles', 'public_profiles', 'users/profile-v3-owner/private']) {
      await assertFails(getDocs(collection(outsider, path)));
    }
    await assertFails(setDoc(doc(outsider, publicPath), visible));
    await assertFails(deleteDoc(doc(outsider, publicPath)));
  }
  await assertFails(getDoc(doc(anonymous, publicPath)));
  const blockPath = 'users/profile-v3-owner/blockedMembers/profile-v3-visitor';
  await assertSucceeds(setDoc(doc(owner, blockPath), {createdAt: serverTimestamp()}));
  await assertSucceeds(getDoc(doc(owner, blockPath)));
  for (const outsider of [visitor, anonymous]) {
    await assertFails(getDoc(doc(outsider, blockPath)));
    await assertFails(getDocs(collection(outsider, 'users/profile-v3-owner/blockedMembers')));
    await assertFails(deleteDoc(doc(outsider, blockPath)));
  }
  await assertSucceeds(deleteDoc(doc(owner, blockPath)));
  await assertFails(getDoc(doc(visitor, v3Path)));
  await assertFails(updateDoc(doc(owner, v3Path), {
    dateOfBirth: '1994-02-03', ageBand: '34'
  }));
  await assertFails(updateDoc(doc(owner, publicPath), {
    maritalStatus: 'Casado(a)', updatedAt: serverTimestamp()
  }));
  await assertFails(updateDoc(doc(owner, publicPath), {
    ageBand: '34', updatedAt: serverTimestamp()
  }));
  await assertFails(updateDoc(doc(owner, publicPath), {
    interests: ['Oração', 'Formação', 'Comunidade', 'Notícias católicas'],
    updatedAt: serverTimestamp()
  }));
  await assertFails(updateDoc(doc(owner, preferencesPath), {
    interests: ['Formação'],
    consentAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  }));


  // Regressão: titular oculta no privado, mas visitante não pode continuar
  // vendo o valor antigo no documento público.
  const incomplete = {...details, visibleFields: ['ageBand'],
    consentAt: serverTimestamp(), updatedAt: serverTimestamp()};
  await assertFails(setDoc(doc(owner, v3Path), incomplete));
  assert.equal((await assertSucceeds(getDoc(doc(visitor, publicPath)))).data().saint,
    'Santa Teresinha');
  const staleBatch = writeBatch(owner);
  staleBatch.set(doc(owner, v3Path), incomplete);
  staleBatch.set(doc(owner, publicPath), {
    ...visible, updatedAt: serverTimestamp()
  });
  await assertFails(staleBatch.commit());
  // Também não se pode retirar o valor privado mantendo a publicação antiga.
  await assertFails(setDoc(doc(owner, v3Path), {
    ...details, saint: '', visibleFields: ['ageBand'],
    consentAt: serverTimestamp(), updatedAt: serverTimestamp()
  }));
  // Uma publicação parcial não pode omitir campo ainda autorizado no privado.
  await assertFails(setDoc(doc(owner, publicPath), {
    displayName: profileData.displayName, bio: '', joinedAt,
    updatedAt: serverTimestamp(), ageBand: '25–34'
  }));

  const privateUpdate = {
    ...details,
    visibleFields: [],
    publicInterests: [],
    consentAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  const batch = writeBatch(owner);
  batch.set(doc(owner, v3Path), privateUpdate);
  batch.set(doc(owner, publicPath), {
    displayName: profileData.displayName,
    bio: '',
    joinedAt,
    updatedAt: serverTimestamp()
  });
  await assertSucceeds(batch.commit());
  const hidden = (await assertSucceeds(getDoc(doc(visitor, publicPath)))).data();
  assert.equal(hidden.saint, undefined);
  assert.equal(hidden.devotionPhrase, undefined);
  assert.equal(hidden.ageBand, undefined);
  assert.equal(hidden.maritalStatus, undefined);
  assert.equal(hidden.interests, undefined);
  await assertSucceeds(updateDoc(doc(owner, preferencesPath), {
    interests: ['Formação'],
    consentAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  }));

  const noConsent = {
    ...privateUpdate,
    consentVersion: 'old-version',
    consentAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  };
  await assertFails(setDoc(doc(owner, v3Path), noConsent));
  // Consentimento oculto ainda existe. Republicar de forma coerente para
  // testar a retirada integral com todos os cinco campos presentes.
  await assertSucceeds(setDoc(doc(owner, preferencesPath), preferences));
  const republish = writeBatch(owner);
  republish.set(doc(owner, v3Path), {...details, visibleFields: [
    'saint', 'ageBand', 'maritalStatus'
  ]});
  republish.set(doc(owner, publicPath), {...visible, maritalStatus: details.maritalStatus});
  await assertSucceeds(republish.commit());
  const preservedProfile = (await getDoc(doc(owner, ownerPath))).data();
  const preservedPreferences = (await getDoc(doc(owner, preferencesPath))).data();
  const preservedPublic = (await getDoc(doc(visitor, publicPath))).data();
  await assertFails(deleteDoc(doc(visitor, v3Path)));
  await assertFails(deleteDoc(doc(owner, v3Path)));
  const partialWithdrawal = writeBatch(owner);
  partialWithdrawal.delete(doc(owner, v3Path));
  partialWithdrawal.update(doc(owner, publicPath), {
    saint: deleteField(), updatedAt: serverTimestamp()
  });
  await assertFails(partialWithdrawal.commit());
  const unpublishTogether = writeBatch(owner);
  unpublishTogether.delete(doc(owner, v3Path));
  unpublishTogether.delete(doc(owner, publicPath));
  await assertFails(unpublishTogether.commit());
  const renameTogether = writeBatch(owner);
  renameTogether.delete(doc(owner, v3Path));
  renameTogether.update(doc(owner, ownerPath), {displayName: 'Outro nome'});
  renameTogether.set(doc(owner, publicPath), {
    displayName: 'Outro nome', bio: '', joinedAt, updatedAt: serverTimestamp()
  });
  await assertFails(renameTogether.commit());
  assert.deepEqual((await getDoc(doc(visitor, publicPath))).data(), preservedPublic);
  assert.equal((await getDoc(doc(owner, v3Path))).exists(), true);

  const withdrawal = writeBatch(owner);
  withdrawal.delete(doc(owner, v3Path));
  withdrawal.update(doc(owner, publicPath), {
    saint: deleteField(), devotionPhrase: deleteField(), ageBand: deleteField(),
    maritalStatus: deleteField(), interests: deleteField(), updatedAt: serverTimestamp()
  });
  await assertSucceeds(withdrawal.commit());
  assert.equal((await getDoc(doc(owner, v3Path))).exists(), false);
  assert.deepEqual((await getDoc(doc(owner, ownerPath))).data(), preservedProfile);
  assert.deepEqual((await getDoc(doc(owner, preferencesPath))).data(), preservedPreferences);
  const {updatedAt, ...publicAfter} = (await getDoc(doc(visitor, publicPath))).data();
  assert.deepEqual(publicAfter, {displayName: profileData.displayName, bio: '', joinedAt});
  assert.ok(updatedAt);
  await assertFails(updateDoc(doc(owner, publicPath), {
    saint: details.saint, updatedAt: serverTimestamp()
  }));

  // Um titular que nunca publicou pode excluir o privado sem criar projeção.
  await assertSucceeds(deleteDoc(doc(owner, publicPath)));
  await assertSucceeds(setDoc(doc(owner, v3Path), details));
  await assertSucceeds(deleteDoc(doc(owner, v3Path)));
  assert.equal((await getDoc(doc(visitor, publicPath))).exists(), false);
  console.log('PASS PROFILE V3 private fields, consent, projection and atomic withdrawal');
} finally {
  await env.cleanup();
}
