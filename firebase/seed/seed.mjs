// Nạp dữ liệu mẫu lên Firebase (Auth + Firestore) bằng Admin SDK. Xem README.md cùng thư mục.
// Dữ liệu do app xuất ra seed-data.json (npm run export), nên đúng hình dạng document mà app đọc.
import { readFileSync, existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { initializeApp, cert, applicationDefault } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';

const here = dirname(fileURLToPath(import.meta.url));
const dataFile = join(here, 'seed-data.json');
if (!existsSync(dataFile)) {
  console.error('Thiếu seed-data.json. Chạy: npm run seed (tự xuất dữ liệu rồi nạp).');
  process.exit(1);
}
const { authUsers, docs } = JSON.parse(readFileSync(dataFile, 'utf8'));

// Khách mẫu 1 và 2 bắt đầu CHƯA có khuôn mặt (tự đăng ký ở Cài đặt xác thực giao dịch): giữ bản ghi giữ chỗ, bỏ vector giả lập
const NO_FACE = new Set(['kyc/cus-0901234567', 'kyc/cus-0933221100']);
for (const doc of docs) {
  if (NO_FACE.has(doc.path)) {
    delete doc.data.embedding;
    delete doc.data.faceJpegBase64;
    doc.data.modelVersion = 'mock';
  }
}

// --dry: chỉ đọc và kiểm tra dữ liệu, không kết nối Firebase
if (process.argv.includes('--dry')) {
  const { Timestamp: Ts } = await import('firebase-admin/firestore');
  const counts = {};
  const walk = (v) => {
    if (Array.isArray(v)) return v.forEach(walk);
    if (v && typeof v === 'object') {
      if (typeof v.__ts === 'string' && Number.isNaN(new Date(v.__ts).getTime())) throw new Error(`Timestamp sai: ${v.__ts}`);
      Object.values(v).forEach(walk);
    }
  };
  for (const { path, data } of docs) {
    if (path.split('/').length % 2 !== 0) throw new Error(`Đường dẫn sai: ${path}`);
    walk(data);
    counts[path.split('/')[0]] = (counts[path.split('/')[0]] ?? 0) + 1;
  }
  console.log(`Hợp lệ: ${docs.length} document, ${authUsers.length} user Auth`, counts, Ts.name);
  process.exit(0);
}

const usingEmulator = Boolean(process.env.FIRESTORE_EMULATOR_HOST);
const projectId = process.env.GCLOUD_PROJECT
  || JSON.parse(readFileSync(join(here, '..', '..', '.firebaserc'), 'utf8')).projects.default;

let credential;
if (usingEmulator) {
  credential = undefined;
} else {
  const keyFile = process.env.GOOGLE_APPLICATION_CREDENTIALS || join(here, 'service-account.json');
  if (!existsSync(keyFile)) {
    console.error(`Thiếu khóa dịch vụ: ${keyFile}\nTải ở Firebase Console, Project settings, Service accounts, `
      + 'Generate new private key, lưu thành firebase/seed/service-account.json (file này không được commit).');
    process.exit(1);
  }
  credential = cert(JSON.parse(readFileSync(keyFile, 'utf8')));
}
initializeApp({ projectId, ...(credential ? { credential } : {}) });
const auth = getAuth();
const db = getFirestore();

// {"__ts": "ISO"} do bộ xuất ghi cho Timestamp, đổi lại thành Timestamp của Firestore
function revive(value) {
  if (Array.isArray(value)) return value.map(revive);
  if (value && typeof value === 'object') {
    if (typeof value.__ts === 'string') return Timestamp.fromDate(new Date(value.__ts));
    return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, revive(v)]));
  }
  return value;
}

console.log(`Project: ${projectId}${usingEmulator ? ' (emulator)' : ''}`);

for (const user of authUsers) {
  try {
    await auth.createUser({ uid: user.uid, email: user.email, password: user.password });
    console.log(`Auth: tạo ${user.loginId}`);
  } catch (error) {
    if (error.code === 'auth/uid-already-exists') {
      await auth.updateUser(user.uid, { email: user.email, password: user.password });
      console.log(`Auth: đã có ${user.loginId}, đặt lại mật khẩu mẫu`);
    } else if (error.code === 'auth/email-already-exists') {
      // Email đã tồn tại nhưng với UID khác — xóa và tạo lại với UID chuẩn
      const existing = await auth.getUserByEmail(user.email);
      await auth.deleteUser(existing.uid);
      await auth.createUser({ uid: user.uid, email: user.email, password: user.password });
      console.log(`Auth: tạo lại ${user.loginId} với uid chuẩn (uid cũ: ${existing.uid})`);
    } else {
      throw error;
    }
  }
}

let batch = db.batch();
let pending = 0;
let written = 0;
for (const { path, data } of docs) {
  batch.set(db.doc(path), revive(data));
  pending++;
  written++;
  if (pending >= 400) {
    await batch.commit();
    batch = db.batch();
    pending = 0;
  }
}
if (pending > 0) await batch.commit();
console.log(`Firestore: đã ghi ${written} document`);
console.log('Xong. Đăng nhập thử bằng tài khoản ở docs/TEST_CHECKLIST.md.');
