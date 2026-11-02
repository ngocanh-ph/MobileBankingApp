# MAV Bank: Architecture Document (v1.2, 09/10/2026)

## 1. Ràng buộc và mục tiêu
- Nhóm 3 người, chưa học Kotlin, dùng Java. Deadline 01/12/2026.
- Chi phí 0 đồng: không gắn thẻ, không Firebase Blaze, không Google Cloud billing.
- UI bằng XML Views (khớp chương trình môn học: LinearLayout, RelativeLayout, ConstraintLayout, FrameLayout, Activity lifecycle).
- Không đăng Google Play (đã thống nhất với giảng viên, cần xác nhận bằng văn bản). Phân phối bằng APK ký.
- Mục tiêu chất lượng: tiền đúng tuyệt đối, bảo mật nhiều lớp, truy vết được, test được phần nghiệp vụ.
## 2. Kiến trúc tổng thể
Android single-Activity, nhiều Fragment, mẫu MVVM + UseCase + Repository.

```
UI (Fragment + XML + ViewBinding)
   -> ViewModel (LiveData, trạng thái màn hình)
      -> UseCase (luồng nghiệp vụ: Transfer, PayBill, Deposit, OpenLoan...)
         -> Domain Rules (thuần Java, không phụ thuộc Android/Firebase)
         -> Repository (interface)
            -> Data sources: Firestore | Mock providers | VNPay | OpenRouteService | Chatbot
```

Nguyên tắc:
1. Domain độc lập framework: LoanScheduler, InterestCalculator, TransferLimitRule, BiometricRule test được bằng JUnit không cần mạng.
2. Một TransactionService duy nhất cho mọi dòng tiền (chuyển tiền, trả hóa đơn, mua vé, nạp tiền).
3. Provider và payment gateway qua interface, mock hay thật chỉ đổi lớp cài đặt.
4. Tiền là long (VND), không dùng float/double.
5. Quy tắc nghiệp vụ (hạn mức, phí, ngưỡng) là config trong Firestore, Officer chỉnh được.
## 3. Tech stack
| Lớp | Công nghệ | Lý do | Phương án đã loại |
|---|---|---|---|
| Ngôn ngữ | Java (minSdk 26) | Nhóm chưa học Kotlin; java.time dùng trực tiếp | Kotlin |
| UI | XML + ViewBinding, Material 3 | Khớp môn học | Compose |
| Điều hướng | Navigation Component, Fragment | Cấu trúc rõ | Nhiều Activity |
| Kiến trúc | MVVM + UseCase + Repository | Tách lớp, dễ test | Activity chứa logic |
| Async | Firebase Task API, LiveData, ExecutorService | Phù hợp Java | Coroutines, RxJava |
| DI | ServiceLocator + ViewModelProvider.Factory | Đơn giản cho người mới | Hilt |
| Backend | Firebase Spark: Auth (email/password), Firestore | Cloud DB, miễn phí | SQLite (không chia sẻ dữ liệu giữa 2 role), Blaze |
| Ảnh eKYC | Nén JPEG, Base64 trong collection Firestore riêng | Cloud Storage bắt buộc Blaze | Cloud Storage |
| Mặt | CameraX + ML Kit Face Detection (phát hiện, cắt, liveness) + TFLite MobileFaceNet (vector đặc trưng, so khớp) | Chạy trên máy, miễn phí | Dịch vụ eKYC thương mại |
| Sinh trắc dự phòng | Android BiometricPrompt (vân tay) | Có sẵn | |
| OTP | Smart OTP (TOTP RFC 6238): secret 20 byte bọc AES-GCM trong Android Keystore, PIN băm PBKDF2, mở bằng PIN hoặc vân tay (khóa Keystore gắn sinh trắc), đếm sai và khóa tạm (`SmartOtpManager`, `LockoutPolicy`) | Miễn phí, giống ngân hàng VN | SMS OTP (tốn phí), email OTP (cần server) |
| Thanh toán | VNPay sandbox qua WebView + chữ ký HMAC | Sát thực tế VN, không cần server | Stripe (cần server) |
| Map | osmdroid (OpenStreetMap) | Miễn phí, không key | Google Maps (cần billing) |
| Routing đi bộ | OpenRouteService foot-walking. Base URL cấu hình một chỗ (`ORS_BASE_URL` trong `app/build.gradle.kts`, mặc định `https://api.heigit.org`; tên cũ `api.openrouteservice.org` ở `ORS_LEGACY_BASE_URL`). Gọi tên miền mới lỗi (host không phản hồi hoặc 404) thì thử tên cũ đúng một lần, vẫn lỗi thì `FallbackRoutingService` dùng đường thẳng. Key `ORS_API_KEY` đọc từ `local.properties`, gửi qua header `Authorization`, không nằm trong URL và không ghi log | Key miễn phí, không thẻ | OSRM demo (chỉ xe hơi) |
| Chatbot | Rule-based intent + deep link; lớp LLM (Gemini free tier, cần xác minh điều kiện) làm fallback | Luôn chạy được khi demo | Claude API / LLM trả phí |
| Test | JUnit, Mockito | Test domain rules | |

## 4. Luồng giao dịch chuẩn (mọi dòng tiền đi qua đây)
1. UI thu thập dữ liệu, ViewModel gọi UseCase, sinh transactionId (UUID) làm idempotency key.
2. Validate nghiệp vụ: tài khoản hợp lệ, số dư, hạn mức giao dịch và hạn mức ngày, người nhận tồn tại.
3. BiometricRule: nếu trên 10 triệu, hoặc tổng ngày trên 20 triệu, hoặc thiết bị mới thì bắt buộc xác thực khuôn mặt (liveness rồi so khớp TFLite) hoặc vân tay.
4. Smart OTP: người dùng mở khóa bằng PIN hoặc vân tay (`AuthStepHost.onBiometricUnlocked`); app sinh TOTP từ secret đã mở khóa và tự kiểm ±1 bước. Mỗi lượt tối đa 3 lần sai (`OtpAttempts`); sai quá ngưỡng của `policy/main` thì khóa tạm, rồi khóa tài khoản (Officer mở). Vân tay cũng là phương thức thay khuôn mặt: ghi `OTP_FINGERPRINT`.
5. Firestore runTransaction (atomic): đọc tài khoản gửi và nhận, kiểm tra lại số dư và hạn mức ngày, ghi cả hai phía, tạo document transaction (SUCCESS) và audit log. Nếu transactionId đã tồn tại thì trả kết quả cũ, không ghi lại.
6. Hạn mức ngày lưu trong chính document account (dailyUsed, dailyDate), vì Firestore client transaction không chạy được query.
7. Trả kết quả, cập nhật UI qua LiveData.
## 5. eKYC
Đề yêu cầu: quét mặt, upload ảnh lên hệ thống, dùng ảnh để verify khi giao dịch giá trị cao; Officer hỗ trợ cung cấp dữ liệu sinh trắc.
- Enrollment (Officer, tại quầy): chụp mặt khách bằng CameraX, ML Kit phát hiện và cắt mặt, TFLite tạo vector đặc trưng. Lưu ảnh nén (JPEG Base64) và vector vào collection kyc riêng trong Firestore. Pha B đã làm cho "Đăng ký lại khuôn mặt": vẫn chạy liveness hai thử thách (Officer giám sát nhưng ảnh in vẫn không được đăng ký) rồi chụp 3 khung thẳng mặt, gộp vector bằng trung bình rồi chuẩn hóa; ghi đè `kyc/{uid}` và audit `RE_ENROLL_FACE` (không có vector hay ảnh trong log). Bước 3 của tạo khách dùng chung màn quét này và ghi `kyc/{uid}` đầy đủ; Officer có thể chọn "Bỏ qua, đăng ký sau" (khách coi như chưa đăng ký mặt).
- Verification (Customer, giao dịch vượt ngưỡng), theo thứ tự:
    1. Liveness: app đưa thử thách ngẫu nhiên (chớp mắt, quay đầu trái/phải, cười). Dùng chỉ số của ML Kit: xác suất mắt mở, xác suất cười, góc quay đầu (Euler Y). Kiểm tra theo chuỗi khung hình trong thời gian giới hạn (ví dụ chớp mắt = mở, nhắm, mở lại). Hết giờ mà chưa đạt thì thất bại.
    2. Sau khi liveness đạt, chờ khung thẳng mặt (một mặt, quay không quá ngưỡng, mắt mở) rồi chụp, TFLite tạo vector, tính cosine similarity với vector đã lưu; từ ngưỡng `policy/main.faceMatchThreshold` trở lên thì chấp nhận. Ảnh lúc verify bị hủy ngay sau khi sinh vector, không lưu ở đâu.
    3. Tối đa 3 lần không khớp cho MỖI giao dịch (bộ đếm riêng, không chung với Smart OTP); hết lượt thì giao dịch bị hủy (`FACE_VERIFY_FAILED`) và ghi audit. Khách chưa có vector trong `kyc` thì không làm được giao dịch lớn (màn "Chưa đăng ký"), giao dịch nhỏ bình thường. Vector khác phiên bản model với model đang chạy thì không so được: coi như chưa đăng ký.
- Dự phòng: Officer xác minh trực tiếp tại quầy (Figma V3 không còn nút đăng ký lại khuôn mặt, khuôn mặt được lấy khi tạo khách). KHÔNG còn lối vân tay thay khuôn mặt cho giao dịch lớn (quyết định vòng 2 pha B); vân tay chỉ mở khóa Smart OTP và xác thực thiết bị mới.
- Hạn chế đã chấp nhận (ghi trong report): (1) bộ đếm 3 lần thử mặt tính theo giao dịch, không khóa theo khách: hết lượt thì giao dịch hủy nhưng giao dịch mới có 3 lần mới (BACKLOG 91); (2) không có server nên vector đã lưu nằm ở máy khách khi verify và app tự quyết khớp hay không, người sửa APK bỏ qua được; khách đọc được vector của chính mình theo Rules (BACKLOG 93, T9, T12); (3) chưa so khớp mặt với ảnh CCCD: màn CCCD đã chụp thật hai mặt (CameraX camera sau, thu nhỏ cạnh dài 1000 px, JPEG chất lượng 70, Base64) và lưu `idFrontBase64`, `idBackBase64` trong `kyc/{uid}` để cán bộ xem lại; không OCR (BACKLOG 90, 99).
- Giới hạn (ghi trong report): liveness kiểu này chặn ảnh tĩnh và ảnh in, không chặn video phát lại hoặc deepfake; đề không yêu cầu mức đó.
- Model so khớp: Qualcomm AI Hub MobileFaceNet (Apache-2.0 theo model card, 3.988.392 byte, vector 128 chiều), chạy trên máy bằng TFLite; nguồn, giấy phép và dữ liệu huấn luyện ghi ở `docs/THIRD_PARTY.md`. Giới hạn phải ghi trong report: trọng số huấn luyện trên MS-Celeb-1M (điều khoản chỉ cho nghiên cứu, bộ dữ liệu đã bị gỡ), nên model chỉ dùng cho đồ án học thuật, không phát hành; ngưỡng cosine chọn bằng số đo thực tế ở eKYC Lab (TEST_CHECKLIST mục J), không lấy theo tài liệu.
## 6. Chatbot
- Lớp 1 (trong app, 0 đồng): nhận diện ý định bằng từ khóa và mẫu câu, trả lời kèm deep link tới màn hình (nạp điện thoại, hóa đơn, giao dịch tháng, v.v.).
- Lớp 2 (fallback): nếu không hiểu, gửi câu hỏi cho LLM miễn phí với chỉ thị chỉ trả JSON {intent, params}. App map intent sang deep link.
- LLM không bao giờ truy cập tiền hoặc dữ liệu tài khoản; số liệu do app lấy từ Firestore. Không gửi dữ liệu người dùng thật vào LLM (gói free có thể dùng dữ liệu để cải thiện sản phẩm).
- API key để trong local.properties/BuildConfig, không commit.
- Claude Pro không bao gồm quyền gọi Claude API (thanh toán riêng), nên không dùng Claude API cho app.
## 7. Bảo mật theo lớp
- Authentication: Firebase Auth, PIN riêng cho Smart OTP.
- Authorization: Security Rules theo role (Customer chỉ đọc dữ liệu của mình; Officer đọc/sửa theo quyền; không ai ghi balance tùy ý ngoài mẫu giao dịch hợp lệ).
- Xác thực giao dịch: Smart OTP và sinh trắc học theo ngưỡng (QĐ 2345/QĐ-NHNN, hiệu lực 1/7/2024).
- Dữ liệu nhạy cảm: ảnh mặt trong collection riêng, rule chặt; khóa OTP trong Keystore; không hardcode secret.
- Audit log: mọi giao dịch và mọi thao tác sửa dữ liệu của Officer.
- Anti-abuse: giới hạn số lần sai PIN/OTP, khóa tạm.
### Phạm vi 2FA (Khối 13A)
- Mọi giao dịch của KHÁCH đều qua Smart OTP (kèm khuôn mặt khi vượt ngưỡng `BiometricRule`): chuyển tiền, thanh toán tiện ích, trả nợ, tất toán tiết kiệm, đổi hạn mức, và NẠP TIỀN VNPay (OTP trước khi mở cổng, `authMethod` là `OTP` hoặc `OTP_FACE`; `GatewayDepositUseCase.complete` từ chối cộng tiền nếu khoản nạp chưa được `authorize`).
- Ngoại lệ có chủ ý: nạp ban đầu khi mở tài khoản và giải ngân khoản vay do CÁN BỘ làm (`authMethod` `OFFICER`). Đó là thao tác nghiệp vụ của cán bộ đã đăng nhập, phân quyền bằng `RoleGuard`/Rules và có audit; không có OTP của khách vì khách không có mặt trong giao dịch tiền VÀO.
- Khách bị cán bộ khóa (`users.status` LOCKED): không đăng nhập được, và Smart OTP từ chối (`ACCOUNT_LOCKED`) nên không xác thực được giao dịch nào dù phiên đang mở. Rules chưa chặn ghi tiền theo `status` (BACKLOG 100).
- Thiết bị mới khi giao dịch: bản Firebase dùng `DeviceBackedTransferDeviceRepository` trên `FirebaseDeviceRepository` (máy hiện tại chưa tin cậy thì bắt buộc quét mặt); bản mock vẫn dùng công tắc debug.

## 8. Đánh đổi phải nêu trong report
1. Logic tiền và kiểm OTP chạy ở client vì không có server (0 đồng). Production phải chuyển lên server.
2. Ảnh eKYC trong Firestore thay vì object storage mã hóa.
3. Liveness chặn ảnh tĩnh, không chống video phát lại/deepfake.
4. Provider tiện ích và liên ngân hàng là mô phỏng qua interface chuẩn.
5. VNPay sandbox thật (cờ `USE_VNPAY_SANDBOX`, mock làm dự phòng khi thiếu khóa hoặc mất mạng): không có IPN callback (cần server), xác nhận kết quả qua return URL giả `https://mavbank.app/vnpay-return` bị chặn trong WebView. Tiền chỉ cộng khi chữ ký HMAC SHA512, mã TMN, số tiền khớp đơn và `vnp_ResponseCode` = `vnp_TransactionStatus` = `00`; idempotent theo `vnp_TxnRef` (= `txnId`). Một APK bị sửa vẫn có thể bỏ qua bước kiểm tra này (xem Security T13).
6. Không đăng Google Play theo thỏa thuận với giảng viên.
7. Giới hạn miễn phí Firestore (Spark): hạn chế listener realtime thừa.
## 9. Cấu trúc source
Clean Architecture kết hợp MVVM. Bốn thư mục gốc; phụ thuộc đi một chiều: `presentation` -> `domain` <- `data` (domain không biết gì về Firebase hay giao diện; ngoại lệ chấp nhận: LiveData và `Resource` xuất hiện ở interface Repository).
Cấp 1 chia theo loại, cấp 2 chia theo 4 vùng nghiệp vụ: `banking` (tài khoản, chuyển tiền, rút/nạp, tiết kiệm, vay, lịch sử), `identity` (đăng nhập, Smart OTP, khuôn mặt, cá nhân), `service` (tiện ích, QR, bản đồ, chatbot), `officer` (nghiệp vụ cán bộ).
```
MobileBankingApp/
  app/src/main/java/com/example/mobilebanking/
    core/            hạ tầng kỹ thuật: ServiceLocator, AppViewModelFactory, Resource, Event, Background, MavLock
    domain/
      model/         entity và giá trị: Account, Transaction, Customer, Money, Percent, DateUtils ...   (banking | identity | service | officer)
      repository/    interface Repository, cổng ra ngoài (PaymentGateway, RoutingService ...)
      usecase/       use case: TransferUseCase, OpenAccountUseCase ...
      rules/         luật nghiệp vụ, tính toán, kiểm tra (lãi, hạn mức, Liveness, VietQR ...)
    data/
      firebase/      hạ tầng Firestore dùng chung (FirebaseEnv, mapper, LiveData)
      banking/ identity/ service/ officer/    cài đặt Repository, nhà cung cấp dữ liệu giả của Tiện ích, cổng VNPay
    presentation/
      common/        component, dialog, tiện ích giao diện dùng chung (Design System)
      main/          MainActivity, GalleryActivity
      banking/ identity/ service/ officer/    mỗi màn một Fragment + ViewModel, nhóm theo tính năng
  app/src/main/res/  layout XML, drawable, theme
  app/src/test/      unit test đặt theo đúng cấu trúc của source; testing/ chứa fake và mock dùng riêng cho test
  firebase/          seed dữ liệu mẫu, test rules
  docs/
```

## 10. Đối chiếu đề
Đã đối chiếu 7 business requirements và 5 technical requirements. Điểm củng cố: so khớp khuôn mặt cộng liveness (không chỉ phát hiện) và chatbot đủ "intelligent" (rule + LLM fallback). Điểm ghi minh bạch: logic phía client, mock provider, không Google Play (cần xác nhận của giảng viên bằng văn bản).

## 11. Rủi ro chính
| Rủi ro | Giảm thiểu |
|---|---|
| VNPay sandbox đăng ký chậm hoặc bị đòi phí | Mock gateway giống VNPay làm dự phòng |
| OpenRouteService hết hạn mức | Dự phòng đường thẳng và khoảng cách ước tính |
| So khớp mặt hoặc liveness kém chính xác | Ngưỡng nới, vân tay dự phòng, Officer duyệt thủ công khi cần |
| Gemini free tier đổi chính sách | Lớp 1 rule-based vẫn chạy độc lập |
| Hết hạn mức miễn phí Firestore | Giảm đọc thừa, cache, dữ liệu demo nhỏ |
| Nhóm mới học Java/Android, tiến độ trễ | Làm vertical slice sớm (Auth, Transfer), review chéo |
 
> Ghi chú (14/10/2026): package gốc của project là `com.example.mobilebanking` (theo CLAUDE.md), thay cho `vn.mavbank` trong bản v1.2; các tên khác trong tài liệu giữ nguyên.

> Ghi chú (25/10/2026, Khối 10): bước 5 của mục 4 đã được cài đặt bằng `FirestoreTransferLedger` (Firestore `runTransaction`) và Security Rules v2; xem Security and Data Model, Phần G. Chế độ mock (`USE_FIREBASE=false`) dùng cùng `TransactionService` trên sổ cái trong bộ nhớ.

