// Test Security Rules v2 bằng CHÍNH các lần ghi mà sổ cái Java sinh ra (fixtures/ledger-scenarios.json, do
// RulesFixtureTest xuất). Mỗi kịch bản phải được chấp nhận nguyên vẹn; sau đó từng biến thể bị "chỉnh sửa gian lận"
// (cộng thừa tiền, bỏ qua hạn mức, phát lại giao dịch, mạo danh...) phải bị từ chối.
import { initializeTestEnvironment } from '@firebase/rules-unit-testing';
import { readFileSync } from 'node:fs';
import { test, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, getDocs, collection, query, where, writeBatch, Timestamp } from 'firebase/firestore';

const RULES = process.env.RULES_PATH || new URL('../../firestore.rules', import.meta.url);
const FIXTURES = JSON.parse(readFileSync(new URL('./fixtures/ledger-scenarios.json', import.meta.url), 'utf8'));
const SCENARIOS = Object.fromEntries(FIXTURES.scenarios.map((s) => [s.name, s]));

const FROM = '3344345334';
const SMALL = '7788120944';
const TO = '1122334455';
const SAVING = '5566001122';
const LOAN = '9900112233';

let env;

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-mav-ledger',
    firestore: { rules: readFileSync(RULES, 'utf8'), host: '127.0.0.1', port: 8080 },
  });
});
after(async () => { await env.cleanup(); });

// ---- Giải mã fixture: dịch thời gian về "bây giờ" (Rules so createdAt với request.time) và ngày tương ứng ----

const vnDate = (ms) => new Date(ms + 7 * 3600 * 1000).toISOString().slice(0, 10);

function decoder(scenario) {
  const shift = Date.now() - scenario.baseMillis;
  const dayMap = {
    '2026-10-14': vnDate(scenario.baseMillis + shift),
    '2026-10-13': vnDate(scenario.baseMillis + shift - 24 * 3600 * 1000),
  };
  const decode = (value) => {
    if (Array.isArray(value)) return value.map(decode);
    if (value && typeof value === 'object') {
      if ('$ts' in value) return Timestamp.fromMillis(value.$ts + shift);
      return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, decode(v)]));
    }
    if (typeof value === 'string' && value in dayMap) return dayMap[value];
    return value;
  };
  return decode;
}

const clone = (value) => (value instanceof Timestamp ? value : Array.isArray(value) ? value.map(clone)
  : value && typeof value === 'object' ? Object.fromEntries(Object.entries(value).map(([k, v]) => [k, clone(v)])) : value);

const findWrite = (writes, path) => writes.find((w) => w.path === path);
const txOf = (writes) => writes.find((w) => w.path.startsWith('transactions/'));

async function seedPre(pre) {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    for (const [path, data] of Object.entries(pre)) await setDoc(doc(db, path), data);
  });
}

/** Phát lại kịch bản: trả về lỗi (hoặc null nếu được chấp nhận). */
async function replay(name, { mutate, mutatePre, actor } = {}) {
  const scenario = SCENARIOS[name];
  assert.ok(scenario, `Không có kịch bản ${name}`);
  const decode = decoder(scenario);
  const pre = decode(scenario.pre);
  const writes = scenario.writes.map((w) => ({ op: w.op, path: w.path, data: decode(w.data) }));
  if (mutatePre) mutatePre(pre, writes);
  if (mutate) mutate(writes, pre);
  await seedPre(pre);
  const db = env.authenticatedContext(actor || scenario.actor).firestore();
  const batch = writeBatch(db);
  for (const w of writes) {
    const ref = doc(db, w.path);
    if (w.op === 'set') batch.set(ref, w.data); else batch.update(ref, w.data);
  }
  try {
    await batch.commit();
    return null;
  } catch (error) {
    return error;
  }
}

const results = { accepted: [], tampered: [] };

async function accepted(label, name, options) {
  const error = await replay(name, options);
  assert.equal(error, null, `${label}: phải được chấp nhận nhưng bị từ chối (${error && error.message})`);
}

async function denied(label, name, options) {
  const error = await replay(name, options);
  assert.notEqual(error, null, `${label}: phải bị TỪ CHỐI nhưng được chấp nhận`);
  assert.match(String(error.code || error.message), /permission-denied|PERMISSION_DENIED/i, `${label}: lỗi khác ngoài từ chối quyền: ${error.message}`);
}

// ================= Chấp nhận mọi nghiệp vụ hợp lệ =================

test('mọi lần ghi hợp lệ của sổ cái được Rules chấp nhận', async () => {
  for (const scenario of FIXTURES.scenarios) {
    await accepted(scenario.name, scenario.name);
  }
});

// ================= Chuyển nội bộ =================

test('chuyển nội bộ: gian lận số dư, phí, idempotency và mạo danh bị từ chối', async () => {
  const n = 'internalTransfer';
  await denied('cộng thừa 1 đồng cho người nhận', n, { mutate: (w) => {
    findWrite(w, `accounts/${TO}`).data.balance += 1;
    txOf(w).data.toBalanceAfter += 1;
  } });
  await denied('trừ bên gửi ít hơn số tiền', n, { mutate: (w) => {
    findWrite(w, `accounts/${FROM}`).data.balance += 1000;
    txOf(w).data.fromBalanceAfter += 1000;
  } });
  await denied('số tiền trong giao dịch lệch số dư', n, { mutate: (w) => { txOf(w).data.amount += 1; } });
  await denied('tự đặt phí khác bảng phí', n, { mutate: (w) => {
    txOf(w).data.fee = 1;
    findWrite(w, `accounts/${FROM}`).data.balance -= 1;
    txOf(w).data.fromBalanceAfter -= 1;
  } });
  await denied('số dư sau không khớp trong giao dịch', n, { mutate: (w) => { txOf(w).data.fromBalanceAfter -= 1; } });
  await denied('phát lại giao dịch đã có (cùng txnId)', n, { mutatePre: (pre, w) => {
    pre['transactions/t-int'] = clone(txOf(w).data);
  } });
  await denied('bỏ mã tham chiếu khỏi sổ đăng ký', n, { mutate: (w) => {
    w.splice(w.findIndex((x) => x.path.startsWith('refCodes/')), 1);
  } });
  await denied('mã tham chiếu đã thuộc giao dịch khác', n, { mutatePre: (pre, w) => {
    const code = w.find((x) => x.path.startsWith('refCodes/')).path;
    pre[code] = { txnId: 'someone-else' };
  } });
  await denied('ghi số dư mà không kèm lastTxnId', n, { mutate: (w) => { delete findWrite(w, `accounts/${FROM}`).data.lastTxnId; } });
  await denied('lastTxnId trỏ tới giao dịch khác', n, { mutate: (w) => { findWrite(w, `accounts/${FROM}`).data.lastTxnId = 'other'; } });
  await denied('chỉ ghi số dư, không có document giao dịch', n, { mutate: (w) => {
    for (let i = w.length - 1; i >= 0; i -= 1) if (!w[i].path.startsWith('accounts/')) w.splice(i, 1);
  } });
  await denied('người khác (không phải chủ tài khoản gửi) ghi', n, { actor: 'u2' });
  await denied('mạo danh: người nhận tự khai là người ghi', n, { actor: 'u2', mutate: (w) => {
    txOf(w).data.actorUid = 'u2';
  } });
  await denied('khách ngoài giao dịch', n, { actor: 'u3', mutate: (w) => { txOf(w).data.actorUid = 'u3'; } });
  await denied('thời gian giao dịch lùi 2 giờ', n, { mutate: (w) => {
    txOf(w).data.createdAt = Timestamp.fromMillis(txOf(w).data.createdAt.toMillis() - 2 * 3600 * 1000);
  } });
  await denied('ngày khai sai (để reset hạn mức ngày)', n, { mutate: (w) => { txOf(w).data.day = '2020-01-01'; } });
  await denied('audit log của giao dịch không có thật', n, { mutate: (w) => {
    for (let i = w.length - 1; i >= 0; i -= 1) {
      if (w[i].path.startsWith('transactions/') || w[i].path.startsWith('refCodes/') || w[i].path.startsWith('accounts/')) w.splice(i, 1);
    }
  } });
  await denied('authMethod vân tay không còn được ghi cho giao dịch mới (vòng 2 pha B)', n, { mutate: (w) => { txOf(w).data.authMethod = 'OTP_FINGERPRINT'; } });
  await denied('audit log mạo vai trò', n, { mutate: (w) => { findWrite(w, 'auditLogs/txn-t-int').data.actorRole = 'OFFICER'; } });
  await denied('chuyển sang tài khoản không hoạt động', n, { mutatePre: (pre) => { pre[`accounts/${TO}`].status = 'FROZEN'; } });
  await denied('tài khoản gửi bị khóa', n, { mutatePre: (pre) => { pre[`accounts/${FROM}`].status = 'FROZEN'; } });
});

test('chuyển nội bộ: số dư không được âm', async () => {
  await denied('rút quá số dư', 'internalTransfer', {
    mutatePre: (pre) => { pre[`accounts/${FROM}`].balance = 1_000_000; },
    mutate: (w) => {
      txOf(w).data.amount = 1_500_000;
      txOf(w).data.fromBalanceAfter = -500_000;
      txOf(w).data.toBalanceAfter = 8_000_000 + 1_500_000;
      findWrite(w, `accounts/${FROM}`).data.balance = -500_000;
      findWrite(w, `accounts/${FROM}`).data.dailyUsed = 1_500_000;
      findWrite(w, `accounts/${TO}`).data.balance = 8_000_000 + 1_500_000;
    },
  });
});

// ================= FaceID: chỉ quét mặt =================

test('FaceID: authMethod FACE chỉ hợp lệ khi số tiền không vượt ngưỡng sinh trắc 10 triệu', async () => {
  const n = 'internalTransfer';
  const transfer = (amount, method) => ({ mutate: (w) => {
    txOf(w).data.amount = amount;
    txOf(w).data.authMethod = method;
    txOf(w).data.fromBalanceAfter = 150_000_000 - amount;
    txOf(w).data.toBalanceAfter = 8_000_000 + amount;
    Object.assign(findWrite(w, `accounts/${FROM}`).data, { balance: 150_000_000 - amount, dailyUsed: amount });
    findWrite(w, `accounts/${TO}`).data.balance = 8_000_000 + amount;
  } });
  await accepted('FACE, 2 triệu', n, { mutate: (w) => { txOf(w).data.authMethod = 'FACE'; } });
  await accepted('FACE, đúng 10 triệu', n, transfer(10_000_000, 'FACE'));
  await accepted('đối chứng: OTP_FACE 12 triệu', n, transfer(12_000_000, 'OTP_FACE'));
  await denied('FACE, 12 triệu vượt ngưỡng sinh trắc', n, transfer(12_000_000, 'FACE'));
});

// ================= Hạn mức =================

test('hạn mức mỗi giao dịch và hạn mức ngày được Rules ép (T5)', async () => {
  const same = 'dailyLimitAccumulatesSameDay'; // hạn mức 10 triệu/10 triệu, đã dùng 4 triệu
  await denied('vượt hạn mức mỗi giao dịch', same, { mutate: (w) => {
    const amount = 12_000_000;
    txOf(w).data.amount = amount;
    txOf(w).data.fromBalanceAfter = 50_000_000 - amount;
    txOf(w).data.toBalanceAfter = 8_000_000 + amount;
    Object.assign(findWrite(w, `accounts/${SMALL}`).data, { balance: 50_000_000 - amount, dailyUsed: 4_000_000 + amount });
    findWrite(w, `accounts/${TO}`).data.balance = 8_000_000 + amount;
  } });
  await denied('vượt hạn mức ngày (4 + 7 > 10 triệu)', same, { mutate: (w) => {
    const amount = 7_000_000;
    txOf(w).data.amount = amount;
    txOf(w).data.fromBalanceAfter = 50_000_000 - amount;
    txOf(w).data.toBalanceAfter = 8_000_000 + amount;
    Object.assign(findWrite(w, `accounts/${SMALL}`).data, { balance: 50_000_000 - amount, dailyUsed: 4_000_000 + amount });
    findWrite(w, `accounts/${TO}`).data.balance = 8_000_000 + amount;
  } });
  await denied('không cộng dồn dailyUsed', same, { mutate: (w) => { findWrite(w, `accounts/${SMALL}`).data.dailyUsed = 4_000_000; } });
  await denied('khai dailyUsed thấp hơn thực tế', same, { mutate: (w) => { findWrite(w, `accounts/${SMALL}`).data.dailyUsed = 1_000_000; } });
  await denied('ghi dailyUsed vượt hạn mức ngày', same, { mutate: (w) => { findWrite(w, `accounts/${SMALL}`).data.dailyUsed = 11_000_000; } });
  await denied('sang ngày mới mà vẫn cộng dồn ngày cũ', 'dailyLimitResetsNextDay', { mutate: (w) => {
    findWrite(w, `accounts/${SMALL}`).data.dailyUsed = 12_000_000;
  } });
  await denied('sang ngày mới nhưng không đổi dailyDate', 'dailyLimitResetsNextDay', { mutate: (w) => {
    delete findWrite(w, `accounts/${SMALL}`).data.dailyDate;
  } });
});

// ================= Liên ngân hàng =================

test('liên ngân hàng: phí theo bậc trong policy, chỉ trừ bên gửi', async () => {
  await denied('miễn phí liên ngân hàng', 'externalTransfer', { mutate: (w) => {
    txOf(w).data.fee = 0;
    findWrite(w, `accounts/${FROM}`).data.balance += 1_100;
    txOf(w).data.fromBalanceAfter += 1_100;
  } });
  await denied('áp bậc phí thấp cho số tiền lớn', 'externalTransferBigTier', { mutate: (w) => {
    txOf(w).data.fee = 1_100;
    findWrite(w, `accounts/${FROM}`).data.balance += 4_400;
    txOf(w).data.fromBalanceAfter += 4_400;
  } });
  await denied('liên ngân hàng mà vẫn cộng tiền cho tài khoản nội bộ', 'externalTransfer', { mutate: (w) => {
    txOf(w).data.toAccount = TO;
    txOf(w).data.accountIds = [FROM, TO];
  } });
});

// ================= Nạp, rút =================

test('nạp tiền và rút tiền', async () => {
  await denied('khách nạp quá 50 triệu mỗi lần', 'depositViaGateway', { mutate: (w) => {
    const amount = 60_000_000;
    txOf(w).data.amount = amount;
    txOf(w).data.toBalanceAfter = 150_000_000 + amount;
    findWrite(w, `accounts/${FROM}`).data.balance = 150_000_000 + amount;
  } });
  await denied('khách nạp vào tài khoản người khác', 'depositByOfficer', { actor: 'u1', mutate: (w) => {
    txOf(w).data.actorUid = 'u1';
    txOf(w).data.participantUids = ['u1', 'u2'];
    findWrite(w, 'auditLogs/txn-init-1122334455').data.actorUid = 'u1';
    findWrite(w, 'auditLogs/txn-init-1122334455').data.actorRole = 'CUSTOMER';
  } });
  await denied('nạp nhưng số dư tăng nhiều hơn số tiền', 'depositViaGateway', { mutate: (w) => {
    findWrite(w, `accounts/${FROM}`).data.balance += 1;
    txOf(w).data.toBalanceAfter += 1;
  } });
  await denied('khách mạo danh luồng rút tại quầy (authMethod OFFICER, không tính hạn mức)', 'withdrawByOfficer', { actor: 'u2', mutate: (w) => {
    txOf(w).data.actorUid = 'u2';
    findWrite(w, 'auditLogs/txn-wd-1').data.actorUid = 'u2';
    findWrite(w, 'auditLogs/txn-wd-1').data.actorRole = 'CUSTOMER';
  } });
  await denied('rút nhưng trừ ít hơn số tiền', 'withdrawByOfficer', { mutate: (w) => {
    findWrite(w, `accounts/${TO}`).data.balance += 1;
    txOf(w).data.fromBalanceAfter += 1;
  } });
});

// ================= Khối 13B: khách tự rút tiền mặt =================

test('khách tự rút tiền mặt: chấp nhận đúng nghiệp vụ, chặn vượt số dư, vượt hạn mức, gian lận', async () => {
  await accepted('rút 2 triệu (OTP)', 'withdrawByCustomer');
  await accepted('rút 12 triệu (OTP + quét mặt)', 'withdrawByCustomerWithFace');
  await accepted('rút thất bại để lại giao dịch FAILED, không đổi số dư', 'failedWithdrawByCustomer');

  const wideLimits = (pre) => { pre[`accounts/${FROM}`].perTxnLimit = 1_000_000_000; pre[`accounts/${FROM}`].dailyLimit = 1_000_000_000; };
  const balance = 150_000_000;
  // Rút vượt số dư: số dư mới âm (hạn mức đã nới để chỉ còn lý do số dư)
  await denied('rút vượt số dư', 'withdrawByCustomer', { mutatePre: wideLimits, mutate: (w) => {
    const amount = balance + 1;
    txOf(w).data.amount = amount;
    txOf(w).data.fromBalanceAfter = -1;
    findWrite(w, `accounts/${FROM}`).data.balance = -1;
    findWrite(w, `accounts/${FROM}`).data.dailyUsed = amount;
  } });
  await denied('rút nhưng trừ ít hơn số tiền', 'withdrawByCustomer', { mutate: (w) => {
    findWrite(w, `accounts/${FROM}`).data.balance += 1;
    txOf(w).data.fromBalanceAfter += 1;
  } });
  await denied('rút vượt hạn mức mỗi giao dịch', 'withdrawByCustomer', { mutatePre: (pre) => {
    pre[`accounts/${FROM}`].perTxnLimit = 1_999_999;
  } });
  await denied('rút vượt hạn mức ngày', 'withdrawByCustomer', { mutatePre: (pre) => {
    pre[`accounts/${FROM}`].dailyLimit = 1_999_999;
  } });
  await denied('rút nhưng không tính vào hạn mức ngày', 'withdrawByCustomer', { mutate: (w) => {
    findWrite(w, `accounts/${FROM}`).data.dailyUsed = 0;
  } });
  await denied('rút nhưng khai là xác thực của cán bộ', 'withdrawByCustomer', { mutate: (w) => {
    txOf(w).data.authMethod = 'OFFICER';
  } });
  await denied('rút nhưng không có giao dịch đi kèm (chỉ trừ số dư)', 'withdrawByCustomer', { mutate: (w) => {
    w.splice(w.findIndex((x) => x.path.startsWith('transactions/')), 1);
  } });
  await denied('rút hộ tài khoản của người khác', 'withdrawByCustomer', { actor: 'u2', mutate: (w) => {
    txOf(w).data.actorUid = 'u2';
    txOf(w).data.participantUids = ['u2'];
    findWrite(w, 'auditLogs/txn-wd-c1').data.actorUid = 'u2';
  } });
  await denied('rút sang loại giao dịch khác để lách (type TRANSFER_EXTERNAL không phí)', 'withdrawByCustomer', { mutate: (w) => {
    txOf(w).data.type = 'TRANSFER_EXTERNAL';
    txOf(w).data.toBankCode = 'VCB';
  } });
});

// ================= Tiết kiệm =================

test('tiết kiệm: lãi chỉ trong khoảng hợp lệ và sổ phải được tất toán cùng lúc (T1)', async () => {
  for (const name of ['savingMaturity', 'savingEarlySettlement']) {
    await denied(`${name}: nhận lãi cao bất thường`, name, { mutate: (w) => {
      txOf(w).data.amount += 5_000_000;
      txOf(w).data.toBalanceAfter += 5_000_000;
      findWrite(w, `accounts/${FROM}`).data.balance += 5_000_000;
    } });
    await denied(`${name}: nhận ít hơn gốc`, name, { mutate: (w) => {
      txOf(w).data.amount = 40_000_000;
      txOf(w).data.toBalanceAfter = 150_000_000 + 40_000_000;
      findWrite(w, `accounts/${FROM}`).data.balance = 150_000_000 + 40_000_000;
    } });
    await denied(`${name}: nhận tiền mà sổ không được tất toán`, name, { mutate: (w) => {
      w.splice(w.findIndex((x) => x.path === `accounts/${SAVING}`), 1);
    } });
    await denied(`${name}: tất toán sổ của người khác`, name, { mutatePre: (pre) => { pre[`accounts/${SAVING}`].ownerUid = 'u2'; } });
  }
  await denied('đóng sổ nhưng gốc không về 0', 'savingMaturity', { mutate: (w) => { findWrite(w, `accounts/${SAVING}`).data.principal = 1; } });
});

test('tiết kiệm: rút một phần chỉ giảm gốc đúng phần rút, sổ vẫn mở', async () => {
  const name = 'savingPartialWithdrawal';
  await denied('rút một phần: nhận lãi cao bất thường', name, { mutate: (w) => {
    txOf(w).data.amount += 5_000_000;
    txOf(w).data.toBalanceAfter += 5_000_000;
    findWrite(w, `accounts/${FROM}`).data.balance += 5_000_000;
  } });
  await denied('rút một phần: gốc giảm nhiều hơn số nhận', name, { mutate: (w) => {
    findWrite(w, `accounts/${SAVING}`).data.principal = 1_000_000;
  } });
  await denied('rút một phần: gốc giảm ít hơn số nhận (nhận quá lãi)', name, { mutate: (w) => {
    findWrite(w, `accounts/${SAVING}`).data.principal = 45_000_000;
  } });
  await denied('rút một phần: gốc tăng', name, { mutate: (w) => {
    findWrite(w, `accounts/${SAVING}`).data.principal = 60_000_000;
  } });
  await denied('rút một phần: gốc về 0 mà không đóng sổ', name, { mutate: (w) => {
    findWrite(w, `accounts/${SAVING}`).data.principal = 0;
  } });
  await denied('rút một phần: nhận tiền mà gốc sổ không đổi', name, { mutate: (w) => {
    w.splice(w.findIndex((x) => x.path === `accounts/${SAVING}`), 1);
  } });
  await denied('rút một phần sổ của người khác', name, { mutatePre: (pre) => { pre[`accounts/${SAVING}`].ownerUid = 'u2'; } });
});

// ================= Khoản vay =================

test('khoản vay: dư nợ giảm đúng số đã trả, kỳ chỉ đổi trạng thái kèm giao dịch', async () => {
  await denied('dư nợ giảm nhiều hơn số tiền trả', 'loanRepayment', { mutate: (w) => {
    findWrite(w, `accounts/${LOAN}`).data.outstanding -= 100_000_000;
  } });
  await denied('đánh dấu kỳ đã trả mà không có giao dịch', 'loanRepayment', { mutate: (w) => {
    for (let i = w.length - 1; i >= 0; i -= 1) {
      if (w[i].path.startsWith('transactions/') || w[i].path.startsWith('refCodes/') || w[i].path === `accounts/${FROM}`
        || w[i].path === `accounts/${LOAN}` || w[i].path.startsWith('auditLogs/')) w.splice(i, 1);
    }
  } });
  await denied('trả nợ nhưng dư nợ tăng lên so với trước', 'loanRepayment', { mutate: (w) => {
    findWrite(w, `accounts/${LOAN}`).data.outstanding = 850_000_001;
  } });
  await denied('kỳ trả nợ trỏ tới giao dịch không phải trả nợ', 'loanRepayment', { mutate: (w) => {
    findWrite(w, `accounts/${LOAN}/installments/1`).data.paidTxnId = 'nope';
  } });
  await denied('trả nợ từ tài khoản người khác', 'loanRepayment', { actor: 'u2' });
  await denied('quá hạn: tự đánh dấu đã trả không có giao dịch', 'loanOverdueRefresh', { mutate: (w) => {
    findWrite(w, `accounts/${LOAN}/installments/1`).data.status = 'PAID';
  } });
  await denied('quá hạn: tự xóa nợ qua loanStatus', 'loanOverdueRefresh', { mutate: (w) => {
    findWrite(w, `accounts/${LOAN}`).data.loanStatus = 'PAID_OFF';
  } });
  await denied('quá hạn: sửa dư nợ', 'loanOverdueRefresh', { mutate: (w) => {
    findWrite(w, `accounts/${LOAN}`).data.outstanding = 0;
  } });
});

// ================= Thanh toán, đơn hàng, thất bại, hạn mức =================

test('khách tự mở sổ tiết kiệm: gốc đúng số tiền trừ, lãi suất đúng bảng, sổ và danh bạ của chính khách', async () => {
  const n = 'openSaving';
  const NEW = '6677889900';
  await accepted('mở sổ hợp lệ', n);
  await denied('gốc sổ lớn hơn số tiền bị trừ', n, { mutate: (w) => {
    const s = findWrite(w, `accounts/${NEW}`).data;
    s.principal += 1; s.originalPrincipal += 1;
  } });
  await denied('tạo sổ mà không trừ đủ tiền tài khoản nguồn', n, { mutate: (w) => {
    findWrite(w, `accounts/${FROM}`).data.balance += 1000;
    txOf(w).data.fromBalanceAfter += 1000;
  } });
  await denied('lãi suất khác bảng interestRates', n, { mutate: (w) => { findWrite(w, `accounts/${NEW}`).data.annualRate = 9; } });
  await denied('kỳ hạn không có trong bảng lãi suất', n, { mutate: (w) => { findWrite(w, `accounts/${NEW}`).data.termMonths = 12; } });
  await denied('gốc dưới mức tối thiểu 1.000.000', n, { mutate: (w) => {
    const s = findWrite(w, `accounts/${NEW}`).data;
    s.principal = 500000; s.originalPrincipal = 500000;
    txOf(w).data.amount = 500000;
    txOf(w).data.fromBalanceAfter = 149500000;
    const from = findWrite(w, `accounts/${FROM}`).data;
    from.balance = 149500000; from.dailyUsed = 500000;
  } });
  await denied('sổ mới đứng tên người khác', n, { mutate: (w) => { findWrite(w, `accounts/${NEW}`).data.ownerUid = 'u2'; } });
  await denied('sổ mới tự đánh dấu đã tất toán', n, { mutate: (w) => { findWrite(w, `accounts/${NEW}`).data.settled = true; } });
  await denied('sổ mới không gắn lastTxnId', n, { mutate: (w) => { delete findWrite(w, `accounts/${NEW}`).data.lastTxnId; } });
  await denied('giao dịch trỏ tới sổ khác', n, { mutate: (w) => { txOf(w).data.relatedAccount = '1234567890'; } });
  await denied('thiếu bản ghi accountDirectory của sổ mới', n, { mutate: (w) => {
    w.splice(w.findIndex((x) => x.path === `accountDirectory/${NEW}`), 1);
  } });
  await denied('accountDirectory ghi sai loại tài khoản', n, { mutate: (w) => { findWrite(w, `accountDirectory/${NEW}`).data.type = 'CHECKING'; } });
  await denied('ghi đè một sổ đã tồn tại của người khác', n, { mutatePre: (pre) => {
    pre[`accounts/${NEW}`] = { ownerUid: 'u2', type: 'SAVING', status: 'ACTIVE', principal: 5000000, termMonths: 6, annualRate: 5.2, settled: false, name: 'x', dailyUsed: 0, dailyDate: null, perTxnLimit: 1, dailyLimit: 1 };
  } });
  await denied('người khác mở sổ từ tài khoản của khách', n, { actor: 'u2' });
});

test('thanh toán tiện ích, đơn hàng và giao dịch thất bại', async () => {
  await denied('thanh toán nhưng chỉ trừ một phần', 'billPaymentWithOrder', { mutate: (w) => {
    findWrite(w, `accounts/${FROM}`).data.balance += 100_000;
    txOf(w).data.fromBalanceAfter += 100_000;
  } });
  await denied('đơn hàng lệch số tiền giao dịch', 'billPaymentWithOrder', { mutate: (w) => { findWrite(w, 'orders/ord-bill-1').data.amount = 1; } });
  await denied('đơn hàng của người khác', 'billPaymentWithOrder', { mutate: (w) => { findWrite(w, 'orders/ord-bill-1').data.ownerUid = 'u2'; } });
  await denied('thanh toán tiện ích có phí', 'billPaymentWithOrder', { mutate: (w) => {
    txOf(w).data.fee = 10_000;
    findWrite(w, `accounts/${FROM}`).data.balance -= 10_000;
    txOf(w).data.fromBalanceAfter -= 10_000;
  } });
  await denied('giao dịch thất bại nhưng khai số dư sau', 'failedTransfer', { mutate: (w) => { txOf(w).data.fromBalanceAfter = 1; } });
  await denied('giao dịch thất bại ghi vào lịch sử người khác', 'failedTransfer', { actor: 'u2', mutate: (w) => {
    txOf(w).data.actorUid = 'u2';
  } });
  await denied('giao dịch thất bại nhưng kèm đổi số dư', 'failedTransfer', { mutate: (w) => {
    w.push({ op: 'update', path: `accounts/${SMALL}`, data: { balance: 1, lastTxnId: 't-fail' } });
  } });
});

test('đổi hạn mức: không vượt policy, không kèm đổi số dư', async () => {
  await denied('hạn mức ngày vượt policy', 'updateLimits', { mutate: (w) => { findWrite(w, `accounts/${FROM}`).data.dailyLimit = 2_000_000_000; } });
  await denied('hạn mức mỗi lần lớn hơn hạn mức ngày', 'updateLimits', { mutate: (w) => { findWrite(w, `accounts/${FROM}`).data.perTxnLimit = 20_000_000; } });
  await denied('đổi hạn mức kèm sửa số dư', 'updateLimits', { mutate: (w) => { findWrite(w, `accounts/${FROM}`).data.balance = 999_999_999; } });
  await denied('đổi hạn mức của người khác', 'updateLimits', { actor: 'u2' });
});

// ================= Bất biến sau khi ghi và quyền đọc =================

test('transactions và auditLogs chỉ create; chỉ participant đọc được', async () => {
  const scenario = SCENARIOS.internalTransfer;
  assert.equal(await replay('internalTransfer'), null);
  const asSender = env.authenticatedContext('u1').firestore();
  const asReceiver = env.authenticatedContext('u2').firestore();
  const asOther = env.authenticatedContext('u3').firestore();

  await assert.rejects(updateDoc(doc(asSender, 'transactions/t-int'), { amount: 1 }), /PERMISSION_DENIED|permission/i);
  await assert.rejects(deleteDoc(doc(asSender, 'transactions/t-int')), /PERMISSION_DENIED|permission/i);
  await assert.rejects(updateDoc(doc(asSender, 'auditLogs/txn-t-int'), { targetId: 'x' }), /PERMISSION_DENIED|permission/i);
  await assert.rejects(deleteDoc(doc(asSender, 'auditLogs/txn-t-int')), /PERMISSION_DENIED|permission/i);
  await assert.rejects(updateDoc(doc(asSender, 'refCodes/' + scenario.writes.find((w) => w.path.startsWith('refCodes/')).path.split('/')[1]), { txnId: 'x' }), /PERMISSION_DENIED|permission/i);

  await getDoc(doc(asSender, 'transactions/t-int'));
  await getDoc(doc(asReceiver, 'transactions/t-int'));
  await assert.rejects(getDoc(doc(asOther, 'transactions/t-int')), /PERMISSION_DENIED|permission/i);

  const mine = await getDocs(query(collection(asReceiver, 'transactions'), where('participantUids', 'array-contains', 'u2')));
  assert.equal(mine.size, 1);
  await assert.rejects(getDocs(query(collection(asOther, 'transactions'), where('participantUids', 'array-contains', 'u2'))), /PERMISSION_DENIED|permission/i);
  await assert.rejects(getDocs(query(collection(asReceiver, 'transactions'), where('accountIds', 'array-contains', TO))), /PERMISSION_DENIED|permission/i);
});

test('tài khoản không ghi tiền trực tiếp dù là cán bộ hay chủ tài khoản', async () => {
  await replay('internalTransfer'); // nạp trạng thái và chạy giao dịch hợp lệ
  const asSender = env.authenticatedContext('u1').firestore();
  const asOfficer = env.authenticatedContext('off').firestore();
  await assert.rejects(updateDoc(doc(asSender, `accounts/${FROM}`), { balance: 999_999_999 }), /PERMISSION_DENIED|permission/i);
  await assert.rejects(updateDoc(doc(asOfficer, `accounts/${FROM}`), { balance: 999_999_999 }), /PERMISSION_DENIED|permission/i);
  await assert.rejects(updateDoc(doc(asSender, `accounts/${FROM}`), { balance: 999_999_999, lastTxnId: 'fake' }), /PERMISSION_DENIED|permission/i);
  await assert.rejects(setDoc(doc(asSender, 'transactions/fake'), { type: 'DEPOSIT', amount: 1_000_000_000 }), /PERMISSION_DENIED|permission/i);
});
