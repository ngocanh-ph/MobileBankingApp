# MAV Bank: Backlog (việc đã hoãn)

Cập nhật: 25/10/2026. Danh sách các việc cố ý để lại khi làm các khối Auth (Splash, Login, Quên mật khẩu, Thiết bị mới, Smart OTP), Khối 3 (Home, Tài khoản, Thông báo, Cá nhân), Khối 4 (Chuyển tiền), Khối 5 (Cán bộ) và Khối 6 (Tiện ích) với dữ liệu mock.

## Auth

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 1 | UseCase cho luồng Auth thật | `AuthViewModel` gọi thẳng `AuthRepository` vì luồng mock chỉ chuyển tiếp | Tách `LoginUseCase`, `VerifyDeviceUseCase`, `SetupSmartOtpUseCase`... khi có nghiệp vụ thật (đếm lần sai, kiểm tra thiết bị, đọc policy) | Architecture mục 2 (UI → ViewModel → UseCase → Repository) |
| 2 | Khóa tạm khi sai OTP/PIN nhiều lần | `MockAuthRepository` không đếm số lần sai | Đếm lần sai trong storage gắn Keystore và trong `users/{uid}`; vượt `otpMaxAttempts` thì khóa `lockMinutes` phút; TOTP chỉ nhận cửa sổ ±1 bước. Hai tham số đọc từ `policy/main` trong Firestore | Security and Data Model, rủi ro T6 và collection `policy/main` |
| 3 | Lưu PIN Smart OTP vào Android Keystore | PIN chỉ băm SHA-256 có salt lưu trong SharedPreferences; chưa có TOTP | Sinh khóa trong Keystore, mở bằng PIN hoặc vân tay, sinh mã TOTP theo RFC 6238; secret không bao giờ lên Firestore | Architecture mục 3 (bảng OTP) và mục 7; rủi ro T7, T10 |

## Home, Tài khoản, Thông báo, Cá nhân (Khối 3)

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 7 | Thông báo điều hướng theo deepLink | Bấm thông báo chỉ đánh dấu đã đọc; `deepLink` (ví dụ `account/3344345334`) chưa được dùng | Khi đã có màn đích (nay đã có chi tiết tiết kiệm, khoản vay, lịch sử), ánh xạ `deepLink` sang destination trong nav_graph và điều hướng sau khi đánh dấu đã đọc | Security and Data Model B1 (notifications.deepLink) |
| 9 | ~~Home riêng cho cán bộ~~ (đã làm ở Khối 5) | `OfficerHomeFragment` thay màn tạm; Tổng quan, tạo khách hàng, eKYC, mở tài khoản, khoản vay đã có (dữ liệu mock) | Xem mục 19 đến 29 cho phần còn hoãn | UI Design (Cán bộ, Section 04) |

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
| 13 | Smart OTP thật: khóa trong Keystore, sinh TOTP khi xác nhận giao dịch | Khối 8b: PIN đã tạo ở màn thiết lập NAY được kiểm khi xác nhận giao dịch (`MockOtpVerifier` gọi `SmartOtpManager.verifyPin`); màn Quản lý Smart OTP hiện mã TOTP mức mock (`TotpGenerator`, RFC 6238, khóa dẫn xuất từ người dùng và thiết bị); chưa có Keystore, giao dịch vẫn nhập PIN chứ chưa nhập mã TOTP | PIN mở khóa khóa trong Android Keystore, giao dịch xác nhận bằng mã TOTP 6 số (`TotpOtpVerifier`, giữ interface `OtpVerifier`); ràng buộc OTP với số tiền và người nhận | Architecture mục 3, 4; rủi ro T3, T7 |
| 14 | Camera, ML Kit và TFLite cho khuôn mặt | `MockFaceVerifier` luôn đạt; màn khuôn mặt chỉ chạy các bước liveness giả lập theo thời gian | CameraX, ML Kit Face Detection kiểm liveness (chớp mắt, quay đầu), TFLite so khớp khuôn mặt, thay `MockFaceVerifier` | Architecture mục 5 (eKYC); rủi ro T4 |
| 15 | Khóa tạm khi sai OTP/PIN nhiều lần trong giao dịch | Sai quá 3 lần chỉ hủy giao dịch (màn Thất bại), thử lại được ngay | Đếm lần sai theo tài khoản, khóa `lockMinutes` theo `policy/main`, dùng chung với mục 2 | Security and Data Model, rủi ro T6 |
| 16 | Nối Firestore `runTransaction` thay kho mock | `InMemoryTransferLedger` giả lập tính atomic; txnId làm idempotency key chỉ trong bộ nhớ | `FirestoreTransferLedger`: trừ/cộng số dư, `dailyUsed`, ghi `transactions` và `notifications` trong một transaction; kiểm số dư và hạn mức phía server (rules) | Architecture mục 4; Security and Data Model B4, rủi ro T5 |
| 17 | Vân tay thay thế khuôn mặt | Nút "Dùng vân tay thay thế" ở màn khuôn mặt chỉ hiện thông báo | `BiometricPrompt` làm phương thức thay thế khi camera lỗi hoặc người dùng không dùng được khuôn mặt, ghi `authMethod` tương ứng | Architecture mục 5 |

## Cán bộ (Khối 5)

Khối 5 đã làm: Tổng quan, Tạo khách hàng (thông tin, CCCD, khuôn mặt giả lập), Mở tài khoản (thanh toán, tiết kiệm), Khoản vay thế chấp (xem trước, lịch trả nợ), màn Thành công, audit log, và nạp tiền ban đầu hoặc giải ngân khoản vay đi qua `TransactionService.deposit` (giao dịch DEPOSIT có lịch sử, thông báo, audit, chống ghi trùng theo `txnId`), trên dữ liệu mock trong bộ nhớ (`MockCustomerRepository`, `MockAuditLogRepository`, `MockInterestRateRepository`, `MockBankStore`). Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 19 | Camera thật cho CCCD và khuôn mặt | Màn CCCD chỉ đánh dấu "đã chụp" (ảnh mô phỏng); màn khuôn mặt tự chạy 3 giây rồi hoàn tất, độ khớp 96% là số cố định; không lưu ảnh hay vector | CameraX chụp CCCD (ML Kit nhận dạng khung, kiểm tra nét), ML Kit cắt mặt, TFLite tạo vector và so khớp với ảnh CCCD; lưu `kyc/{uid}` (ảnh nén + embedding) | Architecture mục 5 (eKYC); Security and Data Model B2; rủi ro T4 |
| 21 | Hoàn tất eKYC cho khách chờ, sửa dữ liệu khách | Khối 8b đã làm màn Tra cứu khách hàng (tên, SĐT, CCCD, CIF) để chọn khách mở tài khoản; khách `PENDING_KYC` (mẫu: Võ Quốc Bảo) vẫn chưa có đường hoàn tất eKYC; hủy giữa chừng thì bỏ nháp | Sửa dữ liệu khách theo yêu cầu (ghi `EDIT_CUSTOMER`); tiếp tục eKYC cho hồ sơ chờ; khóa/mở khóa tài khoản | Product Definition mục 2; Security and Data Model B7 |
| 22 | Nối Firestore thay kho mock | Khách, audit log, lãi suất, tài khoản và lịch trả nợ nằm trong bộ nhớ, mất khi tắt app | `FirestoreCustomerRepository` (users), `FirestoreAuditLogRepository` (auditLogs), `FirestoreInterestRateRepository` (interestRates), mở tài khoản và lập khoản vay bằng một batch (account, accountDirectory, installments, auditLog); tạo user Auth thật | Architecture mục 4; Security and Data Model B1, B3, B6, B7 |
| 23 | Security Rules cho Officer | Chưa có Rules; việc kiểm tra vai trò chỉ ở `MainActivity`, `RoleGuard` trong use case | Rules: chỉ `role == OFFICER` mới tạo `users`, `accounts`, `accountDirectory`, `installments`, ghi `interestRates`; `auditLogs` chỉ `create`; `role` bất biến; `kyc` chỉ Officer ghi, chủ nhân không đọc ảnh | Security and Data Model B1, B2, B3, B7 |
| 25 | Khách mới chưa nhận được tiền chuyển khoản | `MockAccountDirectoryRepository` là danh sách cố định nên số tài khoản do cán bộ vừa mở không tra được tên ở màn "Tài khoản mới" | Cho `AccountDirectoryRepository` đọc từ kho tài khoản (hoặc `accountDirectory` trong Firestore, tạo cùng batch lúc mở tài khoản) | Security and Data Model B3b |
| 27 | Giá trị tài sản bảo đảm | Ô "Số tiền vay" ghi "Tối đa 70% giá trị tài sản bảo đảm" theo Figma nhưng không có trường giá trị tài sản nên chưa kiểm tra; chỉ giới hạn 10 triệu đến 50 tỷ, 1 đến 30 năm, lãi suất tới 30%/năm (`LoanInputRule`) | Thêm trường tài sản bảo đảm (loại, giá trị) và kiểm tra tỉ lệ vay; đưa các giới hạn vào `policy/main` | Product Definition mục 6 |
| 28 | Ưu đãi cố định N tháng rồi thả nổi | Chỉ có lãi suất cố định cả kỳ hạn | Tùy chọn ưu đãi trong `LoanTerms` và `LoanScheduler` (làm sau nếu còn thời gian theo Product Definition) | Product Definition mục 6 |

## Tiện ích (Khối 6)

Khối 6 đã làm: màn Tiện ích, hóa đơn điện nước, nạp điện thoại, vé máy bay, vé phim, khách sạn, mua sắm, xác nhận đơn hàng và nạp tiền qua VNPay giả lập, trên dữ liệu mock trong bộ nhớ. Thanh toán đi qua đúng `TransactionService.pay` (cùng hạn mức, `BiometricRule`, Smart OTP, idempotency theo `txnId` như chuyển tiền); nạp qua cổng tạo giao dịch DEPOSIT chỉ khi chữ ký HMAC SHA512 hợp lệ. Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 30 | Thay `MockPaymentGateway` bằng VNPay sandbox thật | Trang thanh toán là HTML giả trong `assets/mock_vnpay`; `MockVnPayServer` (phía "máy chủ VNPay") ký kết quả ngay trong app để mô phỏng; khóa `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` tự sinh trong `local.properties` | Đăng ký tài khoản sandbox VNPay lấy `tmnCode` và `hashSecret` thật; `VnPayGateway` cài `PaymentGateway`: tạo URL tới `sandbox.vnpayment.vn`, mở bằng WebView hoặc trình duyệt, nhận return URL và kiểm chữ ký bằng `verifyReturn`. Không có IPN vì không có server nên tiền chỉ cộng dựa vào return URL (rủi ro T13 mức trung bình); bỏ `MockVnPayServer`, `GatewayReturnSimulator` và trang giả | Architecture mục 2; Security and Data Model T13, T10 |
| 31 | Lịch sử đơn hàng | `OrderRepository.findByOwner` đã có, chưa có màn; mã vé và mã đơn chỉ hiện ở màn Thành công | Màn "Đơn của tôi" xem lại vé, ghế, mã đơn, trạng thái; mở từ Trang chủ hoặc Cá nhân | Security and Data Model B5 |
| 32 | Tồn kho thật trên Firestore | Tồn kho vé, phòng, sản phẩm giữ trong bộ nhớ (`MockCatalogProvider`), mất khi tắt app; ngày bay và suất chiếu tính từ hôm nay | `catalog/{itemId}` trên Firestore; trừ tồn kho trong cùng `runTransaction` với trừ tiền để không bán quá số lượng; Officer quản lý danh mục | Security and Data Model B6 |
| 33 | Hủy và hoàn tiền đơn | `OrderStatus.REFUNDED` và `Transaction.Status.REVERSED` đã có nhưng chưa dùng; không có đường hủy đơn | Hủy đơn theo luật từng loại (vé máy bay, khách sạn, sản phẩm), giao dịch hoàn tiền qua pipeline có audit, trả lại tồn kho | Product Definition mục 5 (trạng thái giao dịch) |
| 34 | Provider thật cho hóa đơn, nạp điện thoại, vé | `MockBillProvider` giữ trạng thái "đã thanh toán" trong bộ nhớ; mã khách hàng mẫu `PE0123456789` (điện) và `WA0123456789` (nước) chỉ trả được một lần mỗi lần mở app | Cài `UtilityProvider` gọi API thật hoặc sandbox, đổi lớp trong `ServiceLocator.payUtilityUseCase` | Architecture mục 2 (nguyên tắc 3) |
| 35 | Mua nhiều mặt hàng, chọn ghế cụ thể | Mỗi đơn một mặt hàng; ghế phim tự xếp liên tiếp theo số ghế đã bán; ngày, số đêm, số khách của khách sạn cố định theo Figma ("Đà Nẵng · 1 đêm · 2 khách") | Giỏ hàng nhiều dòng, sơ đồ ghế, form chọn ngày và số khách | Figma Section 05 |
| 36 | Mục Tiện ích ở thanh điều hướng dưới | Bottom nav chỉ có 4 tab và nút Chuyển tiền; Tiện ích mở từ lối tắt ở Trang chủ | Quyết định có thêm lối vào ở thanh dưới hay không (Figma chưa có) | UI Design (Bottom Nav) |
| 37 | Thiết lập khóa cổng thanh toán cho thành viên mới | `local.properties` không được commit nên máy khác không có khóa: màn Nạp tiền báo "chưa được cấu hình" | Mỗi người thêm `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` (giá trị bất kỳ cho bản mock) vào `local.properties`; khi dùng sandbox thật dùng khóa VNPay cấp | CLAUDE.md (key không commit) |

## Bản đồ và Chatbot (Khối 7)

Khối 7 đã làm: bản đồ chi nhánh (osmdroid/OpenStreetMap, marker, lọc, danh sách gần nhất, nút Chỉ đường và Gọi), chỉ đường đi bộ (OpenRouteService, dự phòng đường thẳng) và chatbot theo luật có deep link, trên dữ liệu mock. Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 38 | Khóa OpenRouteService thật | `ORS_API_KEY` đọc từ `local.properties` vào BuildConfig; thiếu key hoặc lỗi mạng/hết hạn mức thì `FallbackRoutingService` dùng đường thẳng x1,3 và màn Chỉ đường báo "Đang dùng ước tính" (không có chỉ dẫn từng bước) | Đăng ký key miễn phí tại openrouteservice.org (không cần thẻ), điền `ORS_API_KEY` vào `local.properties`; theo dõi hạn mức free (2.000 lượt/ngày) | Architecture mục 2 và 10 (rủi ro hết hạn mức) |
| 39 | Lớp LLM cho chatbot (Gemini free tier) | `LlmIntentClient` chỉ có `NoopLlmClient`: câu luật không hiểu thì trả gợi ý. Engine đã che mọi dãy chữ số trước khi hỏi lớp 2 | Cài `GeminiIntentClient` chỉ trả JSON `{intent}`; xác minh điều kiện free tier trước (gói free có thể dùng dữ liệu để cải thiện sản phẩm) nên KHÔNG gửi dữ liệu người dùng thật (số dư, giao dịch, tên, số tài khoản); key để trong `local.properties`, không commit | Architecture mục 6 |
| 40 | Chi nhánh trên Firestore | `MockBranchRepository` có 6 điểm cố định (5 chi nhánh và 1 ATM), mọi điểm dùng số tổng đài 1900 6868 | Collection `branches/{id}` (thêm trường `type`: BRANCH hoặc ATM), Officer quản lý; mỗi chi nhánh có số điện thoại riêng | Security and Data Model B6 |
| 41 | Giờ mở cửa theo ngày | `openHours` là một khung giờ cố định mỗi ngày, chưa tính thứ bảy, chủ nhật và ngày lễ | Lịch mở cửa theo thứ; "Đang mở cửa" tính theo lịch | Figma Section 06 |
| 42 | Ô lọc và icon bộ lọc trên bản đồ | Chip Chi nhánh/ATM/Đang mở cửa hoạt động; icon sliders của Figma bỏ vì chưa có màn lọc nâng cao; ô tìm theo tên và địa chỉ | Màn lọc nâng cao nếu cần (khoảng cách, dịch vụ) | Figma Section 06 |
| 43 | Chỉ dẫn từng bước và nút "Bắt đầu" | "Bắt đầu" chỉ phóng to về vị trí xuất phát; không có điều hướng theo thời gian thực | Theo dõi vị trí liên tục, nhắc rẽ; hoặc mở ứng dụng bản đồ ngoài | Figma Section 06 |
| 44 | Kiểm tra bản đồ trên máy thật và 3 cỡ màn hình | Chưa chạy được trên máy ảo (màn đen), chưa kiểm chứng xoay màn hình, quyền vị trí, tải tile | Test trên Pixel 4a, Medium Phone, Pixel 8 Pro và một máy thật; kiểm tra xoay và quay lại màn bản đồ | CLAUDE.md (Responsive) |
| 45 | Lối vào Bản đồ và Trợ lý từ Tiện ích | Figma màn Tiện ích không có lối vào bản đồ hay chatbot nên chỉ mở từ Trang chủ | Quyết định có thêm lối vào ở Tiện ích hay Cá nhân | UI Design |

## Thống kê, tiết kiệm, khoản vay, lịch sử, sao kê (Khối 8a)

Khối 8a đã làm: Thống kê (biểu đồ tròn và cột tự vẽ bằng Canvas, số tính từ giao dịch thật, thay số thu/chi đặt cứng), chi tiết tiết kiệm (lãi theo công thức, đáo hạn lười, tất toán trước hạn), chi tiết khoản vay (lịch trả nợ, trả kỳ này qua pipeline chuẩn, quá hạn khi mở app, nhắc nợ), Lịch sử giao dịch (lọc, tìm, nhóm theo ngày, chi tiết) và xuất sao kê PDF cục bộ. Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 46 | Sao kê có chữ ký số | PDF tạo cục bộ bằng `PdfDocument`, chỉ có dòng "Sao kê minh họa, không có giá trị pháp lý"; không ký, không có mã xác thực | Cloud Function (hoặc dịch vụ ký) tạo PDF/A có chữ ký số và mã QR tra cứu; lưu bản sao đã ký để đối chiếu | Architecture mục 8 (đánh đổi 1) |
| 47 | Lịch sử đồng bộ từ Firestore có phân trang | `MockTransactionRepository` đọc toàn bộ giao dịch trong bộ nhớ; Lịch sử và Thống kê tải hết một lần | Truy vấn `transactions` theo `accountIds` array-contains + `createdAt` giảm dần, `limit` và `startAfter` khi cuộn; Thống kê dùng bản tổng hợp theo tháng thay vì quét toàn bộ (giới hạn đọc của Spark) | Security and Data Model B4 (index accountIds + createdAt) |
| 48 | Đáo hạn lười và trả nợ trên Firestore | `SettleMaturedSavingUseCase` và `LoanRepaymentUseCase` chạy trên `InMemoryTransferLedger` (idempotent theo txnId `settle-<số sổ>`); ledger chưa có bản Firestore | `FirestoreTransferLedger.atomically` ánh xạ sang `runTransaction`: đổi trạng thái sổ, cộng tiền, ghi giao dịch trong một lần; Rules không cho client tự đổi `settled` ngoài mẫu hợp lệ | Security and Data Model B8 (quyết định 1, 2) |
| 50 | Ngày thanh toán và `paidTxnId` của kỳ trả nợ | `Installment` chưa lưu `paidTxnId` và ngày trả; chỉ có trạng thái PAID | Thêm `paidTxnId`, `paidAt` vào installments để đối chiếu với giao dịch LOAN_REPAYMENT | Security and Data Model B3 (installments) |
| 51 | Trả nợ trước hạn một phần, phạt quá hạn | Chỉ trả đúng kỳ chưa trả sớm nhất, đủ số tiền kỳ; quá hạn chỉ đánh dấu và nhắc, không tính lãi phạt | Trả thêm gốc, tất toán khoản vay sớm, lãi phạt chậm trả theo policy | Product Definition mục 6 |
| 52 | Dữ liệu mẫu tính theo ngày hiện tại | Sổ tiết kiệm mẫu đáo hạn sau 6 ngày, khoản vay mẫu có kỳ 1 sau 28 ngày, giao dịch mẫu 6 tháng tính từ tháng hiện tại (số dư hiện tại luôn là 4.055.000 ₫); khác Figma ở số tổng thu/chi của Thống kê | Bỏ khi nối Firestore (dữ liệu thật) | Figma Section 07 |
| 53 | Lối vào Thống kê, tiết kiệm, khoản vay từ Trang chủ | Trang chủ chỉ có "Xem tất cả" mở Lịch sử; tiết kiệm và khoản vay mở từ danh sách tài khoản, Thống kê từ thanh điều hướng (Figma Trang chủ không có thêm lối tắt) | Quyết định có thêm thẻ tóm tắt tiết kiệm, khoản vay ở Trang chủ hay không | UI Design |
| 54 | Sao kê cho tài khoản tiết kiệm và khoản vay, định dạng CSV | Chỉ xuất sao kê tài khoản thanh toán, định dạng PDF (Figma chỉ có PDF); nút "Lưu vào máy" của Figma được thay bằng "Mở" (xem PDF rồi lưu từ ứng dụng đọc PDF) | Chọn thêm loại tài khoản, CSV nếu cần; lưu vào Tải xuống bằng `ACTION_CREATE_DOCUMENT` | Figma Section 07 |
| 55 | Kiểm tra Khối 8a trên máy và 3 cỡ màn hình | Chưa chạy được trên máy ảo (màn đen); chưa kiểm chứng biểu đồ, PDF tiếng Việt, FileProvider, chia sẻ, xoay màn hình | Test trên Pixel 4a, Medium Phone, Pixel 8 Pro và máy thật; mở PDF bằng ít nhất một ứng dụng đọc PDF | CLAUDE.md (Responsive) |

## Cài đặt và bảo mật (Khối 8b)

Khối 8b đã làm: Thông tin cá nhân (chỉ đọc), Đổi mật khẩu (độ mạnh, điều kiện, kèm bước BẮT BUỘC ở lần đăng nhập đầu của khách do cán bộ tạo), Hạn mức giao dịch (cần Smart OTP, ghi audit), Thiết bị đã đăng nhập, Quản lý Smart OTP (đổi PIN, hủy kích hoạt, mã TOTP mock), Danh bạ người nhận (thêm, xóa), đăng nhập sinh trắc học bằng BiometricPrompt, Tra cứu khách hàng của cán bộ. Đã xóa `PlaceholderFragment`. Khách KHÔNG tự sửa email, địa chỉ (đề bài: dữ liệu cá nhân chỉ Officer sửa), nên không có mục hoãn "khách tự sửa"; `UpdateProfileUseCase` phục vụ màn "Sửa thông tin khách" của cán bộ (chưa có màn). Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 56 | Dùng sinh trắc học để mở khóa Smart OTP | Công tắc ở màn Quản lý Smart OTP bật qua BiometricPrompt và lưu cờ (`SecurityPreferences`), nhưng màn nhập Smart OTP khi xác nhận giao dịch chưa đọc cờ này: vẫn phải nhập PIN | Thêm hợp đồng `AuthStepHost.onBiometricUnlocked()` cho 5 host (chuyển tiền, tiện ích, sản phẩm, cài đặt) và nút sinh trắc ở màn Smart OTP; khóa Smart OTP trong Keystore chỉ mở được bằng sinh trắc | Architecture mục 3; rủi ro T7 |
| 57 | Vân tay thay thế khuôn mặt (ghi OTP_FINGERPRINT) | Nút "Dùng vân tay thay thế" ở màn khuôn mặt vẫn chỉ báo "sẽ có ở phiên bản sau" | `BiometricPrompt` làm phương thức thay thế, thêm `AuthMethod.OTP_FINGERPRINT` (đúng Security and Data Model B4) và nhánh trong 4 host xác thực | Product Definition mục 5; B4 (authMethod) |
| 58 | Lịch sử 3 mật khẩu gần nhất | Mật khẩu mới chỉ phải khác MẬT KHẨU HIỆN TẠI (Figma ghi "Khác 3 mật khẩu gần nhất") vì kho mật khẩu mock chưa giữ lịch sử | Làm cùng lúc nối Firebase Auth (mục 60): lưu băm các mật khẩu cũ (Firebase Auth không cung cấp, cần bảng riêng) và từ chối trùng 3 lần gần nhất. Đến lúc đó giữ "Khác mật khẩu hiện tại" | Figma Section 08 |
| 60 | Thiết bị trên Firestore, khóa tạm | Mật khẩu và cờ `mustChangePassword` đã ở Firebase Auth và `users/{uid}` (Khối 9). Thiết bị đã đăng nhập vẫn giữ trong bộ nhớ, mất khi tắt app; thiết bị khác chỉ là dữ liệu mẫu nên "xóa thiết bị" chỉ có hiệu lực trong mô phỏng. Chưa đếm lần sai (`failedAuthCount`, `lockedUntil`) | `users/{uid}/devices` (Rules đã có), thu hồi phiên thiết bị bị xóa; khóa tạm khi sai mật khẩu hoặc PIN nhiều lần (mục 2, 15). Đếm lần sai ở client cần Rules cho phép chủ nhân ghi 2 trường này | Security and Data Model T6, T7, B1 |
| 61 | Đăng nhập sinh trắc học chưa khóa Keystore | Khối 9: `loginWithBiometric` mở lại phiên bằng token Firebase Auth còn lưu (chỉ giữ khi khách đã bật sinh trắc học, đăng xuất thì token được giữ lại). Token do Firebase SDK lưu, chưa gắn khóa Keystore sinh trắc, chưa thu hồi khi đổi mật khẩu | Khóa Keystore gắn sinh trắc bọc refresh token; thu hồi khi đổi mật khẩu | Architecture mục 7 |
| 62 | Nhận tiền bằng mã QR và hồ sơ "Nhận tiền" | "Nhận tiền" ở Chi tiết tài khoản chỉ hiện số tài khoản, cho sao chép và chia sẻ dạng chữ (không có trong Figma) | Mã QR VietQR cho số tài khoản (tự vẽ bằng Canvas, không thư viện) kèm số tiền tùy chọn | Figma Section 02 |
| 63 | Kiểm tra Khối 8b trên máy thật và 3 cỡ màn hình | Chưa chạy được trên máy ảo (màn đen): chưa kiểm chứng BiometricPrompt, FLAG_SECURE, đổi mật khẩu bắt buộc, đếm ngược mã Smart OTP, xoay màn hình | Làm theo docs/TEST_CHECKLIST.md trên Pixel 4a, Medium Phone, Pixel 8 Pro và một máy thật có vân tay | CLAUDE.md (Responsive) |

Khối Cán bộ (Tra cứu, Sửa thông tin khách, Lãi suất) đã làm theo Figma Section 04 mới (115:1432, 115:1487, 115:1536). Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 65 | Trạng thái khóa tài khoản khách | Figma Tra cứu có huy hiệu "Đã khóa" nhưng `CustomerStatus` chỉ có `PENDING_KYC` và `ACTIVE`, chưa có thao tác khóa | Làm ở giai đoạn Firebase: `users/{uid}.status` là `ACTIVE` hoặc `LOCKED`, Officer khóa và mở khóa (ghi audit, thông báo `ACCOUNT_LOCKED`), Firestore Rules và đăng nhập chặn tài khoản `LOCKED`, huy hiệu "Đã khóa" ở Tra cứu | Figma 115:1432; Security and Data Model T7 |
| 66 | Sửa SĐT không đổi tên đăng nhập Firebase | Khối 9: đổi SĐT chỉ sửa `users/{uid}.phone`; email Auth (`<sđt lúc tạo>@mavbank.app`) giữ nguyên vì client không đổi được email của user khác, nên khách vẫn đăng nhập bằng SĐT cũ. Thiết bị tin cậy và OTP chưa gắn với số cũ | Cần Admin SDK (Cloud Functions, không dùng được trên Spark) hoặc đổi thiết kế đăng nhập (tra `phone` sang email qua collection công khai chỉ-get); thu hồi phiên và thiết bị của số cũ, gửi `SECURITY_ALERT` | Security and Data Model T6, T7 |
| 67 | Phân trang danh sách Tra cứu | Danh sách khách nằm trong `NestedScrollView` (khớp Figma, ghi chú ở cuối danh sách) nên mọi dòng được dựng cùng lúc | Khi nối Firestore: truy vấn theo trang hoặc tìm phía server; đưa ghi chú xuống footer của `RecyclerView` | Figma 115:1432 |

## Firebase (Khối 9, 10)

Từ Khối 9, `USE_FIREBASE=true` trong local.properties chạy bằng Firebase Spark; `false` hoặc thiếu chạy dữ liệu mock (demo offline, unit test). Các việc dưới đây chưa làm vì thuộc khối giao dịch hoặc cần server.

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 70 | Đăng nhập bằng CCCD chưa dùng được | Email Auth chỉ ánh xạ từ SĐT hoặc tên cán bộ nên Firebase chưa đăng nhập được bằng CCCD (bản mock vẫn được) | Cần collection tra CCCD sang email công khai chỉ-get (lộ liên kết CCCD và SĐT) hoặc bỏ CCCD khỏi ô đăng nhập khi dùng Firebase | Product Definition |
| 71 | Quên mật khẩu và OTP thiết bị mới vẫn mô phỏng | Email giả `@mavbank.app` không có hộp thư thật; OTP thiết bị mới cố định `123456`; thiết bị tin cậy ở SharedPreferences | Cần kênh gửi thật (email thật, SMS hoặc Smart OTP đã kích hoạt trên thiết bị cũ). Phương án 0 đồng: cán bộ đặt lại mật khẩu tạm tại quầy | Security and Data Model T7 |
| 72 | Khóa tài khoản Officer, `LOCKED` | `CustomerStatus` chưa có `LOCKED`; Rules v1 cho cán bộ đổi `accounts.status` ACTIVE/FROZEN nhưng chưa có thao tác ở app (mục 65) | Thêm `LOCKED` ở `users` và Rules, đăng nhập chặn user `LOCKED` | Figma 115:1432 |
| 73 | `policy/main` và `banks`, `branches` chỉ sửa trong console | Rules v1 cấm ghi từ client | Màn Officer chỉnh policy nếu cần (kèm audit) | Architecture mục 2, nguyên tắc 5 |
| 74 | Hai cán bộ tạo khách cùng lúc có thể trùng CIF | `nextCif()` đọc CIF lớn nhất rồi cộng 1, không nguyên tử | Counter document + transaction khi có nhiều cán bộ | Security and Data Model B1 |
| 75 | Tạo user Auth mồ côi khi mất mạng giữa chừng | `register` tạo Auth rồi ghi batch; batch lỗi thì thử xóa Auth, nhưng xóa cũng có thể lỗi (khi đó SĐT bị chiếm trong Auth mà không có hồ sơ) | Dọn thủ công trong console (Authentication) hoặc job dọn khi có server | Security and Data Model, "Điểm kỹ thuật cần biết sớm" |
| 76 | Sổ cái Firestore chưa được kiểm trên Firestore thật | `FirestoreDocRunner` (runTransaction, đọc ngoài giao dịch) chỉ được kiểm gián tiếp: logic sổ cái chạy trên Firestore giả ép đúng ràng buộc của SDK, Rules chạy trên Emulator với chính các lần ghi của sổ cái. Chưa chạy SDK thật trên thiết bị | Chạy TEST_CHECKLIST mục H trên máy ảo; nếu SDK ném lỗi đọc sau ghi hoặc hết 5 lần thử thì sửa `FirestoreTransferLedger` | Security and Data Model G4 |
| 77 | Phân trang lịch sử giao dịch | `FirestoreTransactionRepository` đọc mọi giao dịch có uid trong `participantUids` mỗi lần (Rules buộc điều kiện này) rồi lọc ở máy khách | Thêm `orderBy createdAt` + `limit` + index tổng hợp `participantUids` array-contains + `createdAt` giảm dần và nạp thêm khi cuộn; giảm lượt đọc trên Spark | Security and Data Model B4 |
| 78 | Audit log của một số use case có thể trùng khi giao dịch chạy lại | `UpdateLimitsUseCase`, `ChangePassword`... ghi audit qua `AuditLogRepository` (kênh riêng, không nằm trong giao dịch), nên khi `runTransaction` chạy lại hàm do tranh chấp thì có thể có hai dòng | Đưa audit của các thao tác đổi dữ liệu vào cùng giao dịch như dòng tiền, hoặc id audit xác định theo thao tác để ghi trùng thành idempotent | Security and Data Model B7 |
| 79 | Kho vé/hàng và nhà cung cấp tiện ích vẫn mô phỏng trong bộ nhớ | `MockCatalogProvider` giữ tồn kho trong RAM (mất khi tắt app, không dùng chung giữa thiết bị); chỉ idempotent theo mã đơn trong một phiên | Collection `catalog/{itemId}` có `stock`, trừ kho trong cùng giao dịch thanh toán | Security and Data Model B6 |
| 80 | Rules lãi tiết kiệm là cận trên xấp xỉ | Rules cho nhận từ gốc đến `gốc + gốc x lãi x (kỳ hạn + 1 tháng) / 12`; không tính lại đúng theo số ngày/365 | Lưu `interestPaid` tính sẵn lúc gửi hoặc đưa công thức ngày vào Rules | Security and Data Model G6 |
| 81 | Rút tiền mặt tại quầy chưa có màn hình | `TransactionService.withdraw` và Rules (chỉ Officer) đã có, test có; chưa có màn trong khu vực cán bộ | Màn "Rút tiền" của cán bộ (xác thực khách, OTP) gọi `withdraw` | Product Definition |
| 82 | Giao dịch tiền khi mất mạng | `runTransaction` không xếp hàng ngoại tuyến: mất mạng thì thất bại `SYSTEM_ERROR`; hết thời gian chờ 20 giây có thể vẫn được commit sau đó | Tra lại kết quả theo txnId trước khi cho thử lại (màn Thất bại gợi ý "kiểm tra lịch sử") | Security and Data Model G5 |

## Ghi chú liên quan

- Quên mật khẩu hiện chỉ báo "đã gửi OTP" rồi quay về Login; chưa có màn nhập OTP và đặt mật khẩu mới (Figma chưa có).
- "Ghi nhớ đăng nhập" chỉ lưu số điện thoại để điền sẵn (đã làm); không giữ phiên, không lưu mật khẩu.
- Bàn phím màn OTP tự mở bằng `WindowInsetsController` sau 300ms; chưa kiểm chứng trên máy thật, cần test trên 3 cỡ máy.
- Khối 5: các màn cán bộ chưa kiểm tra trên Pixel 4a và Pixel 8 Pro (máy ảo có sẵn là Medium Phone, Pixel 7, Pixel 10 Pro); cần test đủ 3 cỡ theo CLAUDE.md.
- Khối 5: mã CIF của khách mẫu Võ Quốc Bảo là 0012347 (Figma ghi 0012345 trùng với Phạm Ngọc Anh).
- Khối 6: các màn Tiện ích chưa kiểm tra trên Pixel 4a và Pixel 8 Pro (máy ảo có sẵn là Medium Phone, Pixel 7, Pixel 10 Pro); cần test đủ 3 cỡ theo CLAUDE.md.
