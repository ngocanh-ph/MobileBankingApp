# MAV Bank: Backlog (việc đã hoãn)

Cập nhật: 25/10/2026. Danh sách các việc cố ý để lại khi làm các khối Auth (Splash, Login, Quên mật khẩu, Thiết bị mới, Smart OTP), Khối 3 (Home, Tài khoản, Thông báo, Cá nhân), Khối 4 (Chuyển tiền), Khối 5 (Cán bộ) và Khối 6 (Tiện ích) với dữ liệu mock.

## Auth

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 1 | UseCase cho luồng Auth thật | `AuthViewModel` gọi thẳng `AuthRepository` vì luồng mock chỉ chuyển tiếp | Tách `LoginUseCase`, `VerifyDeviceUseCase`, `SetupSmartOtpUseCase`... khi có nghiệp vụ thật (đếm lần sai, kiểm tra thiết bị, đọc policy) | Architecture mục 2 (UI → ViewModel → UseCase → Repository) |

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
| 14 | ~~Camera, ML Kit và TFLite cho khuôn mặt~~ (đã làm ở Khối 12) | `MockFaceVerifier` luôn đạt; màn khuôn mặt chỉ chạy các bước liveness giả lập theo thời gian | CameraX, ML Kit Face Detection kiểm liveness (chớp mắt, quay đầu), TFLite so khớp khuôn mặt, thay `MockFaceVerifier` | Architecture mục 5 (eKYC); rủi ro T4 |
| 16 | Nối Firestore `runTransaction` thay kho mock | `InMemoryTransferLedger` giả lập tính atomic; txnId làm idempotency key chỉ trong bộ nhớ | `FirestoreTransferLedger`: trừ/cộng số dư, `dailyUsed`, ghi `transactions` và `notifications` trong một transaction; kiểm số dư và hạn mức phía server (rules) | Architecture mục 4; Security and Data Model B4, rủi ro T5 |
| 17 | ~~Vân tay thay thế khuôn mặt~~ (đã làm ở Khối 11, rồi BỎ ở Khối 12 pha B vòng 2, xem mục 92) | Nút "Dùng vân tay thay thế" ở màn khuôn mặt chỉ hiện thông báo | `BiometricPrompt` làm phương thức thay thế khi camera lỗi hoặc người dùng không dùng được khuôn mặt, ghi `authMethod` tương ứng | Architecture mục 5 |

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
| 30 | ~~Thay `MockPaymentGateway` bằng VNPay sandbox thật~~ **Đã làm một phần:** `VnPaySandboxGateway` + `FallbackPaymentGateway` chọn sandbox khi `USE_VNPAY_SANDBOX=true`, có khóa và có mạng, ngược lại dùng mock. Còn lại: bỏ `MockVnPayServer`, `GatewayReturnSimulator` và trang giả khi không cần dự phòng nữa; IPN cần server. | Trang thanh toán là HTML giả trong `assets/mock_vnpay`; `MockVnPayServer` (phía "máy chủ VNPay") ký kết quả ngay trong app để mô phỏng; khóa `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` tự sinh trong `local.properties` | Đăng ký tài khoản sandbox VNPay lấy `tmnCode` và `hashSecret` thật; `VnPayGateway` cài `PaymentGateway`: tạo URL tới `sandbox.vnpayment.vn`, mở bằng WebView hoặc trình duyệt, nhận return URL và kiểm chữ ký bằng `verifyReturn`. Không có IPN vì không có server nên tiền chỉ cộng dựa vào return URL (rủi ro T13 mức trung bình); bỏ `MockVnPayServer`, `GatewayReturnSimulator` và trang giả | Architecture mục 2; Security and Data Model T13, T10 |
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
| 58 | Lịch sử 3 mật khẩu gần nhất | Mật khẩu mới chỉ phải khác MẬT KHẨU HIỆN TẠI (Figma ghi "Khác 3 mật khẩu gần nhất") vì kho mật khẩu mock chưa giữ lịch sử | Làm cùng lúc nối Firebase Auth (Khối 9): lưu băm các mật khẩu cũ (Firebase Auth không cung cấp, cần bảng riêng) và từ chối trùng 3 lần gần nhất. Đến lúc đó giữ "Khác mật khẩu hiện tại" | Figma Section 08 |
| 62 | Nhận tiền bằng mã QR và hồ sơ "Nhận tiền" | "Nhận tiền" ở Chi tiết tài khoản chỉ hiện số tài khoản, cho sao chép và chia sẻ dạng chữ (không có trong Figma) | Mã QR VietQR cho số tài khoản (tự vẽ bằng Canvas, không thư viện) kèm số tiền tùy chọn | Figma Section 02 |
| 63 | Kiểm tra Khối 8b trên máy thật và 3 cỡ màn hình | Chưa chạy được trên máy ảo (màn đen): chưa kiểm chứng BiometricPrompt, FLAG_SECURE, đổi mật khẩu bắt buộc, đếm ngược mã Smart OTP, xoay màn hình | Làm theo docs/TEST_CHECKLIST.md trên Pixel 4a, Medium Phone, Pixel 8 Pro và một máy thật có vân tay | CLAUDE.md (Responsive) |

Khối Cán bộ (Tra cứu, Sửa thông tin khách, Lãi suất) đã làm theo Figma Section 04 mới (115:1432, 115:1487, 115:1536). Các việc còn hoãn:

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 66 | Sửa SĐT không đổi tên đăng nhập Firebase | Đổi SĐT chỉ sửa `users/{uid}.phone`; email Auth (`<sđt lúc tạo>@mavbank.app`) giữ nguyên vì client không đổi được email của user khác, nên khách vẫn đăng nhập bằng SĐT cũ. Phần thiết bị đã xong ở Khối 11: đổi SĐT thu hồi tin cậy mọi thiết bị (`revokeAllTrust`) và gửi `SECURITY_ALERT` | Cần Admin SDK (Cloud Functions, không dùng được trên Spark) hoặc đổi thiết kế đăng nhập (tra `phone` sang email qua collection công khai chỉ-get) | Security and Data Model T6, T7 |
| 67 | Phân trang danh sách Tra cứu | Danh sách khách nằm trong `NestedScrollView` (khớp Figma, ghi chú ở cuối danh sách) nên mọi dòng được dựng cùng lúc | Khi nối Firestore: truy vấn theo trang hoặc tìm phía server; đưa ghi chú xuống footer của `RecyclerView` | Figma 115:1432 |

## Firebase (Khối 9, 10)

Từ Khối 9, `USE_FIREBASE=true` trong local.properties chạy bằng Firebase Spark; `false` hoặc thiếu chạy dữ liệu mock (demo offline, unit test). Các việc dưới đây chưa làm vì thuộc khối giao dịch hoặc cần server.

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 70 | Đăng nhập bằng CCCD chưa dùng được | Email Auth chỉ ánh xạ từ SĐT hoặc tên cán bộ nên Firebase chưa đăng nhập được bằng CCCD (bản mock vẫn được) | Cần collection tra CCCD sang email công khai chỉ-get (lộ liên kết CCCD và SĐT) hoặc bỏ CCCD khỏi ô đăng nhập khi dùng Firebase | Product Definition |
| 71 | Quên mật khẩu vẫn mô phỏng | Email giả `@mavbank.app` không có hộp thư thật. Thiết bị mới đã xác thực bằng vân tay (Khối 11), không còn OTP 123456 ở bản release | Cần kênh gửi thật (email thật hoặc SMS). Phương án 0 đồng: cán bộ đặt lại mật khẩu tạm tại quầy | Security and Data Model T7 |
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
| 83 | ~~Khuôn mặt (eKYC) vẫn mô phỏng~~ (đã làm ở Khối 12 pha B cho chuyển tiền và tiện ích) | Quét mặt thật: CameraX, ML Kit liveness hai thử thách ngẫu nhiên, TFLite, cosine với `kyc/{uid}`, tối đa 3 lần mỗi giao dịch, `authMethod` `OTP_FACE`. Còn mô phỏng: màn đăng ký khuôn mặt trong luồng TẠO khách mới (mục 90) | Xem mục 90 đến 94 | Product Definition mục 5; B4 |
| 84 | Smart OTP tự kiểm tra ở client | Không có server nên mã TOTP do app sinh rồi app tự kiểm ±1 bước; giá trị bảo mật thật nằm ở PIN PBKDF2, khóa Keystore và khóa tạm, không phải ở chỗ "server xác nhận mã" | Cần máy chủ giữ secret để kiểm mã độc lập (ngoài phạm vi 0 đồng) | Security and Data Model T6, T12 |
| 85 | Bộ đếm sai trên server có thể bị APK sửa đặt lại | Rules v3 chỉ cho tăng đúng 1 hoặc về 0, không phân biệt được "về 0 sau PIN đúng" với "kẻ sửa APK xóa bộ đếm" | Cần server hoặc chữ ký của Rules; chấp nhận mức trung bình (T6) | Security and Data Model H |
| 86 | `trusted` của thiết bị do khách tự khai | Rules v3 cho chủ tài khoản ghi `trusted=true` sau vân tay và tạo PIN; APK bị sửa bỏ qua được cả hai bước | Cần máy chủ xác nhận thiết bị; chấp nhận (T10, T12) | Security and Data Model H |
| 87 | Thiết bị đã đăng nhập không có vị trí | Figma ghi địa điểm ("TP.HCM") nhưng thiết bị thật không thu thập vị trí (bảo vệ riêng tư, không cần quyền) nên chỉ hiện thời gian | Chỉ làm nếu nhóm muốn xin quyền vị trí hoặc tra địa chỉ IP | Figma 24:1342 |
| 88 | Khách tự khóa/không có thao tác khóa thủ công của Officer | Khóa tự động khi sai PIN quá ngưỡng (`LOCK_CUSTOMER`) và Officer mở khóa đã xong; Rules v3 đã cho Officer đặt `LOCKED` nhưng app chưa có nút "Khóa tài khoản" | Thêm nút khóa ở màn Sửa thông tin khách kèm lý do, audit `LOCK_CUSTOMER` và `ACCOUNT_LOCKED` | Security and Data Model T7 |
| 89 | Kiểm Khối 11 trên máy thật | Chưa chạy BiometricPrompt gắn CryptoObject, khóa Keystore vô hiệu khi đổi vân tay, tự khóa nền 2 phút, FLAG_SECURE trên máy thật | Làm TEST_CHECKLIST mục I trên máy có vân tay (máy ảo cần đăng ký vân tay trong Settings) | CLAUDE.md |
| 90 | ~~Tạo khách mới vẫn đăng ký khuôn mặt giả lập~~ (đã làm ở vòng 2 pha B) | Bước 3 của tạo khách dùng chung màn quét thật với "Đăng ký lại khuôn mặt", ghi `kyc/{uid}` đầy đủ; có nút "Bỏ qua, đăng ký sau" (khách chưa có khuôn mặt). Còn thiếu: so khớp với ảnh trên CCCD như Figma, vì màn CCCD vẫn chụp mô phỏng | Chụp CCCD thật rồi so vector mặt với ảnh CCCD | Figma Section 09 |
| 91 | Lượt thử mặt tính theo giao dịch, không khóa theo khách (HẠN CHẾ đã chấp nhận, vòng 2 pha B) | Hết 3 lần thì giao dịch hủy, nhưng khách bắt đầu giao dịch mới là có 3 lần mới | Khóa khuôn mặt tạm theo khách (ví dụ 15 phút sau các lần hết lượt liên tiếp) và báo cán bộ | Security T4, T9 |
| 92 | ~~Vân tay thay thế đi vòng khuôn mặt~~ (đã bỏ ở vòng 2 pha B) | Giao dịch vượt `biometricPerTxn`, tổng ngày vượt hạn mức, hoặc thiết bị mới BẮT BUỘC quét mặt rồi Smart OTP; vân tay chỉ còn mở khóa Smart OTP và xác thực thiết bị mới. `authMethod` `OTP_FINGERPRINT` không còn được ghi (Rules từ chối khi tạo; giữ giá trị enum để đọc lịch sử cũ) | | Architecture mục 5 |
| 93 | So khớp khuôn mặt chạy trên máy (HẠN CHẾ đã chấp nhận, vòng 2 pha B) | Không có server nên vector đã lưu nằm ở client khi verify và app tự quyết khớp hay không (người sửa APK bỏ qua được); khách đọc được vector của chính mình theo Rules | Cần server ký kết quả (ngoài phạm vi zero cost) | Security T9, T12 |
| 94 | ~~`FaceVerifier` mock không còn được dùng~~ (đã xóa ở vòng 2 pha B) | `MockFaceVerifier`, `FaceVerifier`, `LivenessChallenge` và tham số constructor đã gỡ khỏi các ViewModel và `AppViewModelFactory` | | Dọn mã |
| 95 | Thư viện native chưa căn 16 KB | Emulator Android 16 (trang 16 KB) báo `libtensorflowlite_jni.so` không căn 16 KB, cùng các `.so` của ML Kit và CameraX; app chạy ở chế độ tương thích. Cần khi phát hành lên thiết bị trang 16 KB | Nâng TensorFlow Lite, CameraX, ML Kit lên bản hỗ trợ 16 KB | Google Play 16 KB |
| 96 | Ô ngày sinh không gõ được `/` (đã sửa) và các ô ngày khác chưa kiểm | `etDob` ở Tạo khách dùng `inputType=number` nên bộ lọc số chặn dấu `/` mà `DateTextWatcher` chèn, gõ "10102000" ra đúng "10102000" và báo sai định dạng; đã thêm `android:digits="0123456789/"`. Ô ngày ở màn Sao kê (`fragment_export_statement.xml`) cũng `inputType=number`, CHƯA kiểm | Kiểm các ô dùng `DateTextWatcher` còn lại | Phát hiện khi test emulator |
| 97 | Câu ở màn Thành công khi tạo khách | Vẫn ghi "Hồ sơ eKYC đã xác minh" kể cả khi chọn "Bỏ qua, đăng ký sau"; hàng "Khuôn mặt" bên dưới nói đúng tình trạng | Đổi câu theo `faceEnrolled` | UX copy |
| 98 | ~~Màn Xác nhận chuyển tiền sập khi mở~~ (đã sửa ở vòng 2 pha B) | `fragment_confirm.xml` có nút `btnBack` trùng id với nút Back trong `PageHeaderView`; ViewBinding tìm thấy FrameLayout của header trước nên `ClassCastException` ngay khi mở màn. Đã đổi id nút thành `btnEditTransfer`. Nên kiểm các màn khác dùng `PageHeaderView` mà tự đặt id `btnBack` (hiện chỉ màn này) | Thêm lint hoặc quy ước đặt tên id nút | Phát hiện khi test emulator |

## Ghi chú liên quan

- Quên mật khẩu hiện chỉ báo "đã gửi OTP" rồi quay về Login; chưa có màn nhập OTP và đặt mật khẩu mới (Figma chưa có).
- "Ghi nhớ đăng nhập" chỉ lưu số điện thoại để điền sẵn (đã làm); không giữ phiên, không lưu mật khẩu.
- Bàn phím màn OTP tự mở bằng `WindowInsetsController` sau 300ms; chưa kiểm chứng trên máy thật, cần test trên 3 cỡ máy.
- Khối 5: các màn cán bộ chưa kiểm tra trên Pixel 4a và Pixel 8 Pro (máy ảo có sẵn là Medium Phone, Pixel 7, Pixel 10 Pro); cần test đủ 3 cỡ theo CLAUDE.md.
- Khối 5: mã CIF của khách mẫu Võ Quốc Bảo là 0012347 (Figma ghi 0012345 trùng với Phạm Ngọc Anh).
- Khối 6: các màn Tiện ích chưa kiểm tra trên Pixel 4a và Pixel 8 Pro (máy ảo có sẵn là Medium Phone, Pixel 7, Pixel 10 Pro); cần test đủ 3 cỡ theo CLAUDE.md.
