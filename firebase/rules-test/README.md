# Test Firestore Security Rules

Kiểm `firestore.rules` (gốc repo) bằng Firestore Emulator, không đụng project thật (project giả `demo-mav`, không cần đăng nhập Firebase).

Yêu cầu: Node 20 trở lên và **JDK 21 trở lên** (firebase-tools không chạy emulator với JDK cũ hơn; Android Studio có sẵn JDK 21 ở thư mục `jbr`, thêm `<Android Studio>/jbr/bin` vào PATH khi chạy).

```
cd firebase/rules-test
npm install
npm test
```

Các nhóm kiểm tra (mỗi ca có cả trường hợp được và bị từ chối): users (role bất biến, `mustChangePassword`, cán bộ tạo khách), accounts (chặn ghi `balance`, hạn mức trong policy, mở tài khoản kèm `accountDirectory`), installments, accountDirectory (get không list), auditLogs (chỉ create), notifications (T14), beneficiaries, dữ liệu tham chiếu, kyc, collection hoàn toàn lạ bị từ chối.

Rules v3.1 (khóa PIN): nhóm `v3.1` trong `rules.test.mjs` phát lại đúng các lần ghi `failedAuthCount`/`lockedUntil` của app và kiểm `users.unlockedAt` (chỉ Officer, phải bằng `request.time`).

Rules của dòng tiền (`transactions/`, `refCodes/`, `orders/`, cập nhật số dư bằng getAfter) nằm ở `ledger.rules.test.mjs`.

## Rules v2 và fixture của sổ cái

`ledger.rules.test.mjs` phát lại các lần ghi THẬT của sổ cái Java (`fixtures/ledger-scenarios.json`, 17 nghiệp vụ: chuyển nội bộ/liên ngân hàng, thất bại, hạn mức ngày, nạp, rút, thanh toán kèm đơn, khách tự mở sổ tiết kiệm, trả nợ, đáo hạn, tất toán sớm, quá hạn, đổi hạn mức) và 60 biến thể gian lận.

Fixture là file "golden" do JUnit sinh. Khi đổi `FirestoreTransferLedger`, `TransactionDocs`, `FirestoreMappers` hoặc use case dòng tiền mà test `RulesFixtureTest` đỏ:

```
set UPDATE_RULES_FIXTURES=1        (PowerShell: $env:UPDATE_RULES_FIXTURES=1)
.\gradlew.bat testDebugUnitTest --tests "*RulesFixtureTest*"
cd firebase\rules-test ; npm test
```
rồi commit cả fixture lẫn `firestore.rules` nếu phải sửa.
