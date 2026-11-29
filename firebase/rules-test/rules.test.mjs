// Test Security Rules (users, accounts, danh bạ, thông báo...) bằng Firestore Emulator: npm install && npm test (cần JDK 21 trở lên). Xem README.md cùng thư mục.
import { initializeTestEnvironment, assertFails, assertSucceeds } from '@firebase/rules-unit-testing';
import { readFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { test, before, after } from 'node:test';
import assert from 'node:assert';
import {
  doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs, query, where, writeBatch, Timestamp, serverTimestamp,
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
  await assertFails(updateDoc(doc(as('off'), 'users/a'), { phone: '0909999999' }));
  await assertSucceeds(updateDoc(doc(as('off'), 'users/a'), { email: 'x@y.z', address: 'z' }));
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
  await assertSucceeds(getDoc(doc(as('a'), 'accounts/2222222222'))); // tài khoản thanh toán của khách khác: đọc được (người nhận chuyển nội bộ)
  await env.withSecurityRulesDisabled(async (ctx) => {
    await setDoc(doc(ctx.firestore(), 'accounts/2222222299'), { ...checking('b'), type: 'SAVING' });
  });
  await assertFails(getDoc(doc(as('a'), 'accounts/2222222299'))); // sổ tiết kiệm của khách khác: không đọc được
  await assertFails(getDoc(doc(anon(), 'accounts/2222222222'))); // chưa đăng nhập: không đọc được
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

test('accounts: officer closes only empty accounts, never reopens a closed one, customer cannot close', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await setDoc(doc(db, 'accounts/7777777771'), checking('a', 0));
    await setDoc(doc(db, 'accounts/7777777772'), { ownerUid: 'a', type: 'SAVING', status: 'ACTIVE', name: 'TK', openedAt: now(), dailyUsed: 0, dailyDate: null, perTxnLimit: 1, dailyLimit: 1, principal: 5000000 });
    await setDoc(doc(db, 'accounts/7777777773'), { ownerUid: 'a', type: 'MORTGAGE', status: 'ACTIVE', name: 'TK', openedAt: now(), dailyUsed: 0, dailyDate: null, perTxnLimit: 1, dailyLimit: 1, outstanding: 100 });
    await setDoc(doc(db, 'accounts/7777777774'), { ownerUid: 'a', type: 'MORTGAGE', status: 'ACTIVE', name: 'TK', openedAt: now(), dailyUsed: 0, dailyDate: null, perTxnLimit: 1, dailyLimit: 1, outstanding: 0 });
  });
  await assertFails(updateDoc(doc(as('a'), 'accounts/7777777771'), { status: 'CLOSED' }));           // khách không tự đóng
  await assertFails(updateDoc(doc(as('off'), 'accounts/1111111111'), { status: 'CLOSED' }));         // còn số dư
  await assertFails(updateDoc(doc(as('off'), 'accounts/7777777772'), { status: 'CLOSED' }));         // sổ còn gốc
  await assertFails(updateDoc(doc(as('off'), 'accounts/7777777773'), { status: 'CLOSED' }));         // còn dư nợ
  await assertFails(updateDoc(doc(as('off'), 'accounts/7777777771'), { status: 'CLOSED', balance: 5 })); // đúng một kiểu ghi
  await assertSucceeds(updateDoc(doc(as('off'), 'accounts/7777777774'), { status: 'CLOSED' }));      // hết nợ
  await assertSucceeds(updateDoc(doc(as('off'), 'accounts/7777777771'), { status: 'CLOSED' }));      // số dư 0
  await assertFails(updateDoc(doc(as('off'), 'accounts/7777777771'), { status: 'ACTIVE' }));         // không mở lại tài khoản đã đóng
  await assertFails(updateDoc(doc(as('off'), 'accounts/7777777771'), { status: 'FROZEN' }));
});

test('accounts: officer audit LOCK/UNLOCK/CLOSE_ACCOUNT is officer-only', async () => {
  const log = (uid, role, action) => ({ actorUid: uid, actorRole: role, action, targetType: 'CUSTOMER', targetId: 'a',
    before: { account: '1111111111', status: 'ACTIVE' }, after: { account: '1111111111', status: 'FROZEN', reason: 'x' }, deviceId: null, at: now() });
  for (const action of ['LOCK_ACCOUNT', 'UNLOCK_ACCOUNT', 'CLOSE_ACCOUNT']) {
    await assertSucceeds(setDoc(doc(as('off'), `auditLogs/acct-${action}`), log('off', 'OFFICER', action)));
    await assertFails(setDoc(doc(as('a'), `auditLogs/cust-${action}`), log('a', 'CUSTOMER', action)));
  }
});

test('audit ENROLL_FACE_AT_COUNTER: only officer, only modelVersion/enrolledAt/consent=true, no biometrics', async () => {
  const log = (uid, role, before, after) => ({ actorUid: uid, actorRole: role, action: 'ENROLL_FACE_AT_COUNTER', targetType: 'CUSTOMER',
    targetId: 'a', before, after, deviceId: null, at: now() });
  const good = { modelVersion: 'mobilefacenet-v1', enrolledAt: '2026-11-06T00:00:00Z', consent: 'true' };
  await assertSucceeds(setDoc(doc(as('off'), 'auditLogs/counter-ok'), log('off', 'OFFICER', {}, good)));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/counter-cust'), log('a', 'CUSTOMER', {}, good)));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/counter-vec'), log('off', 'OFFICER', {}, { ...good, embedding: 'x' })));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/counter-noconsent'), log('off', 'OFFICER', {}, { ...good, consent: 'false' })));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/counter-before'), log('off', 'OFFICER', { x: '1' }, good)));
});

test('kyc: officer saves a counter-enrolled face (embedding, no photo, permission closed); customer cannot write it', async () => {
  const embedding = Array.from({ length: 16 }, (_, i) => i / 16);
  const data = { embedding, modelVersion: 'mobilefacenet-v1', enrolledBy: 'off', enrolledAt: now(), enrollOpen: false };
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/a'), data));
  await assertFails(setDoc(doc(as('a'), 'kyc/a'), { ...data, enrolledBy: 'a' }));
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

// Bản ghi kyc đúng như app ghi: bản giữ chỗ (không vector) hoặc đầy đủ (Khối 12 pha B)
const kycStub = (by = 'off') => ({ modelVersion: 'mock', enrolledBy: by, enrolledAt: now() });
const kycFull = (by = 'off', extra = {}) => ({
  embedding: Array.from({ length: 128 }, (_, i) => (i % 7) / 10), faceJpegBase64: '/9j/4AAQ', modelVersion: 'tflite-112-128-nchw-x2',
  enrolledBy: by, enrolledAt: now(), ...extra,
});

test('kyc and unknown collections', async () => {
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/a'), kycStub()));
  await assertSucceeds(getDoc(doc(as('a'), 'kyc/a')));
  await assertFails(getDoc(doc(as('b'), 'kyc/a')));
  await assertFails(setDoc(doc(as('a'), 'kyc/a'), kycStub('a')));
  // transactions có Rules riêng từ v2 (xem ledger.rules.test.mjs); ở đây chỉ kiểm collection hoàn toàn lạ
  await assertFails(setDoc(doc(as('a'), 'mockBills/x1'), { amount: 1 }));
  await assertFails(getDoc(doc(as('off'), 'mockBills/x1')));
});

// ---- Rules v3 (Khối 11): bộ đếm sai Smart OTP, khóa/mở khóa tài khoản, thiết bị, audit mới ----

const seedUser = (uid, extra = {}) => env.withSecurityRulesDisabled(async (ctx) => {
  await setDoc(doc(ctx.firestore(), `users/${uid}`), customerDoc({ mustChangePassword: false, ...extra }));
});
const inHours = (h) => Timestamp.fromMillis(Date.now() + h * 3600 * 1000);

test('v3 users: failedAuthCount step rules', async () => {
  await seedUser('c2', { failedAuthCount: 2 });
  const ref = doc(as('c2'), 'users/c2');
  await assertFails(updateDoc(ref, { failedAuthCount: 5 }));
  await assertFails(updateDoc(ref, { failedAuthCount: -1 }));
  await assertFails(updateDoc(ref, { failedAuthCount: 3.5 }));
  await assertSucceeds(updateDoc(ref, { failedAuthCount: 3 }));
  await assertSucceeds(updateDoc(ref, { failedAuthCount: 0 }));
  await assertFails(updateDoc(ref, { failedAuthCount: 1, balance: 1 }));   // kèm field lạ
  await assertFails(updateDoc(doc(as('c2'), 'users/c2'), { phone: '0999999999' }));
});

test('v3 users: lockedUntil only null or within 24h', async () => {
  await seedUser('c3');
  const ref = doc(as('c3'), 'users/c3');
  await assertSucceeds(updateDoc(ref, { failedAuthCount: 1, lockedUntil: inHours(1) }));
  await assertFails(updateDoc(ref, { lockedUntil: inHours(48) }));
  await assertFails(updateDoc(ref, { lockedUntil: 'tomorrow' }));
  await assertSucceeds(updateDoc(ref, { lockedUntil: null }));
});

test('v3 users: owner may lock own account but never unlock it', async () => {
  await seedUser('c4');
  const ref = doc(as('c4'), 'users/c4');
  await assertSucceeds(updateDoc(ref, { status: 'LOCKED' }));
  await assertFails(updateDoc(ref, { status: 'ACTIVE' }));
  await assertFails(updateDoc(ref, { status: 'PENDING_KYC' }));
  await seedUser('c5', { status: 'LOCKED', failedAuthCount: 6 });
  await assertFails(updateDoc(doc(as('c5'), 'users/c5'), { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null }));
});

test('v3 users: officer unlocks (status ACTIVE + reset counters) and may lock; only those fields', async () => {
  await seedUser('c6', { status: 'LOCKED', failedAuthCount: 9, lockedUntil: inHours(1) });
  const ref = doc(as('off'), 'users/c6');
  await assertFails(updateDoc(ref, { status: 'ACTIVE', failedAuthCount: 4 }));   // không reset về 0
  await assertFails(updateDoc(ref, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: inHours(1) }));
  await assertFails(updateDoc(ref, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null, phone: '0999999999' }));
  await assertFails(updateDoc(ref, { status: 'CLOSED' }));
  await assertFails(updateDoc(ref, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null }));   // v3.1: thiếu unlockedAt
  await assertSucceeds(updateDoc(ref, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null, unlockedAt: serverTimestamp() }));
  await assertSucceeds(updateDoc(ref, { status: 'LOCKED' }));
  // Khách không phải cán bộ không mở khóa được khách khác
  await assertFails(updateDoc(doc(as('a'), 'users/c6'), { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null }));
});

const deviceDoc = (extra = {}) => ({
  deviceModel: 'Pixel 8', registeredAt: now(), lastActiveAt: now(), trusted: true, smartOtpActivated: true, ...extra,
});

test('v3 devices: owner creates only well-formed devices; others cannot read or write', async () => {
  await seedUser('d1');
  const ref = doc(as('d1'), 'users/d1/devices/dev1');
  await assertFails(setDoc(ref, deviceDoc({ extra: 'x' })));
  await assertFails(setDoc(ref, deviceDoc({ trusted: 'yes' })));
  await assertFails(setDoc(ref, deviceDoc({ deviceModel: '' })));
  await assertSucceeds(setDoc(ref, deviceDoc()));
  await assertSucceeds(getDoc(ref));
  await assertFails(getDoc(doc(as('a'), 'users/d1/devices/dev1')));
  await assertFails(setDoc(doc(as('a'), 'users/d1/devices/dev2'), deviceDoc()));
  await assertSucceeds(updateDoc(ref, { lastActiveAt: now() }));
  await assertFails(updateDoc(ref, { registeredAt: now() }));
  await assertSucceeds(deleteDoc(ref));
});

test('v3 devices: officer reads and can only revoke trust', async () => {
  await seedUser('d2');
  await env.withSecurityRulesDisabled(async (ctx) => { await setDoc(doc(ctx.firestore(), 'users/d2/devices/dev1'), deviceDoc()); });
  const ref = doc(as('off'), 'users/d2/devices/dev1');
  await assertSucceeds(getDoc(ref));
  await assertSucceeds(getDocs(collection(as('off'), 'users/d2/devices')));
  await assertFails(updateDoc(ref, { trusted: true }));
  await assertFails(updateDoc(ref, { deviceModel: 'Hack' }));
  await assertSucceeds(updateDoc(ref, { trusted: false }));
  await assertFails(deleteDoc(ref));
});

const auditDoc = (uid, role, action, extra = {}) => ({
  actorUid: uid, actorRole: role, action, targetType: 'USER', targetId: uid, before: {}, after: {}, deviceId: 'dev', at: now(), ...extra,
});

test('v3 auditLogs: new security actions; UNLOCK_CUSTOMER only by officer', async () => {
  await seedUser('e1');
  for (const action of ['ACTIVATE_SMART_OTP', 'TRUST_DEVICE', 'LOCK_CUSTOMER']) {
    await assertSucceeds(setDoc(doc(as('e1'), `auditLogs/${action}-e1`), auditDoc('e1', 'CUSTOMER', action)));
  }
  await assertFails(setDoc(doc(as('e1'), 'auditLogs/unlock-self'), auditDoc('e1', 'CUSTOMER', 'UNLOCK_CUSTOMER')));
  await assertSucceeds(setDoc(doc(as('off'), 'auditLogs/unlock-off'), auditDoc('off', 'OFFICER', 'UNLOCK_CUSTOMER', { targetId: 'e1' })));
});

// ---- Khối 12 pha B: kyc có vector, đăng ký lại khuôn mặt, quét mặt hết lượt ----

test('kyc: only officer writes, customer reads only own embedding', async () => {
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/a'), kycFull()));
  const own = await assertSucceeds(getDoc(doc(as('a'), 'kyc/a')));
  assert.equal(own.data().embedding.length, 128);
  await assertFails(getDoc(doc(as('b'), 'kyc/a')));
  await assertFails(getDoc(doc(anon(), 'kyc/a')));
  await assertSucceeds(getDoc(doc(as('off'), 'kyc/a')));
  // Khách không ghi được kể cả hồ sơ của chính mình, không sửa, không xóa
  await assertFails(setDoc(doc(as('a'), 'kyc/a'), kycFull('a')));
  await assertFails(updateDoc(doc(as('a'), 'kyc/a'), { modelVersion: 'x' }));
  await assertFails(deleteDoc(doc(as('a'), 'kyc/a')));
  await assertFails(deleteDoc(doc(as('off'), 'kyc/a')));
  // Cán bộ ghi đè được (đăng ký lại)
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/a'), kycFull('off', { modelVersion: 'tflite-112-128-nchw-x2' })));
});

test('kyc: officer cannot write malformed or foreign-attributed records', async () => {
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('someone-else')));                 // enrolledBy phải là chính cán bộ
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('off', { extra: 1 })));              // field lạ
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('off', { embedding: [0.1, 0.2] }))); // vector quá ngắn
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('off', { embedding: 'abc' })));
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('off', { modelVersion: '' })));
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('off', { enrolledAt: 'hôm nay' })));
  await assertFails(setDoc(doc(as('off'), 'kyc/b'), kycFull('off', { faceJpegBase64: 'x'.repeat(60001) })));
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/b'), kycStub()));
});

test('kyc: ảnh CCCD hai mặt chỉ cán bộ ghi, mỗi ảnh tối đa 350000 ký tự, kiểu chuỗi', async () => {
  const photos = { idFrontBase64: 'a'.repeat(150000), idBackBase64: 'b'.repeat(150000) };
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/c'), kycFull('off', photos)));
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/c2'), { ...kycStub(), ...photos })); // chỉ ảnh, không vector
  await assertSucceeds(getDoc(doc(as('c'), 'kyc/c')));                                  // khách đọc hồ sơ của mình
  await assertFails(getDoc(doc(as('b'), 'kyc/c')));                                     // khách khác không đọc được
  await assertFails(setDoc(doc(as('c'), 'kyc/c'), kycFull('c', photos)));               // khách không ghi
  await assertFails(setDoc(doc(as('off'), 'kyc/d'), kycFull('off', { idFrontBase64: 'x'.repeat(350001) })));
  await assertFails(setDoc(doc(as('off'), 'kyc/d'), kycFull('off', { idBackBase64: 'x'.repeat(350001) })));
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/d'), kycFull('off', { idBackBase64: 'x'.repeat(350000) })));
  await assertFails(setDoc(doc(as('off'), 'kyc/d'), kycFull('off', { idFrontBase64: 12345 })));
  await assertFails(setDoc(doc(as('off'), 'kyc/d'), kycFull('off', { idSelfieBase64: 'x' })));     // tên trường lạ
});

test('kyc: khách tự đăng ký và tự quét lại khuôn mặt không cần cán bộ; không đụng ảnh CCCD; cán bộ không bật cờ riêng', async () => {
  const photos = { idFrontBase64: 'f', idBackBase64: 'b' };
  // Chưa có hồ sơ: khách không tự tạo được (chỉ cán bộ tạo bản giữ chỗ)
  await assertFails(setDoc(doc(as('a'), 'kyc/a'), kycFull('a')));
  await assertSucceeds(setDoc(doc(as('off'), 'kyc/a'), { ...kycStub(), ...photos }));
  // Khách khác không ghi được vào hồ sơ của khách này
  await assertFails(updateDoc(doc(as('b'), 'kyc/a'), { ...kycFull('b'), enrollOpen: false }));       // khách khác
  const mine = (extra = {}) => ({ ...kycFull('a'), enrollOpen: false, ...extra });
  const { idFrontBase64, idBackBase64, ...faceOnly } = mine();
  await assertFails(updateDoc(doc(as('a'), 'kyc/a'), { ...faceOnly, enrollOpen: true }));            // phải đóng quyền
  await assertFails(updateDoc(doc(as('a'), 'kyc/a'), { ...faceOnly, enrolledBy: 'off' }));           // phải là chính khách
  await assertFails(updateDoc(doc(as('a'), 'kyc/a'), { ...faceOnly, idFrontBase64: 'hacked' }));     // không đổi ảnh CCCD
  await assertFails(updateDoc(doc(as('a'), 'kyc/a'), { ...faceOnly, embedding: [0.1, 0.2] }));       // vector quá ngắn
  // Lần đầu (hồ sơ chưa có embedding): khách quét được ngay, không cần cán bộ mở quyền
  await assertSucceeds(updateDoc(doc(as('a'), 'kyc/a'), faceOnly));
  // Đã có khuôn mặt: khách tự quét lại được, không cần cán bộ (việc nhập PIN Smart OTP do app kiểm, rules không biết PIN)
  await assertSucceeds(updateDoc(doc(as('a'), 'kyc/a'), faceOnly));
  // Cán bộ không còn bật/tắt cờ riêng; khách không tự bật cờ enrollOpen
  await assertFails(updateDoc(doc(as('off'), 'kyc/a'), { enrollOpen: true }));
  await assertFails(updateDoc(doc(as('a'), 'kyc/a'), { enrollOpen: true }));
  await assertFails(updateDoc(doc(as('off'), 'kyc/a'), { enrollOpen: 'yes' }));
  await assertFails(updateDoc(doc(as('off'), 'kyc/a'), { embedding: [0.1] }));
});

test('auditLogs: FACE_ENROLLMENT_PERMISSION chỉ cán bộ, SELF_ENROLL_FACE chỉ khách về chính mình', async () => {
  const perm = (extra = {}) => auditDoc('off', 'OFFICER', 'FACE_ENROLLMENT_PERMISSION', {
    targetId: 'a', before: { open: 'false' }, after: { open: 'true' }, ...extra,
  });
  await assertSucceeds(setDoc(doc(as('off'), 'auditLogs/fp1'), perm()));
  await assertSucceeds(setDoc(doc(as('off'), 'auditLogs/fp1r'), perm({ after: { open: 'true', reason: 'Đối chiếu CCCD, khách đổi máy' } })));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/fp1x'), perm({ after: { open: 'true', reason: 'x'.repeat(201) } })));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/fp2'), perm({ after: { open: 'true', embedding: '1' } })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/fp3'), auditDoc('a', 'CUSTOMER', 'FACE_ENROLLMENT_PERMISSION', {
    before: { open: 'false' }, after: { open: 'true' } })));
  const self = (extra = {}) => auditDoc('a', 'CUSTOMER', 'SELF_ENROLL_FACE', {
    after: { modelVersion: 'tflite-112-128-nchw-x2', enrolledAt: '2026-11-05T00:00:00Z' }, ...extra,
  });
  await assertSucceeds(setDoc(doc(as('a'), 'auditLogs/se1'), self()));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/se2'), auditDoc('off', 'OFFICER', 'SELF_ENROLL_FACE', {
    targetId: 'a', after: { modelVersion: 'm', enrolledAt: 'x' } })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/se3'), self({ targetId: 'b' })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/se4'), self({ after: { modelVersion: 'm', enrolledAt: 'x', embedding: '1' } })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/se5'), self({ before: { x: '1' } })));
});

test('Hồ sơ cán bộ: tự sửa email và address kèm audit OFFICER_SELF_EDIT, người khác không làm thay', async () => {
  const before = { email: '', address: '' };
  const after = { email: 'quan.le@mavbank.vn', address: '21 Nguyễn Thị Thập, P. Tân Hưng, TP. Hồ Chí Minh' };
  const log = (extra = {}) => auditDoc('off', 'OFFICER', 'OFFICER_SELF_EDIT', { before, after, ...extra });
  const edit = (db, uid, { userChanges = after, logId = selfEditId('off', before, after), entry = log() } = {}) => {
    const batch = writeBatch(db);
    batch.update(doc(db, `users/${uid}`), userChanges);
    batch.set(doc(db, `auditLogs/${logId}`), entry);
    return batch.commit();
  };
  await seedUser('se9', OLD);
  await assertFails(updateDoc(doc(as('off'), 'users/off'), after));                                     // thiếu audit
  await assertFails(edit(as('off'), 'off', { logId: 'selfedit-off-bad' }));                             // id sai
  await assertFails(edit(as('off'), 'off', { userChanges: { ...after, role: 'CUSTOMER' } }));           // đổi role
  await assertFails(edit(as('off'), 'off', { userChanges: { ...after, fullName: 'Khác' } }));           // đổi tên
  await assertFails(edit(as('off'), 'se9'));                                                            // sửa hồ sơ của khách
  await assertFails(edit(as('se9'), 'se9', { entry: auditDoc('se9', 'CUSTOMER', 'OFFICER_SELF_EDIT', { before: OLD, after: NEW }),
    userChanges: NEW, logId: selfEditId('se9', OLD, NEW) }));                                           // khách mượn action của cán bộ
  await assertSucceeds(edit(as('off'), 'off'));
  const snap = await getDoc(doc(as('off'), 'users/off'));
  assert.strictEqual(snap.data().email, after.email);
  assert.strictEqual(snap.data().role, 'OFFICER');
});

test('auditLogs: RE_ENROLL_FACE officer only and without biometrics; FACE_VERIFY_FAILED customer only', async () => {
  const reEnroll = (extra = {}) => auditDoc('off', 'OFFICER', 'RE_ENROLL_FACE', {
    targetId: 'a', before: { modelVersion: 'old', enrolledAt: '2026-10-12T00:00:00Z' },
    after: { modelVersion: 'new', enrolledAt: '2026-10-26T00:00:00Z', reason: 'Khách thay đổi diện mạo' }, ...extra,
  });
  await assertSucceeds(setDoc(doc(as('off'), 'auditLogs/re1'), reEnroll()));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/re2'), auditDoc('a', 'CUSTOMER', 'RE_ENROLL_FACE')));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/re3'), reEnroll({ after: { modelVersion: 'new', enrolledAt: 'x', reason: 'r', embedding: [0.1] } })));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/re4'), reEnroll({ before: { modelVersion: 'old', faceJpegBase64: '/9j' } })));
  const failed = (extra = {}) => auditDoc('a', 'CUSTOMER', 'FACE_VERIFY_FAILED', { after: { txnId: 't-1', attempts: '3' }, ...extra });
  await assertSucceeds(setDoc(doc(as('a'), 'auditLogs/ff1'), failed()));
  await assertFails(setDoc(doc(as('off'), 'auditLogs/ff2'), auditDoc('off', 'OFFICER', 'FACE_VERIFY_FAILED', { after: { txnId: 't', attempts: '3' } })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/ff3'), failed({ after: { txnId: 't-1', attempts: '3', score: '0.12' } })));
  await assertFails(setDoc(doc(as('a'), 'auditLogs/ff4'), failed({ before: { x: '1' } })));
});

// ---- v3.1: đối chiếu đúng các lần ghi của app (FirestoreAuthLockRepository) và unlockedAt ----

// App luôn gửi CẢ HAI field: failedAuthCount kiểu long và lockedUntil là Timestamp hoặc null.
const appWrite = (db, uid, count, lockedUntil) => updateDoc(doc(db, 'users/' + uid), { failedAuthCount: count, lockedUntil });

test('v3.1 app replay: chuỗi ghi của app khi sai 5 lần, hết khóa, sai tiếp, rồi nhập đúng', async () => {
  await seedUser('r1');
  const db = as('r1');
  for (let n = 1; n <= 4; n++) await assertSucceeds(appWrite(db, 'r1', n, null));
  await assertSucceeds(appWrite(db, 'r1', 5, inHours(0.25)));   // chạm ngưỡng: khóa 15 phút
  await assertSucceeds(appWrite(db, 'r1', 6, null));            // hết khóa, sai tiếp: lockedUntil về null
  await assertSucceeds(appWrite(db, 'r1', 0, null));            // PIN đúng: reset
});

test('v3.1 app replay: doc khách thiếu field bộ đếm vẫn ghi được (get mặc định 0)', async () => {
  await env.withSecurityRulesDisabled(async (ctx) => {
    const d = customerDoc();
    delete d.failedAuthCount; delete d.lockedUntil;
    await setDoc(doc(ctx.firestore(), 'users/r2'), d);
  });
  await assertSucceeds(appWrite(as('r2'), 'r2', 1, null));
});

test('v3.1 một lần ghi lỗi làm hỏng mọi lần ghi sau nếu app ghi số tuyệt đối (lý do app phải ghi lần lượt +1)', async () => {
  await seedUser('r3', { failedAuthCount: 1 });
  const db = as('r3');
  await assertFails(appWrite(db, 'r3', 3, null));               // server=1, nhảy lên 3
  await assertFails(appWrite(db, 'r3', 4, null));
  await assertSucceeds(appWrite(db, 'r3', 2, null));            // phát lại tuần tự thì được
  await assertSucceeds(appWrite(db, 'r3', 3, null));
  await assertSucceeds(appWrite(db, 'r3', 4, inHours(0.25)));
});

test('Khối 13A: cán bộ khóa khách ACTIVE sang LOCKED (không cần unlockedAt), khách không tự khóa người khác hay tự mở', async () => {
  await seedUser('u1', { status: 'ACTIVE' });
  await seedUser('u2', { status: 'ACTIVE' });
  await assertFails(updateDoc(doc(as('u2'), 'users/u1'), { status: 'LOCKED' }));           // khách khác không khóa được
  await assertFails(updateDoc(doc(as('off'), 'users/u1'), { status: 'FROZEN' }));          // chỉ ACTIVE hoặc LOCKED
  await assertFails(updateDoc(doc(as('off'), 'users/u1'), { status: 'LOCKED', phone: '0900000000' })); // đúng một kiểu ghi
  await assertSucceeds(updateDoc(doc(as('off'), 'users/u1'), { status: 'LOCKED' }));
  await assertFails(updateDoc(doc(as('u1'), 'users/u1'), { status: 'ACTIVE' }));           // chủ tài khoản không tự mở khóa
  await assertFails(updateDoc(doc(as('off'), 'users/u1'), { status: 'ACTIVE' }));          // mở khóa phải kèm unlockedAt
  await assertSucceeds(updateDoc(doc(as('off'), 'users/u1'), { status: 'ACTIVE', unlockedAt: serverTimestamp() }));
});

test('v3.1 unlockedAt: chỉ cán bộ ghi, phải đúng thời điểm máy chủ, khách không tự ghi được', async () => {
  await seedUser('u1', { status: 'LOCKED', failedAuthCount: 9, lockedUntil: inHours(1) });
  const owner = doc(as('u1'), 'users/u1');
  await assertFails(updateDoc(owner, { unlockedAt: serverTimestamp() }));
  await assertFails(updateDoc(owner, { failedAuthCount: 0, lockedUntil: null, unlockedAt: serverTimestamp() }));
  await assertFails(updateDoc(owner, { status: 'ACTIVE', unlockedAt: serverTimestamp() }));
  const officer = doc(as('off'), 'users/u1');
  await assertFails(updateDoc(officer, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null, unlockedAt: Timestamp.fromMillis(Date.now() + 86400000) }));
  await assertFails(updateDoc(officer, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null, unlockedAt: 'now' }));
  await assertSucceeds(updateDoc(officer, { status: 'ACTIVE', failedAuthCount: 0, lockedUntil: null, unlockedAt: serverTimestamp() }));
  // Khách đọc được unlockedAt của mình để biết đã được mở khóa
  const snap = await getDoc(owner);
  assert.ok(snap.data().unlockedAt);
});

// ---- Khối 13B: khách tự sửa email và address ----

// toHexString() của Rules trả chữ HOA
const selfEditId = (uid, before, after) => 'selfedit-' + uid + '-' + createHash('sha256')
  .update(`${before.email}|${before.address}|${after.email}|${after.address}`, 'utf8').digest('hex').toUpperCase();
const selfEditLog = (uid, before, after, extra = {}) => auditDoc(uid, 'CUSTOMER', 'CUSTOMER_SELF_EDIT', { before, after, ...extra });
// Đúng như app: một batch gồm cập nhật users/{uid} và tạo auditLogs/{id}
const selfEdit = (db, uid, before, after, { userChanges = after, logId, log } = {}) => {
  const batch = writeBatch(db);
  batch.update(doc(db, `users/${uid}`), userChanges);
  batch.set(doc(db, `auditLogs/${logId || selfEditId(uid, before, after)}`), log || selfEditLog(uid, before, after));
  return batch.commit();
};
const OLD = { email: 'cu@mail.com', address: '1 Đường Cũ' };
const NEW = { email: 'moi@mail.com', address: '2 Đường Mới, Q.7, TP.HCM' };

test('Khối 13B tự sửa: chủ tài khoản đổi đúng email và address kèm audit CUSTOMER_SELF_EDIT', async () => {
  await seedUser('se1', OLD);
  await seedUser('se2', OLD);
  await assertSucceeds(selfEdit(as('se1'), 'se1', OLD, NEW));
  // chỉ đổi một trong hai trường cũng được (trường kia giữ nguyên)
  const emailOnly = { email: 'chi-email@mail.com', address: OLD.address };
  await assertSucceeds(selfEdit(as('se2'), 'se2', OLD, emailOnly, { userChanges: { email: emailOnly.email } }));
  const snap = await getDoc(doc(as('se1'), 'users/se1'));
  assert.strictEqual(snap.data().email, NEW.email);
  assert.strictEqual(snap.data().phone, '0901234567');
});

test('Khối 13B tự sửa: từ chối khi thiếu audit hoặc audit không khớp', async () => {
  await seedUser('se3', OLD);
  await assertFails(updateDoc(doc(as('se3'), 'users/se3'), NEW));                                    // không có audit
  await assertFails(selfEdit(as('se3'), 'se3', OLD, NEW, { logId: 'selfedit-se3-bad' }));            // id không đúng quy tắc
  await assertFails(selfEdit(as('se3'), 'se3', OLD, NEW, { log: selfEditLog('se3', OLD, { ...NEW, address: 'khác' }) })); // after lệch hồ sơ
  await assertFails(selfEdit(as('se3'), 'se3', OLD, NEW, { log: selfEditLog('se3', { ...OLD, email: 'gia@mail.com' }, NEW) })); // before sai
  await assertFails(selfEdit(as('se3'), 'se3', OLD, NEW, { log: selfEditLog('se3', OLD, NEW, { action: 'CHANGE_PASSWORD' }) }));
  await assertFails(selfEdit(as('se3'), 'se3', OLD, NEW, { log: selfEditLog('se3', OLD, NEW, { after: { ...NEW, phone: '0900000000' } }) }));
  await assertFails(selfEdit(as('se3'), 'se3', OLD, NEW, { log: selfEditLog('se3', OLD, NEW, { targetId: 'se1' }) }));
});

test('Khối 13B tự sửa: cấm sửa phone, name, nationalId, dob, role, status (kể cả kèm audit hợp lệ)', async () => {
  await seedUser('se4', OLD);
  const forbidden = {
    phone: '0900000001', fullName: 'Tên Khác', nationalId: '079299999999', dateOfBirth: '1990-01-01',
    role: 'OFFICER', status: 'LOCKED', cif: '9999999', kycStatus: 'NONE',
  };
  for (const [field, value] of Object.entries(forbidden)) {
    // status: khách tự khóa ACTIVE sang LOCKED là luật sẵn có của Rules v3 (sai OTP), nên chỉ thử đường sửa thông tin
    if (field !== 'status') await assertFails(updateDoc(doc(as('se4'), 'users/se4'), { [field]: value }));
    await assertFails(selfEdit(as('se4'), 'se4', OLD, NEW, { userChanges: { ...NEW, [field]: value } })); // lén kèm theo email, address
  }
  const snap = await getDoc(doc(as('se4'), 'users/se4'));
  assert.deepStrictEqual([snap.data().email, snap.data().phone, snap.data().role], [OLD.email, '0901234567', 'CUSTOMER']);
});

test('Khối 13B tự sửa: dữ liệu phải hợp lệ; người khác và cán bộ không dùng đường này; audit không giả mạo được', async () => {
  await seedUser('se5', OLD);
  await seedUser('se6', OLD);
  const bad = async (after) => assertFails(selfEdit(as('se5'), 'se5', OLD, after));
  await bad({ email: '', address: NEW.address });
  await bad({ email: 'khong-phai-email', address: NEW.address });
  await bad({ email: NEW.email, address: '' });
  await bad({ email: NEW.email, address: 'x'.repeat(201) });
  await bad({ email: 'a'.repeat(95) + '@b.com', address: NEW.address });
  await assertFails(selfEdit(as('se6'), 'se5', OLD, NEW));                                           // người khác sửa hộ
  // audit CUSTOMER_SELF_EDIT đứng một mình cũng không ghi được (before phải khớp hồ sơ hiện tại)
  await assertFails(setDoc(doc(as('se5'), 'auditLogs/' + selfEditId('se5', OLD, NEW)), selfEditLog('se5', OLD, NEW)));
  // cán bộ không ghi được audit kiểu này
  await assertFails(setDoc(doc(as('off'), 'auditLogs/selfedit-off'), auditDoc('off', 'OFFICER', 'CUSTOMER_SELF_EDIT', { before: OLD, after: NEW })));
  // Hạn chế đã ghi: cùng một cặp (trước, sau) không ghi được lần hai vì audit là create-only
  await assertSucceeds(selfEdit(as('se5'), 'se5', OLD, NEW));
  await assertSucceeds(selfEdit(as('se5'), 'se5', NEW, OLD));
  await assertFails(selfEdit(as('se5'), 'se5', OLD, NEW));
});
