// Test Security Rules (users, accounts, danh bạ, thông báo...) bằng Firestore Emulator: npm install && npm test (cần JDK 21 trở lên). Xem README.md cùng thư mục.
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { readFileSync } from 'node:fs';
import { test, before, after } from 'node:test';
import {
  doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs, query, where, writeBatch, Timestamp,
} from 'firebase/firestore';

// Mặc định đọc firestore.rules ở gốc repo; đặt RULES_PATH để thử file khác
const RULES = process.env.RULES_PATH || new URL('../../firestore.rules', import.meta.url);
let env;

const now = () => Timestamp.now();
const customerDoc = (extra = {}) => ({
  role: 'CUSTOMER', cif: '0012345', fullName: 'A', email: '', phone: '0901234567', nationalId: '079201001234',
  dateOfBirth: '2000-01-01', address: '', status: 'ACTIVE', kycStatus: 'ENROLLED', mustChangePassword: true,
  failedAuthCount: 0, lockedUntil: null, createdAt: now(), createdBy: 'off', ...extra,
});
const checking = (owner, balance = 1000) => ({
  ownerUid: owner, type: 'CHECKING', status: 'ACTIVE', name: 'TK', openedAt: now(), dailyUsed: 0, dailyDate: null,
  perTxnLimit: 50000000, dailyLimit: 100000000, balance,
});

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-mav',
    firestore: { rules: readFileSync(RULES, 'utf8'), host: '127.0.0.1', port: 8080 },
  });
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'users/off'), { role: 'OFFICER', fullName: 'Q', status: 'ACTIVE', createdAt: now() });
    await setDoc(doc(db, 'users/a'), customerDoc());
    await setDoc(doc(db, 'users/b'), customerDoc({ phone: '0912345678', mustChangePassword: false }));
    await setDoc(doc(db, 'accounts/1111111111'), checking('a'));
    await setDoc(doc(db, 'accounts/2222222222'), checking('b'));
    await setDoc(doc(db, 'accountDirectory/1111111111'), { ownerName: 'A', type: 'CHECKING', status: 'ACTIVE', bankCode: 'MAV' });
    await setDoc(doc(db, 'policy/main'), { defaultPerTxnLimit: 500000000, defaultDailyLimit: 1000000000 });
    await setDoc(doc(db, 'interestRates/6'), { termMonths: 6, annualRate: 5.2, updatedBy: 'off', updatedAt: now() });
    await setDoc(doc(db, 'banks/MAV'), { name: 'MAV', shortName: 'MAV', active: true });
    await setDoc(doc(db, 'users/b/notifications/n1'), { type: 'SECURITY_ALERT', title: 't', body: 'b', deepLink: null, read: false, createdAt: now() });
  });
});

after(async () => { await env.cleanup(); });

const as = (uid) => env.authenticatedContext(uid).firestore();
const anon = () => env.unauthenticatedContext().firestore();

test('users: owner reads own, not others; only officer lists', async () => {
  await assertSucceeds(getDoc(doc(as('a'), 'users/a')));
  await assertFails(getDoc(doc(as('a'), 'users/b')));
  await assertFails(getDocs(collection(as('a'), 'users')));
  await assertSucceeds(getDocs(query(collection(as('off'), 'users'), where('role', '==', 'CUSTOMER'))));
  await assertSucceeds(getDoc(doc(as('off'), 'users/a')));
  await assertFails(getDoc(doc(anon(), 'users/a')));
});

test('users: role is immutable, mustChangePassword may only be cleared by the owner', async () => {
  await assertFails(updateDoc(doc(as('a'), 'users/a'), { role: 'OFFICER' }));
  await assertFails(updateDoc(doc(as('b'), 'users/b'), { mustChangePassword: true }));
  await assertFails(updateDoc(doc(as('a'), 'users/a'), { fullName: 'X' }));
  await assertSucceeds(updateDoc(doc(as('b'), 'users/b'), { mustChangePassword: false }));
  await assertSucceeds(updateDoc(doc(as('a'), 'users/a'), { mustChangePassword: false }));
  await assertFails(updateDoc(doc(as('off'), 'users/a'), { role: 'OFFICER' }));
  await assertFails(updateDoc(doc(as('off'), 'users/a'), { fullName: 'X' }));
  await assertSucceeds(updateDoc(doc(as('off'), 'users/a'), { phone: '0909999999', email: 'x@y.z', address: 'z' }));
  await assertFails(updateDoc(doc(as('a'), 'users/b'), { mustChangePassword: false }));
});

test('users: officer creates customers only, customer cannot create users', async () => {
  await assertSucceeds(setDoc(doc(as('off'), 'users/new1'), customerDoc({ createdBy: 'off' })));
  await assertFails(setDoc(doc(as('off'), 'users/new2'), customerDoc({ role: 'OFFICER', createdBy: 'off' })));
  await assertFails(setDoc(doc(as('off'), 'users/new3'), customerDoc({ mustChangePassword: false, createdBy: 'off' })));
  await assertFails(setDoc(doc(as('off'), 'users/new4'), customerDoc({ createdBy: 'someone-else' })));
  await assertFails(setDoc(doc(as('a'), 'users/new5'), customerDoc({ createdBy: 'a' })));
  await assertFails(setDoc(doc(as('a'), 'users/a'), customerDoc({ role: 'OFFICER' })));
  await assertFails(deleteDoc(doc(as('off'), 'users/new1')));
});

test('accounts: owner-only reads; owner query allowed, full scan denied', async () => {
  await assertSucceeds(getDoc(doc(as('a'), 'accounts/1111111111')));
  await assertFails(getDoc(doc(as('a'), 'accounts/2222222222')));
  await assertSucceeds(getDocs(query(collection(as('a'), 'accounts'), where('ownerUid', '==', 'a'))));
  await assertFails(getDocs(collection(as('a'), 'accounts')));
  await assertFails(getDocs(query(collection(as('a'), 'accounts'), where('ownerUid', '==', 'b'))));
  await assertSucceeds(getDocs(collection(as('off'), 'accounts')));
});

test('accounts: clients cannot write balance (T1)', async () => {
  const ref = (uid, n) => doc(as(uid), `accounts/${n}`);
  await assertFails(updateDoc(ref('a', '1111111111'), { balance: 999999999 }));
  await assertFails(updateDoc(ref('off', '1111111111'), { balance: 999999999 }));
  await assertFails(updateDoc(ref('a', '1111111111'), { dailyUsed: 0, balance: 5 }));
  await assertFails(updateDoc(ref('a', '2222222222'), { perTxnLimit: 1000 }));
  await assertFails(deleteDoc(ref('off', '1111111111')));
});

test('accounts: owner sets limits within policy; officer freezes', async () => {
  const ref = doc(as('a'), 'accounts/1111111111');
  await assertSucceeds(updateDoc(ref, { perTxnLimit: 2000000, dailyLimit: 10000000 }));
  await assertFails(updateDoc(ref, { perTxnLimit: 20000000, dailyLimit: 10000000 }));
  await assertFails(updateDoc(ref, { perTxnLimit: 100, dailyLimit: 2000000000 }));
  await assertFails(updateDoc(ref, { perTxnLimit: 0, dailyLimit: 10000000 }));
  await assertSucceeds(updateDoc(doc(as('off'), 'accounts/1111111111'), { status: 'FROZEN' }));
  await assertFails(updateDoc(doc(as('off'), 'accounts/1111111111'), { status: 'CLOSED' }));
  await assertFails(updateDoc(doc(as('a'), 'accounts/1111111111'), { status: 'ACTIVE' }));
});

test('accounts: officer opens accounts with zero balance together with directory entry', async () => {
  const db = as('off');
  const open = async (number, data, withDirectory = true) => {
    const batch = writeBatch(db);
    batch.set(doc(db, `accounts/${number}`), data);
    if (withDirectory) batch.set(doc(db, `accountDirectory/${number}`), { ownerName: 'B', type: data.type, status: 'ACTIVE', bankCode: 'MAV' });
    return batch.commit();
  };
  await assertSucceeds(open('3333333333', checking('b', 0)));
  await assertFails(open('3333333334', checking('b', 5000000)));
  await assertFails(open('3333333335', checking('b', 0), false));
  await assertFails(open('333', checking('b', 0)));
  await assertFails(open('3333333336', { ...checking('b', 0), type: 'SAVING', principal: 5000000 }));
  const { balance: _unused, ...noBalance } = checking('b', 0);
  await assertSucceeds(open('3333333337', { ...noBalance, type: 'SAVING', principal: 0 }));
  await assertSucceeds(open('3333333338', { ownerUid: 'b', type: 'MORTGAGE', status: 'ACTIVE', name: 'v', openedAt: now(), dailyUsed: 0, perTxnLimit: 1, dailyLimit: 1, principal: 850000000, outstanding: 850000000 }));
  const asCustomer = as('a');
  const batch = writeBatch(asCustomer);
  batch.set(doc(asCustomer, 'accounts/4444444444'), checking('a', 0));
  batch.set(doc(asCustomer, 'accountDirectory/4444444444'), { ownerName: 'A', type: 'CHECKING', status: 'ACTIVE', bankCode: 'MAV' });
  await assertFails(batch.commit());
});

test('installments: officer creates, owner reads, others denied', async () => {
  await assertSucceeds(setDoc(doc(as('off'), 'accounts/1111111111/installments/1'), { no: 1 }));
  await assertSucceeds(getDoc(doc(as('a'), 'accounts/1111111111/installments/1')));
  await assertFails(getDoc(doc(as('b'), 'accounts/1111111111/installments/1')));
  await assertFails(setDoc(doc(as('a'), 'accounts/1111111111/installments/2'), { no: 2 }));
  await assertFails(updateDoc(doc(as('off'), 'accounts/1111111111/installments/1'), { no: 5 }));
});

test('accountDirectory: get when signed in, never list', async () => {
  await assertSucceeds(getDoc(doc(as('b'), 'accountDirectory/1111111111')));
  await assertFails(getDocs(collection(as('b'), 'accountDirectory')));
  await assertFails(getDoc(doc(anon(), 'accountDirectory/1111111111')));
  await assertFails(setDoc(doc(as('b'), 'accountDirectory/5555555555'), { ownerName: 'X', type: 'CHECKING', status: 'ACTIVE', bankCode: 'MAV' }));
});

test('auditLogs: create only, officer reads', async () => {
  const log = (uid, role, extra = {}) => ({ actorUid: uid, actorRole: role, action: 'CHANGE_PASSWORD', targetType: 'USER', targetId: uid, before: {}, after: {}, deviceId: 'd', at: now(), ...extra });
  await assertSucceeds(setDoc(doc(as('a'), 'auditLogs/l1'), log('a', 'CUSTOMER')));
  await assertSucceeds(setDoc(doc(as('off'), 'auditLogs/l2'), log('off', 'OFFICER', { action: 'EDIT_CUSTOMER' })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/l3'), log('b', 'CUSTOMER')));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/l4'), log('a', 'OFFICER')));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/l5'), log('a', 'CUSTOMER', { action: 'HACK' })));
  await assertFails(updateDoc(doc(as('off'), 'auditLogs/l2'), { targetId: 'x' }));
  await assertFails(deleteDoc(doc(as('off'), 'auditLogs/l2')));
  await assertFails(getDoc(doc(as('a'), 'auditLogs/l1')));
  await assertSucceeds(getDoc(doc(as('off'), 'auditLogs/l1')));
  await assertFails(setDoc(doc(anon(), 'auditLogs/l6'), log('a', 'CUSTOMER')));
});

test('notifications: others may only create valid ones; owner reads and marks read (T14)', async () => {
  const n = (extra = {}) => ({ type: 'TRANSFER_RECEIVED', title: 't', body: 'b', deepLink: 'account/1', read: false, createdAt: now(), ...extra });
  await assertSucceeds(setDoc(doc(as('a'), 'users/b/notifications/n2'), n()));
  await assertFails(setDoc(doc(as('a'), 'users/b/notifications/n3'), n({ type: 'SPAM' })));
  await assertFails(setDoc(doc(as('a'), 'users/b/notifications/n4'), n({ read: true })));
  await assertFails(setDoc(doc(as('a'), 'users/b/notifications/n5'), n({ extra: 1 })));
  await assertFails(setDoc(doc(as('a'), 'users/b/notifications/n6'), n({ body: 'x'.repeat(401) })));
  await assertFails(setDoc(doc(anon(), 'users/b/notifications/n7'), n()));
  await assertSucceeds(getDoc(doc(as('b'), 'users/b/notifications/n2')));
  await assertFails(getDoc(doc(as('a'), 'users/b/notifications/n2')));
  await assertSucceeds(updateDoc(doc(as('b'), 'users/b/notifications/n1'), { read: true }));
  await assertFails(updateDoc(doc(as('b'), 'users/b/notifications/n1'), { title: 'x' }));
  await assertFails(updateDoc(doc(as('a'), 'users/b/notifications/n1'), { read: true }));
  await assertFails(deleteDoc(doc(as('b'), 'users/b/notifications/n1')));
});

test('beneficiaries: owner only', async () => {
  const bene = { bankCode: 'VCB', accountNumber: '998877665544', name: 'Ha', alias: '', createdAt: now() };
  await assertSucceeds(setDoc(doc(as('a'), 'users/a/beneficiaries/b1'), bene));
  await assertFails(setDoc(doc(as('b'), 'users/a/beneficiaries/b2'), bene));
  await assertFails(setDoc(doc(as('a'), 'users/a/beneficiaries/b3'), { ...bene, accountNumber: 'abc' }));
  await assertSucceeds(getDoc(doc(as('a'), 'users/a/beneficiaries/b1')));
  await assertFails(getDoc(doc(as('b'), 'users/a/beneficiaries/b1')));
  await assertSucceeds(deleteDoc(doc(as('a'), 'users/a/beneficiaries/b1')));
});

test('reference data: read when signed in; only officer edits interest rates', async () => {
  await assertSucceeds(getDoc(doc(as('a'), 'interestRates/6')));
  await assertSucceeds(getDoc(doc(as('a'), 'policy/main')));
  await assertSucceeds(getDoc(doc(as('a'), 'banks/MAV')));
  await assertFails(getDoc(doc(anon(), 'banks/MAV')));
  await assertSucceeds(updateDoc(doc(as('off'), 'interestRates/6'), { annualRate: 6.1, updatedBy: 'off', updatedAt: now() }));
  await assertFails(updateDoc(doc(as('off'), 'interestRates/6'), { annualRate: 6.1, updatedBy: 'someone', updatedAt: now() }));
  await assertFails(updateDoc(doc(as('off'), 'interestRates/6'), { annualRate: 600, updatedBy: 'off', updatedAt: now() }));
  await assertFails(updateDoc(doc(as('a'), 'interestRates/6'), { annualRate: 99, updatedBy: 'a', updatedAt: now() }));
  await assertFails(setDoc(doc(as('off'), 'interestRates/7'), { termMonths: 7, annualRate: 1, updatedBy: 'off', updatedAt: now() }));
  await assertFails(updateDoc(doc(as('off'), 'policy/main'), { defaultPerTxnLimit: 1 }));
  await assertFails(setDoc(doc(as('off'), 'banks/XXX'), { name: 'x' }));
});

test('kyc and unknown collections', async () => {
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/a'), { modelVersion: 'mock' }));
  await assertSucceeds(getDoc(doc(as('a'), 'kyc/a')));
  await assertFails(getDoc(doc(as('b'), 'kyc/a')));
  await assertFails(setDoc(doc(as('a'), 'kyc/a'), { modelVersion: 'x' }));
  // transactions có Rules riêng từ v2 (xem ledger.rules.test.mjs); ở đây chỉ kiểm collection hoàn toàn lạ
  await assertFails(setDoc(doc(as('a'), 'mockBills/x1'), { amount: 1 }));
  await assertFails(getDoc(doc(as('off'), 'mockBills/x1')));
});
