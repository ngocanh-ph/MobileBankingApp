# MAV Bank: Backlog (việc đã hoãn)

Cập nhật: 14/10/2026. Danh sách các việc cố ý để lại khi làm các khối Auth (Splash, Login, Quên mật khẩu, Thiết bị mới, Smart OTP) và Khối 3 (Home, Tài khoản, Thông báo, Cá nhân) với dữ liệu mock.

## Auth

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 1 | UseCase cho luồng Auth thật | `AuthViewModel` gọi thẳng `AuthRepository` vì luồng mock chỉ chuyển tiếp | Tách `LoginUseCase`, `VerifyDeviceUseCase`, `SetupSmartOtpUseCase`... khi có nghiệp vụ thật (đếm lần sai, kiểm tra thiết bị, đọc policy) | Architecture mục 2 (UI → ViewModel → UseCase → Repository) |
| 2 | Khóa tạm khi sai OTP/PIN nhiều lần | `MockAuthRepository` không đếm số lần sai | Đếm lần sai trong storage gắn Keystore và trong `users/{uid}`; vượt `otpMaxAttempts` thì khóa `lockMinutes` phút; TOTP chỉ nhận cửa sổ ±1 bước. Hai tham số đọc từ `policy/main` trong Firestore | Security and Data Model, rủi ro T6 và collection `policy/main` |
| 3 | Lưu PIN Smart OTP vào Android Keystore | PIN chỉ băm SHA-256 có salt lưu trong SharedPreferences; chưa có TOTP | Sinh khóa trong Keystore, mở bằng PIN hoặc vân tay, sinh mã TOTP theo RFC 6238; secret không bao giờ lên Firestore | Architecture mục 3 (bảng OTP) và mục 7; rủi ro T7, T10 |
| 4 | Đăng nhập sinh trắc | Nút "Đăng nhập bằng khuôn mặt" chỉ hiện thông báo placeholder | Quyết định phương thức: khuôn mặt (CameraX + ML Kit + TFLite, xem eKYC) hoặc vân tay `BiometricPrompt` làm dự phòng; gắn với thiết bị đã tin cậy | Architecture mục 5 (eKYC), UI Design (Login) |
| 5 | Nối Firebase Auth thay `MockAuthRepository` | Toàn bộ xác thực là mock (khách `0901234567`, cán bộ `officer01`, OTP cố định `123456`) | Viết `FirebaseAuthRepository` cùng interface `AuthRepository`, đổi lớp cài đặt trong `ServiceLocator`; thiết bị tin cậy lưu ở `users/{uid}/devices/{deviceId}`; khách hàng không tự đăng ký | Architecture mục 3, Security and Data Model (users, devices) |

## Home, Tài khoản, Thông báo, Cá nhân (Khối 3)

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 6 | Tính thu/chi trong tháng từ giao dịch thật | `MockTransactionRepository.getMonthlySummary` trả số cố định theo Figma (thu 18.548.990 ₫, chi 9.230.000 ₫) | Tính tổng thu/chi của tháng hiện tại từ các giao dịch SUCCESS của tài khoản (truy vấn `accountIds` array-contains + `createdAt`), tiền là long | Security and Data Model B4 (transactions) |
| 7 | Thông báo điều hướng theo deepLink | Bấm thông báo chỉ đánh dấu đã đọc; `deepLink` (ví dụ `account/3344345334`) chưa được dùng | Khi đã có màn đích, ánh xạ `deepLink` sang destination trong nav_graph và điều hướng sau khi đánh dấu đã đọc | Security and Data Model B1 (notifications.deepLink) |
| 8 | Lưu công tắc "Đăng nhập sinh trắc học" | Công tắc ở màn Cá nhân chỉ đổi hiển thị, không lưu | Lưu trạng thái theo thiết bị và dùng khi làm đăng nhập sinh trắc (xem mục 4) | UI Design (Cá nhân) |
| 9 | Home riêng cho cán bộ (Khối 5) | Cán bộ đăng nhập vào `OfficerHomePlaceholderFragment` ("Trang cán bộ, làm ở Khối 5") chỉ có nút Đăng xuất | Làm Tổng quan, tạo khách hàng, eKYC, mở tài khoản, tạo khoản vay theo Section 04 | UI Design (Cán bộ, Section 04) |

## Chuyển tiền (Khối 4a)

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 10 | Tìm người nhận theo số điện thoại | Ô tìm kiếm khớp tên, số tài khoản, tên ngân hàng; danh bạ chưa có trường số điện thoại | Thêm `phone` vào beneficiary nếu Figma/đề yêu cầu | Figma "Chọn người nhận" |
| 11 | Bảng phí và hạn mức từ Firestore, đặt hạn mức của khách | Bảng phí là số mô phỏng trong `Policy.simulatedDefault()`; hạn mức tài khoản chính (50 triệu/100 triệu) đặt cứng trong mock | Đọc `policy/main` thật, màn "Hạn mức giao dịch" cho khách tự đặt thấp hơn policy, Officer chỉnh bảng phí | Security and Data Model B3, B6 |
| 12 | Nhận biết thiết bị mới thật | "Thiết bị mới" chỉ giả lập bằng công tắc debug ở màn Cá nhân | Khi nối Firebase, so `deviceId` của giao dịch thành công gần nhất để nhận biết thiết bị mới thật | Architecture mục 4 |

## Chuyển tiền (Khối 4b)

Khối 4b đã làm: `TransferUseCase`/`TransactionService` trên kho mock trong bộ nhớ (`MockBankStore`), màn khuôn mặt (mô phỏng liveness), Smart OTP, Thành công, Thất bại. Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 13 | Smart OTP thật: PIN mở khóa Keystore rồi sinh mã TOTP 6 số, thay `MockOtpVerifier` | `MockOtpVerifier` chỉ nhận mã cố định `123456`; PIN đã tạo ở màn thiết lập hiện chưa được dùng khi chuyển tiền | PIN mở khóa khóa trong Android Keystore, sinh TOTP 6 số theo RFC 6238 qua `TotpOtpVerifier` (giữ interface `OtpVerifier`); ràng buộc OTP với số tiền và người nhận | Architecture mục 3, 4; rủi ro T3, T7 |
| 14 | Camera, ML Kit và TFLite cho khuôn mặt | `MockFaceVerifier` luôn đạt; màn khuôn mặt chỉ chạy các bước liveness giả lập theo thời gian | CameraX, ML Kit Face Detection kiểm liveness (chớp mắt, quay đầu), TFLite so khớp khuôn mặt, thay `MockFaceVerifier` | Architecture mục 5 (eKYC); rủi ro T4 |
| 15 | Khóa tạm khi sai OTP/PIN nhiều lần trong giao dịch | Sai quá 3 lần chỉ hủy giao dịch (màn Thất bại), thử lại được ngay | Đếm lần sai theo tài khoản, khóa `lockMinutes` theo `policy/main`, dùng chung với mục 2 | Security and Data Model, rủi ro T6 |
| 16 | Nối Firestore `runTransaction` thay kho mock | `InMemoryTransferLedger` giả lập tính atomic; txnId làm idempotency key chỉ trong bộ nhớ | `FirestoreTransferLedger`: trừ/cộng số dư, `dailyUsed`, ghi `transactions` và `notifications` trong một transaction; kiểm số dư và hạn mức phía server (rules) | Architecture mục 4; Security and Data Model B4, rủi ro T5 |
| 17 | Vân tay thay thế khuôn mặt | Nút "Dùng vân tay thay thế" ở màn khuôn mặt chỉ hiện thông báo | `BiometricPrompt` làm phương thức thay thế khi camera lỗi hoặc người dùng không dùng được khuôn mặt, ghi `authMethod` tương ứng | Architecture mục 5 |
| 18 | Số liệu mock rời rạc | Thu/chi trong tháng vẫn cố định (mục 6); lịch sử giờ có thể chứa dòng FAILED | Tính từ giao dịch thật, lọc hoặc đánh dấu giao dịch thất bại trong lịch sử | Security and Data Model B4 |

## Ghi chú liên quan

- Quên mật khẩu hiện chỉ báo "đã gửi OTP" rồi quay về Login; chưa có màn nhập OTP và đặt mật khẩu mới (Figma chưa có).
- "Ghi nhớ đăng nhập" chỉ lưu số điện thoại để điền sẵn (đã làm); không giữ phiên, không lưu mật khẩu.
- Bàn phím màn OTP tự mở bằng `WindowInsetsController` sau 300ms; chưa kiểm chứng trên máy thật, cần test trên 3 cỡ máy.
