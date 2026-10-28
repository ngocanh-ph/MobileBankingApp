# MAV Bank: Audit theo rubric (Khối 13)

Ngày audit: 26/10/2026. Chỉ đọc code, `firestore.rules`, docs; KHÔNG sửa code, KHÔNG chạy app. Mọi kết luận dưới đây là từ đọc mã nguồn, chưa kiểm trên máy: `docs/TEST_CHECKLIST.md` có 105 mục và 0 mục được tick, nên chưa có bằng chứng chạy thật nào được ghi lại.

Thang mức: **Đủ** (có luồng đầu-cuối trong app, đúng đề) · **Thiếu** (có một phần, hoặc có logic nhưng thiếu màn/ý của đề) · **Chưa có**.
Ước lượng: **nhỏ** (dưới nửa ngày), **vừa** (1 đến 2 ngày), **lớn** (trên 2 ngày).

## 1. Bảng đối chiếu theo yêu cầu của đề

### 1. User profiles

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Khách và cán bộ giao diện, quyền khác nhau | Đủ | `MainActivity` điều hướng theo `Role`; `OfficerHomeFragment` riêng; `RoleGuard` trong use case; Rules `isOfficer()`, `role` bất biến | Không |
| Cán bộ tạo tài khoản khách | Đủ | `CreateCustomerFragment` + `CreateCustomerUseCase` (Auth + `users` + `kyc` + audit), `OpenAccountFragment`, `MortgageFragment`; Rules `users` create chỉ Officer | Không |
| Cán bộ sửa dữ liệu khách theo yêu cầu | Thiếu | `EditCustomerFragment` chỉ sửa SĐT, email, địa chỉ (kèm lý do, audit `EDIT_CUSTOMER`). Không sửa họ tên, ngày sinh, CCCD; chưa có nút Khóa (BACKLOG 88); đổi SĐT không đổi được email đăng nhập Auth (BACKLOG 66) | Nhỏ: nút Khóa tài khoản. Vừa: cho sửa họ tên/ngày sinh nếu đề cần (mở rộng Rules `hasOnly`) |
| **Khách xem thông tin của mình VÀ SỬA được** | **Đã làm ở Khối 13B (27/10/2026): khách tự sửa email và địa chỉ, chưa kiểm trên máy** | (Hiện trạng lúc audit 26/10) `PersonalInfoFragment` chỉ đọc, `pi_note`: "đến quầy giao dịch". Rules `users`: chủ tài khoản KHÔNG được sửa `phone/email/address`. Product Definition mục 2 và BACKLOG (đầu mục 8b) ghi rõ đã chủ ý "khách không tự sửa" theo cách đọc đề cũ | Vừa. Phải đổi quyết định thiết kế: màn Sửa thông tin cho khách (ít nhất email, địa chỉ; SĐT cần cân nhắc vì là tên đăng nhập, BACKLOG 66), thêm nhánh Rules cho owner với `changedKeys().hasOnly([...])` và xác thực Smart OTP, ghi audit; sửa Product Definition, TEST_CHECKLIST, test Rules |

### 2. Security

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Đăng nhập | Đủ | Login SĐT/tên đăng nhập, khóa theo số lần sai (`LockoutPolicy`, `AuthLockRepository`), đổi mật khẩu bắt buộc lần đầu, thiết bị mới bằng vân tay, Smart OTP PIN + Keystore, FLAG_SECURE. Còn hạn chế: đăng nhập bằng CCCD không dùng được trên Firebase (BACKLOG 70), quên mật khẩu vẫn mô phỏng (BACKLOG 71) | Nhỏ: bỏ CCCD khỏi ô đăng nhập khi dùng Firebase; nói rõ quên mật khẩu trong báo cáo |
| eKYC: quét mặt | Đủ (khi chuyển tiền) | CameraX + ML Kit liveness 2 thử thách ngẫu nhiên + TFLite MobileFaceNet + cosine với `kyc/{uid}`, tối đa 3 lần/giao dịch (`FaceVerifyFragment`, `FaceVerifyUseCase`, `FacePipeline`) | Không |
| eKYC: upload ảnh | Thiếu | Ảnh MẶT đã căn chỉnh được nén JPEG Base64 lưu cùng vector trong `kyc` (`KycRecord.faceJpegBase64`). Ảnh CCCD: `CccdCaptureFragment` chỉ GIẢ LẬP "đã chụp", không có ảnh, không lưu (BACKLOG 19, 90) | Vừa: chụp CCCD thật bằng CameraX (hoặc chọn ảnh từ thư viện), nén, lưu Firestore (dưới 1 MiB mỗi document, có thể tách `kycDocs/{uid}`), Rules chỉ Officer đọc/ghi. Lớn hơn nếu muốn so khuôn mặt với ảnh CCCD (Figma) |
| Dùng ảnh/khuôn mặt verify khi giá trị cao | Đủ | `BiometricRule`: > 10 triệu/lần, > 20 triệu/ngày, thiết bị mới thì bắt buộc quét mặt rồi Smart OTP; vân tay thay thế đã bỏ (BACKLOG 92). Hạn chế đã chấp nhận: so khớp chạy ở client (BACKLOG 93) | Không |
| Cán bộ hỗ trợ sinh trắc | Đủ | Officer đăng ký khuôn mặt ở bước eKYC khi tạo khách (dùng chung màn quét thật; Figma V3 bỏ nút "Đăng ký lại khuôn mặt" ở Sửa thông tin khách, `ReEnrollFaceUseCase` còn trong domain nhưng chưa có lối vào UI), mở khóa tài khoản (`UnlockCustomerUseCase`). Rules `kyc` chỉ Officer ghi | Không |
| Mọi giao dịch qua 2FA | Thiếu (có 3 ngoại lệ) | Qua Smart OTP (+ mặt theo rule): chuyển tiền (`ConfirmFragment`), thanh toán tiện ích (`UtilitiesViewModel`), trả nợ (`LoanDetailFragment` → `ProductActionViewModel`), tất toán tiết kiệm (`SavingDetailFragment`), đổi hạn mức (`SettingsActionViewModel`). KHÔNG qua Smart OTP: (1) nạp VNPay: chỉ xác thực của cổng (`AuthMethod.GATEWAY`), tiền VÀO; (2) giao dịch cán bộ nạp ban đầu/giải ngân (`AuthMethod.OFFICER`); (3) rút tiền: chưa có màn. Rules không kiểm chứng được `authMethod` (T12, G6.2) | Nhỏ: ghi rõ trong báo cáo là 2FA áp cho mọi giao dịch trừ tiền khỏi tài khoản khách; nạp qua cổng dùng OTP của VNPay. Nếu muốn chặt: thêm Smart OTP trước khi mở cổng nạp (nhỏ). Rút tiền xem mục 3 |

### 3. Account

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| 3 loại tài khoản (checking, saving, mortgage) | Đủ | `AccountType`; `AccountListFragment`, `SavingDetailFragment`, `LoanDetailFragment`; Officer mở bằng `OpenAccountUseCase`, `CreateLoanUseCase` | Không |
| Xem số dư checking, saving | Đủ | `HomeFragment`, `AccountDetailFragment`, `SavingDetailFragment` (gốc, lãi, tổng nhận) | Không |
| Xem lãi suất saving | Đủ | `SavingDetailFragment` (lãi %/năm, kỳ hạn, ngày đáo hạn); chatbot hỏi lãi suất | Không |
| **Lợi nhuận THEO THÁNG của saving** | **Thiếu (mức nhẹ)** | `SavingDetailViewModel.State.monthlyInterest` = `InterestCalculator.estimatedPerMonth`, hiện một dòng "lãi ước tính mỗi tháng" (`rowMonthly`). Product Definition mục 7 yêu cầu đúng như vậy. Không có bảng/biểu đồ lợi nhuận từng tháng (tháng 1, 2, ... đến đáo hạn), không có lãi tích lũy đến hiện tại. Lãi chỉ ghi vào lịch sử một lần khi tất toán (`INTEREST_CREDIT`) | Nhỏ đến vừa: thêm mục "Lợi nhuận theo tháng" (danh sách từng tháng, lãi tích lũy đến hôm nay, lãi lũy kế) tính từ công thức, không cần lưu |
| Officer sửa lãi suất | Đủ | `InterestRatesFragment` + `UpdateInterestRateUseCase`; Firebase `FirebaseInterestRateRepository`; Rules `interestRates` update chỉ Officer; sổ đang gửi giữ lãi cũ; thông báo `RATE_CHANGED`; audit | Không |
| Mortgage xem số tiền phải trả MỖI THÁNG hoặc MỖI 2 TUẦN | Thiếu (mức nhẹ) | Logic đủ cả hai: `RepaymentFrequency.MONTHLY/BIWEEKLY`, `SchedulerSupport` (lãi/26, due date +2 tuần), `LoanSchedulerTest` có BIWEEKLY. Officer chọn kỳ ở `MortgageFragment` (`chipBiweekly`). Phía KHÁCH: `LoanDetailFragment` hiện "Kỳ trả tiếp theo · ngày" + số tiền kỳ + toàn bộ lịch, nhưng KHÔNG ghi nhãn tần suất ("mỗi tháng"/"mỗi 2 tuần") và dữ liệu mẫu (mock lẫn seeder) chỉ có khoản MONTHLY nên chưa thể demo 2 tuần mà không nhờ cán bộ lập khoản mới | Nhỏ: nhãn "Mỗi 2 tuần/Mỗi tháng" từ `Account.getLoanTerms().getFrequency()`; thêm khoản vay BIWEEKLY vào seeder/mock để demo. Chưa kiểm trên Firestore thật (`FirestoreMappersTest` có BIWEEKLY) |
| Lịch sử giao dịch | Đủ | `HistoryFragment` (lọc loại/thời gian, tìm, nhóm ngày, chi tiết), Thống kê, Sao kê PDF. Chưa phân trang (BACKLOG 77) | Không (phân trang: vừa, tùy chọn) |
| **Nạp (deposit)** | Đủ | Khách: `VnPayFragment` → `VnPayWebFragment` → `GatewayDepositUseCase` (VNPay sandbox thật khi `USE_VNPAY_SANDBOX=true` và có khóa, ngược lại trang giả lập) → `TransactionService.deposit`. Cán bộ: nạp ban đầu khi mở tài khoản, giải ngân khoản vay. Không có nạp tiền mặt tại quầy riêng cho tài khoản đã có | Nhỏ (tùy chọn): màn "Nạp tiền tại quầy" cho Officer, dùng chung màn Rút tiền |
| **Rút (withdraw)** | **Chưa có (chỉ có tầng dưới)** | `TransactionService.withdraw` + `Transaction.Type.WITHDRAW` + Rules (`withdrawOk`, `isDebit`, chỉ Officer) + test (`FirestoreTransferLedgerTest`). KHÔNG có màn, ViewModel, điều hướng hay use case nào gọi `withdraw` (grep toàn `app/src/main`: không có người gọi). BACKLOG 81 xác nhận. Khách không có cách tự rút (hợp lý vì là tiền mặt) | Vừa: `WithdrawFragment` + ViewModel cho Officer (tra khách, chọn tài khoản, số tiền, xác thực khách tại quầy), use case có audit (`AuditAction` mới), kiểm số dư, màn Thành công, thêm vào `OfficerHomeFragment` và nav graph; hoặc, nếu đề muốn khách tự rút (về tài khoản ngân hàng ngoài, ATM giả lập), thêm luồng "Rút về tài khoản liên kết" qua pipeline có Smart OTP (vừa đến lớn). Cần quyết định hiểu đề |

### 4. Transaction

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Qua security mục 2 | Thiếu (xem 3 ngoại lệ ở mục 2) | Như trên | Như trên |
| Hệ thống kiểm tra hợp lệ trước khi lưu DB | Đủ | `TransferLimitRule`, `LoanInputRule`, `CustomerValidator`, `AccountNumberRule` trong `domain/rules`, chạy trong `ledger.atomically` TRƯỚC khi `saveAccount`; Rules lặp lại kiểm tra số dư, hạn mức, phí, tổng tiền (`internalOk`, `externalOk`, `paymentOk`); idempotency theo `txnId`/`refCodes`; 62 file unit test; `firebase/rules-test` (`rules.test.mjs`, `ledger.rules.test.mjs`) | Không |
| Chuyển cùng ngân hàng | Đủ | `TransferUseCase`, `TRANSFER_INTERNAL` | Không |
| Chuyển khác ngân hàng | Đủ (mô phỏng, đúng đề) | `TRANSFER_EXTERNAL`, danh bạ Napas mô phỏng `accountDirectory`, chỉ trừ bên gửi, phí theo bảng | Không |
| Tích hợp VNPay hoặc Stripe | Đủ (mức sandbox, không có IPN) | `VnPaySandboxGateway` (URL ký HMAC SHA512, kiểm chữ ký/TMN/số tiền/ResponseCode), `FallbackPaymentGateway`; hạn chế T13/G6.1 (không IPN vì không server) | Nhỏ: bảo đảm máy demo có khóa VNPay và `USE_VNPAY_SANDBOX=true`, chạy TEST_CHECKLIST mục D dòng sandbox, quay video |

### 5. Utilities

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Tiền điện, nước | Đủ (nhà cung cấp mô phỏng) | `BillPaymentFragment`, `MockBillProvider` (mã `PE0123456789`, `WA0123456789`), trả qua `TransactionService.pay` | Không (đề không yêu cầu API thật) |
| Nạp điện thoại | Đủ (mô phỏng) | `TopUpFragment`, `MockTopupProvider` | Không |
| Vé máy bay, vé phim | Đủ (mô phỏng) | `FlightFragment`, `MovieFragment`, `MockCatalogProvider`, `FirestoreOrderRepository` | Không |
| Khách sạn / mua hàng | Đủ (mô phỏng) | `HotelFragment`, `ShopFragment`, `CheckoutFragment` | Không |
| Chưa có màn xem lại đơn | Thiếu (phụ) | BACKLOG 31: `OrderRepository.findByOwner` có, chưa có màn "Đơn của tôi"; mã vé chỉ hiện ở màn Thành công | Nhỏ đến vừa |

### 6. Navigation

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Định vị người dùng | Đủ | `BranchMapFragment` xin quyền vị trí, `UserLocationHolder`, rơi về vị trí mặc định gần TDTU khi từ chối hoặc ngoài vùng | Không |
| Bản đồ | Đủ | osmdroid (OSM), marker, lọc Chi nhánh/ATM/Đang mở cửa | Kiểm trên máy thật (BACKLOG 44: từng không chạy được trên emulator, màn đen) |
| Các chi nhánh gần | Đủ | `BranchFinder.sortByDistance` (haversine), danh sách gần nhất, `FirebaseBranchRepository` | Không |
| Gợi ý đường đi bộ ngắn nhất tới chi nhánh gần nhất | Đủ ở mức chấp nhận, có 2 điểm yếu | `OrsRoutingService` gọi `/v2/directions/foot-walking/geojson`, `RouteFragment`, dự phòng đường thẳng x1,3. (1) "Gần nhất" chọn theo đường chim bay, không theo độ dài đường đi bộ; không đặt `preference=shortest` trong yêu cầu ORS. (2) Có `ORS_API_KEY` trong `local.properties` nhưng chưa có bằng chứng đã chạy ra tuyến thật | Nhỏ: thêm `preference: shortest` vào body ORS; tùy chọn so tuyến thật của 2 đến 3 chi nhánh gần nhất rồi chọn ngắn nhất. Nhỏ: chạy mục G của checklist để chắc có tuyến thật |

### 7. Chatbot

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Hỏi đáp | Thiếu (mức luật) | `ChatbotEngine`: chuẩn hóa không dấu, chấm điểm từ khóa, 9 ý định (BALANCE, RECENT_TRANSACTIONS, TRANSFER, PHONE_TOPUP, BILL_PAYMENT, NEAREST_BRANCH, SAVING_RATES, LOAN, GREETING). Không có LLM: `LlmIntentClient` chỉ có `NoopLlmClient` (BACKLOG 39). Không hiểu câu thì trả gợi ý. Không có ngữ cảnh nhiều lượt, không bắt tham số (số tiền, tháng) | Vừa: thêm vài ý định (hạn mức, mở sổ tiết kiệm, mất thẻ/khóa tài khoản, hướng dẫn Smart OTP); lớp LLM (Gemini free tier) là lớn và có rủi ro dữ liệu |
| Trả lời KÈM LINK tới chức năng | Đủ một phần | `ChatLink`: ACCOUNTS, TRANSFER, PHONE_TOPUP, BILL_PAYMENT, BRANCH_MAP; `ChatFragment.open()` điều hướng nút trong bong bóng. Các ví dụ của đề: nạp điện thoại (đủ), trả hóa đơn (đủ), **xem giao dịch trong tháng: Thiếu** (ý định có nhưng link là `tab_accounts`, KHÔNG phải Lịch sử, không lọc theo tháng; câu "giao dịch tháng này" cũng không bắt được "tháng"). Hỏi lãi suất không có link tới mở sổ/Lãi suất; khoản vay link `ACCOUNTS` | Nhỏ đến vừa: thêm `ChatLink.HISTORY` (và bộ lọc tháng truyền qua argument), `ChatLink.SAVING_DETAIL`, `ChatLink.STATS`, `ChatLink.LOAN_DETAIL`; nhận diện "tháng này/tháng trước" |
| Mức chatbot hiện tại | Rule-based lớp 1, đọc dữ liệu thật qua `AppChatDataProvider` (tài khoản, giao dịch, lãi suất, chi nhánh gần nhất đều lấy từ repository nên chạy trên Firebase được) | | |

### 8. Kỹ thuật và tài liệu

| Yêu cầu | Mức | Bằng chứng | Việc cần làm |
|---|---|---|---|
| Dữ liệu lưu database (Firebase) | Đủ phần lớn | Firestore: `users`, `kyc`, `accounts`, `installments`, `transactions`, `refCodes`, `notifications`, `orders`, `interestRates`, `policy`, `banks`, `branches`, `auditLogs`, `devices`, `beneficiaries`. Rules v3 (653 dòng) + 40+ ca Emulator. Xem mục (e) bên dưới cho phần còn mock | Xem (e) |
| Video demo | Chưa có | Không thấy video/kịch bản demo trong repo hay docs | Nhỏ đến vừa: kịch bản quay + quay trên máy ảo (cần checklist chạy được trước) |
| Class diagram | Đủ | `MAV Bank Security and Data Model.md` PHẦN D (Mermaid `classDiagram`) | Nhỏ: đối chiếu với code hiện tại (đã thêm Kyc, Device, Face...), xuất ảnh cho báo cáo |
| ERD | Đủ | Cùng file, PHẦN C (Mermaid `erDiagram`) | Nhỏ: đối chiếu với Rules v3, xuất ảnh |
| Use case diagram | Chưa có | Không có trong docs (có skill vẽ `.drawio` sẵn) | Nhỏ: 2 actor (Customer, Officer), nhóm theo 7 chức năng của đề |
| Component diagram | Chưa có | `Architecture.md` chỉ có sơ đồ chữ lớp UI → ViewModel → UseCase → Repository và cây thư mục | Nhỏ đến vừa |
| Infrastructure/deployment diagram | Chưa có | Có nội dung thô trong Architecture (Firebase Spark, VNPay sandbox, ORS, OSM, TFLite on-device) nhưng chưa thành sơ đồ | Nhỏ |

## 2. Trả lời các câu hỏi riêng

**(a) Có luồng RÚT TIỀN chưa?** Chưa. Có `TransactionService.withdraw`, loại giao dịch `WITHDRAW`, Rules chỉ cho Officer, test, hiển thị tên loại trong lịch sử; nhưng không có màn hình hay use case nào gọi nó. Mức: Chưa có luồng, mới có tầng dưới. Cần quyết định hiểu đề: rút tiền mặt tại quầy do Officer làm (rẻ nhất, vừa) hay khách tự rút (cần thêm thiết kế).

**(b) Mortgage đã đủ 2 kỳ hạn (tháng, 2 tuần) chưa?** Về nghiệp vụ: đủ. `RepaymentFrequency` có MONTHLY (12 kỳ/năm) và BIWEEKLY (26 kỳ/năm), cả hai phương pháp tính (giảm dần, niên kim), có unit test, Officer chọn chip kỳ trả khi lập khoản vay, Firestore lưu `frequency`. Về phía khách: thấy số tiền kỳ tới và lịch, nhưng màn không ghi nhãn "mỗi tháng/mỗi 2 tuần" và dữ liệu mẫu chỉ có MONTHLY. Việc: nhỏ.

**(c) Saving có hiện lợi nhuận mỗi tháng chưa?** Có một con số "lãi ước tính mỗi tháng" (`rowMonthly`) cùng lãi tại đáo hạn và lãi tất toán sớm. Chưa có phân rã từng tháng hay lãi tích lũy theo tháng. Nếu giảng viên đọc "lợi nhuận theo tháng" là bảng theo tháng thì Thiếu; nếu là con số lãi/tháng thì Đủ. Việc: nhỏ.

**(d) Chatbot ở mức nào?** Rule-based (từ khóa chấm điểm, không dấu, viết tắt), 9 ý định, đọc số liệu thật của người dùng, 5 loại link. Không LLM, không nhiều lượt, không tham số. Link "xem giao dịch trong tháng" của đề CHƯA đúng: trỏ về danh sách tài khoản, không tới Lịch sử đã lọc theo tháng.

**(e) `USE_FIREBASE=true` thì mọi chức năng có chạy trên dữ liệu thật không?** Phần lớn có; còn 4 nhóm vẫn mô phỏng. Chưa nhóm nào được chạy kiểm trên máy (checklist 0 tick), nên "chạy trên Firebase" ở đây là theo mã và theo test với Firestore giả/Emulator Rules, không phải đã chạy SDK thật (BACKLOG 76).

| Nhóm | Trên Firebase? | Bằng chứng |
|---|---|---|
| Đăng nhập, user, mật khẩu, khóa tài khoản | Thật | `FirebaseAuthRepository`, `FirebaseCredentialStore`, `FirestoreAuthLockRepository` |
| Khách, tạo khách, kyc, audit | Thật | `FirebaseCustomerRepository`, `FirebaseKycRepository`, `FirebaseAuditLogRepository` |
| Tài khoản, khoản vay, lịch trả nợ | Thật | `FirebaseAccountRepository` |
| Chuyển tiền, nạp VNPay, tiện ích (phần trừ tiền), tất toán, trả nợ, nạp ban đầu, giải ngân | Thật (một sổ cái `runTransaction`) | `FirestoreTransferLedger` qua `ServiceLocator.ledger()` |
| Lịch sử, thống kê, sao kê, thông báo | Thật (lịch sử chưa phân trang) | `FirestoreTransactionRepository`, `FirebaseNotificationRepository` |
| Lãi suất, policy, ngân hàng, chi nhánh | Thật (chỉ đọc; policy/banks/branches sửa trong console) | `FirebaseInterestRateRepository`, `FirebasePolicyRepository`, `FirebaseBankRepository`, `FirebaseBranchRepository` |
| Danh bạ, thiết bị, đơn hàng | Thật | `FirebaseBeneficiaryRepository`, `FirebaseDeviceRepository`, `FirestoreOrderRepository` |
| Chatbot | Thật (đọc qua repository ở trên) | `AppChatDataProvider` |
| **Nhà cung cấp hóa đơn, nạp điện thoại, kho vé/hàng** | **Mock trong RAM** | `ServiceLocator.payUtilityUseCase` dùng `MockBillProvider`, `MockTopupProvider`, `MockCatalogProvider`; tồn kho mất khi tắt app, hóa đơn trả được một lần mỗi phiên (BACKLOG 34, 79). Chấp nhận được vì đề cho phép mô phỏng |
| **Nhận biết thiết bị mới cho giao dịch** | **Mock** | `ServiceLocator.transferDeviceRepository()` luôn là `MockTransferDeviceRepository` (công tắc debug), dù `FirebaseDeviceRepository` đã có cho đăng nhập (BACKLOG 12). Hệ quả: quy tắc "thiết bị mới thì quét mặt" khi chuyển tiền không dựa trên thiết bị thật |
| **Bước eKYC CCCD khi tạo khách** | **Mô phỏng** | `CccdCaptureFragment` (BACKLOG 19) |
| **Mã Smart OTP / so khớp mặt / `authMethod`** | Thật nhưng KHÔNG kiểm được ở server | Không server (T12, G6.2, BACKLOG 84, 93): người sửa APK bỏ qua được |
| VNPay | Sandbox thật nếu bật cờ và có khóa; không IPN | `FallbackPaymentGateway`, `USE_VNPAY_SANDBOX` |
| Đường đi ORS | Thật nếu có key và mạng; dự phòng đường thẳng | `FallbackRoutingService` |

Ghi chú bảo mật liên quan (đã chấp nhận trong G6, nhắc để ghi vào báo cáo): Rules cho chủ tài khoản tạo giao dịch `DEPOSIT` vào tài khoản thanh toán của chính mình tới 50 triệu/lần mà không có bằng chứng từ cổng (G6.1), và `authMethod` do app tự khai (G6.2).

## 3. Danh sách việc ưu tiên (nếu còn thời gian đến 1/12/2026)

| # | Việc | Ước lượng | Lý do |
|---|---|---|---|
| 1 | Màn Rút tiền cho Officer (và quyết định có thêm nạp tiền tại quầy) | Vừa | Đề nêu rõ nạp VÀ rút; hiện thiếu hẳn một nửa |
| 2 | Cho khách SỬA thông tin cá nhân (Rules + màn + OTP + audit), cập nhật Product Definition | Vừa | Đề nêu rõ, đang chủ ý làm ngược lại; cần chốt hiểu đề với giảng viên trước |
| 3 | Chatbot: link Lịch sử có lọc tháng, nhận "tháng này/trước", thêm link tiết kiệm/khoản vay/thống kê | Nhỏ đến vừa | Ví dụ trực tiếp trong đề |
| 4 | Saving: mục lợi nhuận theo từng tháng; Loan: nhãn "mỗi tháng/mỗi 2 tuần" + dữ liệu mẫu BIWEEKLY | Nhỏ | Chữ nghĩa của đề |
| 5 | Ảnh CCCD thật (chụp và lưu) cho eKYC | Vừa | "Upload ảnh" của đề |
| 6 | Nối `TransferDeviceRepository` với `FirebaseDeviceRepository` | Vừa | Để "thiết bị mới" khi giao dịch là thật |
| 7 | Sơ đồ: use case, component, infrastructure; làm mới class diagram và ERD; xuất ảnh | Nhỏ đến vừa | Báo cáo bắt buộc |
| 8 | Chạy TEST_CHECKLIST trên 3 cỡ máy với `USE_FIREBASE=true`, sửa lỗi, quay video demo | Lớn | Hiện 0/105 mục có kết quả; video là yêu cầu bắt buộc |
| 9 | ORS `preference: shortest`, chạy thử tuyến thật | Nhỏ | "Đường đi bộ ngắn nhất" |

## 4. Cập nhật sau Khối 13A (26/10/2026)

Đã lấp theo mã nguồn và test đơn vị (`testDebugUnitTest`, `npm test` của rules-test); CHƯA chạy trên máy (TEST_CHECKLIST mục "Khối 13A" còn 0 tick).

| Hàng ở mục 1 | Trước | Sau |
|---|---|---|
| Cán bộ sửa dữ liệu khách: nút Khóa | Thiếu | Nút Khóa/Mở khóa có lý do bắt buộc, audit `LOCK_CUSTOMER`/`UNLOCK_CUSTOMER`; khách bị khóa không đăng nhập, Smart OTP từ chối. Họ tên/ngày sinh vẫn không sửa; Rules chưa chặn theo `status` (BACKLOG 100) |
| eKYC: upload ảnh | Thiếu | Ảnh CCCD hai mặt chụp thật bằng CameraX, lưu `kyc/{uid}`; chưa OCR, chưa so mặt với ảnh CCCD (BACKLOG 99) |
| Mọi giao dịch qua 2FA | Thiếu (3 ngoại lệ) | Nạp VNPay đã qua Smart OTP (và mặt khi vượt ngưỡng), ghi `authMethod`. Còn: nạp ban đầu/giải ngân của cán bộ (`OFFICER`, có audit, ghi ở Architecture "Phạm vi 2FA") và rút tiền (chưa có màn) |
| Lợi nhuận theo tháng của saving | Thiếu (nhẹ) | Thẻ "Lãi theo tháng": lãi trong tháng và lãi tích lũy, dòng cuối khớp lãi trọn kỳ hạn |
| Mortgage mỗi tháng hoặc mỗi 2 tuần | Thiếu (nhẹ) | Nhãn "Mỗi tháng"/"Mỗi 2 tuần" cạnh số tiền kỳ; dữ liệu mẫu có khoản BIWEEKLY `9900445566` |
| Chatbot: link giao dịch trong tháng | Thiếu | Link tới Lịch sử đã lọc tháng hiện tại; thêm ý định hạn mức hôm nay, link tiết kiệm/khoản vay/hạn mức. Vẫn chưa có LLM |
| Gợi ý đường đi bộ ngắn nhất | Đủ có 2 điểm yếu | `preference: shortest`; chi nhánh gần nhất chọn theo đường đi bộ (3 ứng viên) khi có mạng, rơi về chim bay khi lỗi. Chưa kiểm với khóa ORS thật |
| Thiết bị mới khi giao dịch (mục 2e) | Mock | Bản Firebase dùng thiết bị thật (`DeviceBackedTransferDeviceRepository`) |
