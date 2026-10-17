# MAV Bank: Backlog (việc đã hoãn)

Cập nhật: 17/10/2026. Danh sách các việc cố ý để lại khi làm các khối Auth (Splash, Login, Quên mật khẩu, Thiết bị mới, Smart OTP), Khối 3 (Home, Tài khoản, Thông báo, Cá nhân), Khối 4 (Chuyển tiền) và Khối 5 (Cán bộ) với dữ liệu mock.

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
| 9 | ~~Home riêng cho cán bộ~~ (đã làm ở Khối 5) | `OfficerHomeFragment` thay màn tạm; Tổng quan, tạo khách hàng, eKYC, mở tài khoản, khoản vay đã có (dữ liệu mock) | Xem mục 19 đến 30 cho phần còn hoãn | UI Design (Cán bộ, Section 04) |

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

## Cán bộ (Khối 5)

Khối 5 đã làm: Tổng quan, Tạo khách hàng (thông tin, CCCD, khuôn mặt giả lập), Mở tài khoản (thanh toán, tiết kiệm), Khoản vay thế chấp (xem trước, lịch trả nợ), màn Thành công và audit log, trên dữ liệu mock trong bộ nhớ (`MockCustomerRepository`, `MockAuditLogRepository`, `MockInterestRateRepository`, `MockBankStore`). Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 19 | Camera thật cho CCCD và khuôn mặt | Màn CCCD chỉ đánh dấu "đã chụp" (ảnh mô phỏng); màn khuôn mặt tự chạy 3 giây rồi hoàn tất, độ khớp 96% là số cố định; không lưu ảnh hay vector | CameraX chụp CCCD (ML Kit nhận dạng khung, kiểm tra nét), ML Kit cắt mặt, TFLite tạo vector và so khớp với ảnh CCCD; lưu `kyc/{uid}` (ảnh nén + embedding) | Architecture mục 5 (eKYC); Security and Data Model B2; rủi ro T4 |
| 20 | Bắt đổi mật khẩu tạm ở lần đăng nhập đầu | Khách mới đăng nhập được bằng SĐT + mật khẩu tạm, nhưng không bị buộc đổi (màn Thành công vẫn ghi theo Figma là "khách sẽ phải đổi mật khẩu") | Cờ `mustChangePassword` trong `users/{uid}`, màn đổi mật khẩu chặn trước khi vào Home; mật khẩu tạm hết hạn sau N ngày | Product Definition mục 2; Security and Data Model B1 |
| 21 | Tra cứu khách hàng và hoàn tất eKYC cho khách chờ | Ô "Tra cứu khách hàng" và "Xem thêm" mở màn tạm (Figma chưa có màn); khách `PENDING_KYC` (mẫu: Võ Quốc Bảo) chưa có đường nào để hoàn tất eKYC; hủy giữa chừng thì bỏ nháp, không lưu hồ sơ chờ | Thiết kế màn tìm theo tên, CIF, SĐT, CCCD; sửa dữ liệu khách theo yêu cầu (ghi `EDIT_CUSTOMER`); tiếp tục eKYC cho hồ sơ chờ; khóa/mở khóa tài khoản | Product Definition mục 2; Security and Data Model B7 |
| 22 | Nối Firestore thay kho mock | Khách, audit log, lãi suất, tài khoản và lịch trả nợ nằm trong bộ nhớ, mất khi tắt app | `FirestoreCustomerRepository` (users), `FirestoreAuditLogRepository` (auditLogs), `FirestoreInterestRateRepository` (interestRates), mở tài khoản và lập khoản vay bằng một batch (account, accountDirectory, installments, auditLog); tạo user Auth thật | Architecture mục 4; Security and Data Model B1, B3, B6, B7 |
| 23 | Security Rules cho Officer | Chưa có Rules; việc kiểm tra vai trò chỉ ở `MainActivity`, `RoleGuard` trong use case | Rules: chỉ `role == OFFICER` mới tạo `users`, `accounts`, `accountDirectory`, `installments`, ghi `interestRates`; `auditLogs` chỉ `create`; `role` bất biến; `kyc` chỉ Officer ghi, chủ nhân không đọc ảnh | Security and Data Model B1, B2, B3, B7 |
| 24 | Giải ngân và nạp tiền ban đầu thành giao dịch thật | Số tiền nạp ban đầu (thanh toán, tiết kiệm) và giải ngân khoản vay chỉ tạo tài khoản với số dư tương ứng, không có `Transaction` và không cộng tiền vào tài khoản trả nợ | Loại giao dịch DEPOSIT và DISBURSEMENT đi qua pipeline chuẩn (có audit); quyết định có cộng gốc vay vào tài khoản trả nợ hay không | Architecture mục 4; Product Definition mục 6 |
| 25 | Màn chỉnh lãi suất tiết kiệm | `UpdateInterestRateUseCase` và `InterestRateRepository.update` đã có và có test, chưa có màn (Figma chưa vẽ) | Màn danh sách kỳ hạn và sửa lãi suất cho Officer, ghi `UPDATE_INTEREST_RATE`, gửi thông báo `RATE_CHANGED` cho khách đang gửi | Security and Data Model B6, B1 (notifications) |
| 26 | Khách mới chưa nhận được tiền chuyển khoản | `MockAccountDirectoryRepository` là danh sách cố định nên số tài khoản do cán bộ vừa mở không tra được tên ở màn "Tài khoản mới" | Cho `AccountDirectoryRepository` đọc từ kho tài khoản (hoặc `accountDirectory` trong Firestore, tạo cùng batch lúc mở tài khoản) | Security and Data Model B3b |
| 27 | Khách xem lịch trả nợ và thanh toán kỳ | `AccountRepository.getInstallments` đã có, chưa có màn ở phía khách; khoản vay do cán bộ lập hiện chỉ hiện ở danh sách tài khoản | Màn lịch trả nợ trong chi tiết khoản vay, nút "Thanh toán kỳ này" qua pipeline OTP, đánh dấu `OVERDUE` khi mở app | Security and Data Model B8 (quyết định 1) |
| 28 | Giá trị tài sản bảo đảm | Ô "Số tiền vay" ghi "Tối đa 70% giá trị tài sản bảo đảm" theo Figma nhưng không có trường giá trị tài sản nên chưa kiểm tra; chỉ giới hạn 10 triệu đến 50 tỷ, 1 đến 30 năm, lãi suất tới 30%/năm (`LoanInputRule`) | Thêm trường tài sản bảo đảm (loại, giá trị) và kiểm tra tỉ lệ vay; đưa các giới hạn vào `policy/main` | Product Definition mục 6 |
| 29 | Ưu đãi cố định N tháng rồi thả nổi | Chỉ có lãi suất cố định cả kỳ hạn | Tùy chọn ưu đãi trong `LoanTerms` và `LoanScheduler` (làm sau nếu còn thời gian theo Product Definition) | Product Definition mục 6 |
| 30 | Mật khẩu tạm đang giữ thô trong bộ nhớ mock | `MockCustomerRepository` lưu mật khẩu tạm dạng chuỗi để `MockAuthRepository` so khớp; không ghi log, không lưu đĩa | Bỏ khi dùng Firebase Auth thật (Auth giữ băm); không bao giờ ghi mật khẩu tạm vào Firestore hay audit log | Security and Data Model, Phần A |

## Ghi chú liên quan

- Quên mật khẩu hiện chỉ báo "đã gửi OTP" rồi quay về Login; chưa có màn nhập OTP và đặt mật khẩu mới (Figma chưa có).
- "Ghi nhớ đăng nhập" chỉ lưu số điện thoại để điền sẵn (đã làm); không giữ phiên, không lưu mật khẩu.
- Bàn phím màn OTP tự mở bằng `WindowInsetsController` sau 300ms; chưa kiểm chứng trên máy thật, cần test trên 3 cỡ máy.
- Khối 5: các màn cán bộ chưa kiểm tra trên Pixel 4a và Pixel 8 Pro (máy ảo có sẵn là Medium Phone, Pixel 7, Pixel 10 Pro); cần test đủ 3 cỡ theo CLAUDE.md.
- Khối 5: mã CIF của khách mẫu Võ Quốc Bảo là 0012347 (Figma ghi 0012345 trùng với Phạm Ngọc Anh).
