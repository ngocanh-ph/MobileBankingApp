# MAV Bank V3 — Figma / code audit

Ngày kiểm tra: 04/11/2026. Phạm vi: Figma `MAV Bank UI` (`JHXA8omuGZISghmzykQA1J`, các section V3 01–07 và prototype reactions), `docs/MAV_BANK_REBUILD_PLAN.md`, source mới trong `app/src/main/kotlin`, `core`, `domain`, `data`, `platform`, `feature`. Quy tắc nghiệp vụ trong kế hoạch được ưu tiên khi prototype mâu thuẫn. Đây là audit tĩnh; trạng thái build/test ghi ở cuối.

## Route và màn hình

`RootRoute` hiện chỉ chứa entry/customer/officer, security/face và các nhánh officer (`core/navigation/.../Routes.kt`). Customer dùng enum `Page` và state trong `CustomerBanking.kt`; utility dùng `category` trong một composable, không có route type-safe cho từng màn. Vì vậy “có UI” dưới đây không đồng nghĩa có route/back stack hoặc state phục hồi được.

| Figma V3 / prototype | Source mới | Đánh giá |
|---|---|---|
| Splash → đăng nhập đã nhớ/lần đầu | `ENTRY` mở `LoginPage` email/mật khẩu | Thiếu splash, remembered login và đăng nhập khuôn mặt; một form chung thay các biến thể. |
| Home, danh sách 3 loại, chi tiết thanh toán/tiết kiệm/vay, lịch sử | `CustomerBanking` có `HOME`, `ACCOUNTS`, `CHECKING`, `SAVINGS`, `LOAN`, `HISTORY` | Có đường đi cơ bản; thiếu thông tin/lịch trả nợ chi tiết, thông báo và route riêng. |
| Hồ sơ cá nhân, đổi avatar, email/địa chỉ, mật khẩu, logout dialog | Không có `Page.PROFILE`; bottom nav có `Bảo mật` và `Thoát` trực tiếp | Thiếu cả chuỗi profile; logout bỏ qua xác nhận. Bottom nav khác 5 mục Figma (Trang chủ/Tài khoản/Quét QR/Tiện ích/Cá nhân), thêm Lịch sử/Bảo mật/Thoát. |
| Nhận tiền · VietQR theo tài khoản chọn | `Page.RECEIVE` liệt kê số của mọi tài khoản | Thiếu chọn tài khoản, mã VietQR, chia sẻ/tải QR. Nút Nhận tiền từ chi tiết tài khoản không truyền lựa chọn. |
| Chuyển thủ công, chọn ngân hàng/người nhận, QR camera/ảnh, review, face, Smart OTP, kết quả | `TransferForm` có form thủ công và review dạng text | Chặn nghiêm trọng: review không có nút xác thực/gửi, không lookup tên người nhận, không QR scan/recipient picker, không success/failure. Home → form thủ công đúng quy tắc kế hoạch. |
| Rút tiết kiệm → chọn tài khoản nhận → review → face nếu cần → OTP → kết quả | `SavingsWithdrawal` có chọn tài khoản, review và `TransactionAuthFlow` | Đúng loại nghiệp vụ, không đi qua transfer generic. `captureFace` luôn `Unavailable`, nên khoản lớn/thiết bị mới không thể hoàn tất. Kết quả là text chung, không receipt. |
| Hóa đơn, top-up, bay một/khứ hồi, phim/rạp/suất/ghế, khách sạn/kết quả, đơn hàng/checkout | `Utilities` có category và form text, quote, auth | Bao phủ tên dịch vụ nhưng thiếu màn chọn có dữ liệu thực, danh sách kết quả, lịch/ghế/rạp và checkout tương ứng; các lựa chọn phim/khách sạn nhập tự do. |
| Chi nhánh gần nhất → bản đồ → đi bộ; trợ lý AI với link | `BranchesScreen` liệt kê chi nhánh và mở bản đồ/chỉ đường ngoài qua gateway; `ChatbotScreen` trả lời rule-based | Có entry và hành động cơ bản; không có màn bản đồ/đường đi nội bộ theo Figma, chatbot không có lịch chat/AI service. Home và tiện ích → chi nhánh đúng kế hoạch. |
| Officer dashboard, tạo khách/CCCD, mở tài khoản, mortgage, tra cứu/sửa, lãi suất, tại quầy, profile | `RootRoute.OFFICER_*`, `OfficerScreens.kt` | Có UI và route chính. Tạo khách + CCCD gộp trong một state; chọn khách và thành công gộp/thiếu; profile chỉ hiển thị tên/mã/role. Production có nhiều lệnh `Unavailable`. Dashboard → profile đúng kế hoạch. |
| Officer hỗ trợ sinh trắc, quét tại quầy, gửi yêu cầu | `OfficerBiometrics` có status/request, chỉ nút mô phỏng quét tại quầy ở demo | Thiếu camera/quét thật và các bước xác nhận; prod quét tại quầy `Unavailable`. |
| Customer bảo mật/face status, chưa được cấp quyền/chờ/quét/thành công, quên PIN, OTP status/đặt PIN | `SECURITY`, `FACE_STATUS`, `FACE_PENDING`, `FACE_ENROLL`, `SMART_OTP_SETUP` | Màn chờ có Bắt đầu quét/Để sau đúng kế hoạch; demo có nút mô phỏng, prod chưa có camera. Thiếu quên PIN, face scan/result và OTP status chi tiết. |

## Prototype sai route hoặc khác nghiệp vụ

| Cạnh prototype đã kiểm tra | Kết luận đối với code |
|---|---|
| `397:2828` màn “Đang chờ khách thực hiện” → `346:2368` đăng ký thành công | Sai quy tắc; code dẫn tới `FACE_ENROLL`, đúng hướng nhưng thiếu quét thật. |
| `233:2295` review chuyển tiền → `384:2804` Smart OTP, trong khi có frame face riêng | Prototype không thể hiện đầy đủ nhánh giao dịch lớn; domain coordinator dùng REVIEW → FACE → OTP, nhưng chuyển tiền chưa gọi coordinator. |
| `234:2932`, `283:2040`, `285:2182` checkout tiện ích → màn `233:2380` “Nhập OTP” dạng route | Code dùng modal cho tiện ích, phù hợp quy tắc modal; các bước chọn dịch vụ trước checkout chưa khớp. |
| `350:2904` avatar officer → avatar customer; `350:2939` đổi mật khẩu officer → màn customer; `346:2412` quên PIN → officer profile; picker địa chỉ → tạo khách officer | Cross-role / đích sai trong prototype, không được chép sang code. Code hiện chưa có các chức năng profile nên không phát sinh cross-role route này. |
| `347:2811` giao dịch lớn cần đăng ký mặt → chưa được cấp quyền | Cần phân biệt `NOT_ENROLLED`/`PENDING`; code hiện có status/pending nhưng transfer chưa tích hợp. |

## Data, role và logic

| Mức | Vấn đề / bằng chứng | Tái tạo hoặc tác động |
|---|---|---|
| P0 | `TransferForm.kt` trả về ngay sau review, không gọi `MoneyCommand.Transfer`, `TransactionAuthFlow` hay gateway. | Demo login customer → Home → Chuyển tiền → nhập hợp lệ → Kiểm tra thông tin: chỉ có nút Chỉnh sửa; không thể hoàn tất. |
| P0 | `SavingsWithdrawal.kt` và `Utilities.kt` truyền `captureFace = { AppResult.Failure(AppError.Unavailable) }`. | Demo giao dịch từ 10 triệu VND hoặc thiết bị mới → review → xác nhận → Bắt đầu quét: luôn lỗi, không tới OTP. |
| P0 | `FirebaseSecurityGateway.kt` để setup/verify OTP, enrollment, verify face `Unavailable`; `FirebaseBankData.submit` và quote cũng `Unavailable`; `FirebaseOfficerRepository` chặn create/open/mortgage/counter. | Production không hoàn tất các flow tương ứng dù UI có nút. Fail closed là hợp lý, nhưng chưa đạt scope rebuild. |
| P1 | `CustomerBanking.kt` RECEIVE chỉ in số tài khoản; không có VietQR; bottom nav không có QR scan/profile. | Home → Nhận tiền; hoặc tìm Quét QR trên nav: thiếu. |
| P1 | `AppShell.kt` có `NEW_DEVICE` với nút “Tiếp tục vào tài khoản” dù chưa xác minh; `trustCurrentDevice` chỉ demo. | Thiết bị mới → Tiếp tục: vào customer; policy vẫn mang `newDevice`, nên giao dịch yêu cầu face nhưng bước capture chưa chạy. Cần quyết định flow xác minh thiết bị/entry rõ ràng. |
| P1 | `TransactionAuthFlow` hiển thị `AlertDialog` không dismiss bằng Back/outside; khi OTP đang mở, `CustomerBanking` vẫn render bottom nav bên dưới. | Modal Compose ngăn tap nền thông thường, nhưng chưa có test UI xác nhận route/nav nền bị khóa; state `Page` vẫn nằm ở parent. Không thể kết luận tuyệt đối về mọi đường back/navigation chỉ từ unit test. |
| P1 | `TransactionAuthCoordinator.otp` kiểm tra revision, có mutex/idempotency id; UI truyền `challenge.revision` làm `currentRevision` trong savings/utility. | Đối số luôn bằng bản challenge, không đọc lại draft hiện tại. Khi underlying amount/source/quote thay đổi không có kiểm tra revision thực; cần test thay đổi dữ liệu giữa review và OTP. |
| P1 | `OfficerOnboarding` có nút “Xác nhận eKYC hợp lệ” gọi `updateIdentity(...VERIFIED)` sau text hướng dẫn; chưa có scan/verification proof. | Officer tạo khách → stage CCCD → bấm nút là xác minh; thiếu kiểm chứng eKYC thật. |
| P1 | `FirebaseOfficerRepository.updateCustomer`, `updateIdentity`, `updateSavingRate` ghi Firestore trực tiếp từ client; `OfficerOperations` chỉ guard session trong app. | Emulator rules test xác nhận customer không được sửa public customer fields/rates; cần xác minh rules đã deploy và backend phân quyền ở môi trường thật. Guard client không thay thế quyền server. |
| P2 | `OfficerRepository`/`OfficerBiometricOperations` chỉ trả `OfficerCustomer`, `BiometricEnrollmentSummary` (status/timestamp), không có ảnh/URI/embedding; `FirebaseBankData.getSummary` chỉ đọc status/time. | Boundary đọc dữ liệu mặt riêng tư **đạt ở API/source mới đã kiểm tra**. Emulator rules test xác nhận officer chỉ đọc summary, private biometric material bị từ chối. Opaque proof là input của lệnh quét, không được trả về officer. Chưa xác minh rules đã deploy. |
| P2 | `OfficerOperations` guard `Role.OFFICER` trên mọi method; `canOpen` có role; `RootNavigation` kiểm tra officer destination. | Boundary route chính đạt ở đường điều hướng hiện có; customer route trừ `CUSTOMER` không guard trực tiếp tại destination, phụ thuộc `go`/session reset. Cần test navigation sau đổi role. |
| P2 | New `MoneyCommand` không có gateway deposit; demo history dùng TRANSFER/SAVINGS_WITHDRAWAL. | Source mới không có cổng VNPay nạp tiền. `app` vẫn biên dịch code/resource VNPay legacy và BuildConfig keys; xem cleanup audit. |
| P2 | `FixedTransactionAuthPolicy` giữ ngưỡng trong domain; `newDevice` được xét trong coordinator. | Đúng vị trí policy ở demo; prod dùng `UnavailableTransactionAuthPolicy`, nên chưa xác thực policy prod. |

## Verification

Đã chạy bằng JDK Android Studio và Gradle cache có quyền ghi:

- `:app:assembleDemoDebug :app:testDemoDebugUnitTest :core:navigation:test :domain:test :data:testDemoDebugUnitTest --no-daemon`: **BUILD SUCCESSFUL** (150 tasks, 1m03s).
- `:app:assembleProdDebug :app:testProdDebugUnitTest --no-daemon`: **BUILD SUCCESSFUL** (139 tasks, 59s).
- `firebase/rules-test` → `npm test`: **6/6 pass** trên Firestore Emulator, gồm role read/write và private biometric material.

Lần chạy đầu trong môi trường giới hạn bị `AccessDeniedException` tại Gradle wrapper lock trong `C:\Users\ngoca\.gradle`; chạy lại với quyền cache phù hợp đã qua. Firestore Emulator cũng cần quyền mở cổng cục bộ. Không sửa source. Chưa chạy UI/instrumentation test hoặc thao tác trên thiết bị: `adb devices` không khởi động được ADB server (`could not read ok from ADB Server`). Vì vậy các flow chỉ được chứng minh bằng code/prototype, unit test và emulator rules test, chưa có xác nhận tương tác thực tế.

## Thứ tự khắc phục đề nghị

1. Nối transfer với prepare/resolve recipient, QR, immutable review, face/OTP và submit/receipt; bổ sung test end-to-end demo.
2. Cung cấp capture proof thật qua `:platform` cho enrollment và giao dịch; giữ OTP là bước sau cùng.
3. Hoàn tất VietQR receive, profile, PIN recovery và utility pickers/checkout theo các frame V3.
4. Hoàn tất trusted backend/rules cho prod; test phân quyền và dữ liệu mặt bằng integration test.
5. Thêm UI test cho modal OTP chặn mọi route/nút nền và route reset khi đổi role.
