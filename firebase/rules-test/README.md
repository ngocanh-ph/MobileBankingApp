# Test Firestore Security Rules

Kiểm `firestore.rules` (gốc repo) bằng Firestore Emulator, không đụng project thật (project giả `demo-mav`, không cần đăng nhập Firebase).

Yêu cầu: Node 20 trở lên và **JDK 21 trở lên** (firebase-tools không chạy emulator với JDK cũ hơn; Android Studio có sẵn JDK 21 ở thư mục `jbr`, thêm `<Android Studio>/jbr/bin` vào PATH khi chạy).

```
cd firebase/rules-test
npm install
npm test
```

Các nhóm kiểm tra (mỗi ca có cả trường hợp được và bị từ chối): users (role bất biến, `mustChangePassword`, cán bộ tạo khách), accounts (chặn ghi `balance`, hạn mức trong policy, mở tài khoản kèm `accountDirectory`), installments, accountDirectory (get không list), auditLogs (chỉ create), notifications (T14), beneficiaries, dữ liệu tham chiếu, kyc, collection chưa có Rules (transactions).

Khối giao dịch sau này thêm Rules cho `transactions/` (getAfter, txnId, dailyUsed) thì thêm ca vào `rules.test.mjs`.
