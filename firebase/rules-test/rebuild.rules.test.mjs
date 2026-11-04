import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { readFileSync } from 'node:fs';
import { test, before, after } from 'node:test';
import { doc, getDoc, setDoc, updateDoc, collection, getDocs, query, where } from 'firebase/firestore';

let env;
before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-mav',
    firestore: { rules: readFileSync(new URL('../../firestore.rules', import.meta.url), 'utf8'), host: '127.0.0.1', port: 8080 },
  });
  await env.withSecurityRulesDisabled(async ctx => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users/off'), { role: 'OFFICER', fullName: 'Officer' });
    await setDoc(doc(db, 'users/a'), { role: 'CUSTOMER', fullName: 'A' });
    await setDoc(doc(db, 'users/b'), { role: 'CUSTOMER', fullName: 'B' });
    await setDoc(doc(db, 'identityProfiles/a'), { ownerUid: 'a', status: 'VERIFIED' });
    await setDoc(doc(db, 'biometricStatuses/a'), { ownerUid: 'a', status: 'NOT_ENROLLED', requestedAt: null, enrolledAt: null });
    await setDoc(doc(db, 'biometricPrivate/a'), { embedding: [0.1, 0.2], imageUri: 'private' });
    await setDoc(doc(db, 'branches/hcm-1'), { name: 'MAV Bank Q1', address: 'Quận 1, TP.HCM', latitude: 10.7731, longitude: 106.7033 });
    for (const path of ['accounts/one', 'accounts/two', 'savings/s1', 'loans/l1', 'transactions/t1', 'notifications/n1']) {
      await setDoc(doc(db, path), { ownerUid: 'a', balanceMinor: 100, principalMinor: 100, outstandingMinor: 100, read: false });
    }
  });
});
after(async () => env?.cleanup());
const as = uid => env.authenticatedContext(uid).firestore();

test('customer owns reads, officer reads summary, private biometric material denied to everyone', async () => {
  await assertSucceeds(getDoc(doc(as('a'), 'identityProfiles/a')));
  await assertFails(getDoc(doc(as('b'), 'identityProfiles/a')));
  await assertSucceeds(getDoc(doc(as('off'), 'biometricStatuses/a')));
  await assertFails(getDoc(doc(as('off'), 'biometricPrivate/a')));
  await assertFails(getDoc(doc(as('a'), 'biometricPrivate/a')));
  await assertFails(getDocs(collection(as('off'), 'biometricPrivate')));
});

test('officer cannot inject biometric material into summary or identity', async () => {
  await assertFails(setDoc(doc(as('off'), 'biometricStatuses/b'), { ownerUid: 'b', status: 'NOT_ENROLLED', embedding: [1] }));
  await assertFails(updateDoc(doc(as('off'), 'biometricStatuses/a'), { status: 'ENROLLED' }));
  await assertSucceeds(updateDoc(doc(as('off'), 'biometricStatuses/a'), { status: 'PENDING' }));
  await assertFails(updateDoc(doc(as('off'), 'identityProfiles/a'), { imageUrl: 'x' }));
  await assertFails(setDoc(doc(as('off'), 'users/c'), { role: 'CUSTOMER', fullName: 'C', faceEmbeddingBlob: 'x' }));
  await assertFails(setDoc(doc(as('off'), 'identityProfiles/c'), { ownerUid: 'c', status: 'PENDING', faceTemplateV2: 'x' }));
});

test('two checking accounts are visible to owner, money writes denied', async () => {
  await assertSucceeds(getDocs(query(collection(as('a'), 'accounts'), where('ownerUid', '==', 'a'))));
  await assertFails(getDocs(collection(as('a'), 'accounts')));
  await assertFails(getDoc(doc(as('b'), 'accounts/one')));
  await assertFails(updateDoc(doc(as('a'), 'accounts/one'), { balanceMinor: 999 }));
  await assertFails(updateDoc(doc(as('off'), 'loans/l1'), { outstandingMinor: 0 }));
  await assertFails(setDoc(doc(as('a'), 'transactions/cash'), { ownerUid: 'a', type: 'COUNTER_WITHDRAWAL' }));
});

test('officer request is scoped; customer can only mark own notification read', async () => {
  await assertSucceeds(setDoc(doc(as('off'), 'enrollmentRequests/r1'), { ownerUid: 'a', officerUid: 'off', status: 'OPEN' }));
  await assertFails(setDoc(doc(as('a'), 'enrollmentRequests/r2'), { ownerUid: 'a', officerUid: 'off', status: 'OPEN' }));
  await assertSucceeds(getDoc(doc(as('a'), 'enrollmentRequests/r1')));
  await assertFails(getDoc(doc(as('b'), 'enrollmentRequests/r1')));
  await assertSucceeds(updateDoc(doc(as('a'), 'notifications/n1'), { read: true }));
  await assertFails(updateDoc(doc(as('a'), 'notifications/n1'), { title: 'forged' }));
});

test('officer can edit public customer fields and rates but customer cannot', async () => {
  await assertSucceeds(updateDoc(doc(as('off'), 'users/a'), { phone: '0900000000' }));
  await assertFails(updateDoc(doc(as('a'), 'users/a'), { role: 'OFFICER' }));
  await assertSucceeds(updateDoc(doc(as('off'), 'identityProfiles/a'), { status: 'VERIFIED' }));
  await assertFails(updateDoc(doc(as('a'), 'identityProfiles/a'), { status: 'VERIFIED' }));
  await assertSucceeds(setDoc(doc(as('off'), 'interestRates/12'), { termMonths: 12, annualPercent: 5.2 }));
  await assertFails(setDoc(doc(as('a'), 'interestRates/6'), { termMonths: 6, annualPercent: 7 }));
  await assertFails(setDoc(doc(as('off'), 'interestRates/1'), { termMonths: 1, annualPercent: 99 }));
});

test('signed-in users can read branches but cannot change locations', async () => {
  await assertSucceeds(getDocs(collection(as('a'), 'branches')));
  await assertSucceeds(getDoc(doc(as('off'), 'branches/hcm-1')));
  await assertFails(setDoc(doc(as('a'), 'branches/forged'), { name: 'Fake', address: 'X', latitude: 0, longitude: 0 }));
  await assertFails(updateDoc(doc(as('off'), 'branches/hcm-1'), { latitude: 0 }));
});
