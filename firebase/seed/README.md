# Nạp dữ liệu mẫu lên Firebase

Dùng một lần sau khi tạo project Firebase (gói Spark, 0 đồng). App không có nút nạp dữ liệu; việc này làm ở máy phát triển.

1. Firebase Console: bật **Authentication, Email/Password** và tạo **Firestore Database** (chế độ nào cũng được, Admin SDK bỏ qua rules).
2. Project settings, Service accounts, **Generate new private key**, lưu thành `firebase/seed/service-account.json`. File này nằm trong `.gitignore`, **không commit**.
3. Kiểm `.firebaserc` trỏ đúng project id của bạn.
4. Chạy:

```bash
cd firebase/seed
npm install
npm run seed
```

`npm run seed` xuất dữ liệu bằng chính mapper của app (`SeedDataExporter`, cần JDK như khi build app) rồi nạp 4 user Auth và khoảng 380 document. Chạy lại được: user đã có thì đặt lại mật khẩu mẫu, document ghi đè theo id, ngày tháng tính lại theo hôm nay.

Chỉ kiểm tra dữ liệu, không kết nối Firebase: `node seed.mjs --dry`.
Tài khoản và mật khẩu demo: đầu `docs/TEST_CHECKLIST.md`.
Sau khi nạp xong mới publish `firestore.rules` (Rules v2 chặn client sửa số dư).
