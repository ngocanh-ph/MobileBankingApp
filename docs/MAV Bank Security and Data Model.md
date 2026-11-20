# MAV Bank: Security và Data Model (v1.1, 09/10/2026)

Thay đổi so với v1: thêm Notification, bắt buộc Beneficiary, thêm accountDirectory (tra tên người nhận), chốt 3 quyết định thiết kế kèm mức ưu tiên, thêm mối đe dọa T14.

# PHẦN A. THREAT MODEL

Bối cảnh: không có server (0 đồng), nên mọi kiểm tra chạy ở client. Hai tuyến phòng thủ thật sự là (1) Firestore Security Rules do Google thực thi, client không qua mặt được, và (2) tính atomic của Firestore transaction. Còn các kiểm tra trong app (OTP, sinh trắc) bảo vệ khỏi người dùng thật thao tác sai hoặc kẻ trộm điện thoại, nhưng không chống được người cố tình sửa APK. Đây là rủi ro tồn dư (residual risk) phải ghi rõ trong report.

| # | Mối đe dọa | Kịch bản | Biện pháp | Mức còn lại |
|---|---|---|---|---|
| T1 | Sửa balance trực tiếp | Customer dùng SDK ghi thẳng accounts/{id}.balance | Rules: không cho ghi balance riêng lẻ. Chỉ cho ghi khi cùng batch có document transaction khớp (dùng getAfter()): tiền trừ bên gửi đúng bằng tiền cộng bên nhận, ownerUid bên gửi là người gọi | Thấp, nếu test kỹ bằng Emulator |
| T2 | Nâng quyền | User tự đặt role=OFFICER | Rules: field role chỉ đọc với user; chỉ Officer tạo user mới. Officer đầu tiên tạo thủ công trong console (bootstrap) | Thấp |
| T3 | Giao dịch trùng (replay, bấm 2 lần, mất mạng) | Gửi lại cùng yêu cầu | txnId do client sinh (UUID) làm document id; Rules chỉ cho create nếu chưa tồn tại | Thấp |
| T4 | Double spend (2 giao dịch song song) | 2 máy cùng rút số dư | Firestore runTransaction (atomic, tự retry) | Thấp |
| T5 | Vượt hạn mức | Chuyển quá hạn mức ngày | Rules kiểm tra dailyUsed + amount <= dailyLimit từ dữ liệu trong chính document account | Thấp |
| T6 | Brute force OTP/PIN | Thử mã liên tục | **Đã làm (Khối 11):** PIN lưu băm PBKDF2-HMAC-SHA256 có salt; đếm sai trong SharedPreferences (secret bọc AES-GCM trong Keystore) và bản sao users/{uid}.failedAuthCount/lockedUntil; cứ `otpMaxAttempts` lần sai thì khóa tạm `lockMinutes` phút, 3 lần khóa tạm thì users.status=LOCKED (Officer mở); TOTP chỉ nhận cửa sổ +-1 bước; Rules v3 giới hạn cách ghi bộ đếm | Trung bình: kẻ sửa APK đặt lại bộ đếm trên server về 0 (Rules không phân biệt được); bộ đếm cục bộ bị xóa khi xóa dữ liệu app |
| T7 | Mất điện thoại | Kẻ trộm mở app | **Đã làm (Khối 11):** Smart OTP khóa bằng PIN/vân tay (khóa Keystore gắn sinh trắc, vô hiệu khi đổi vân tay); mở app sau khi tắt hẳn phải qua BiometricPrompt gắn CryptoObject (thất bại thì đăng xuất cục bộ); tự khóa sau 2 phút ở nền; thiết bị mới bắt buộc vân tay rồi tạo PIN mới; khóa tài khoản và Officer mở khóa; đổi SĐT và xóa thiết bị thu hồi tin cậy | Thấp |
| T8 | Officer lạm quyền | Sửa dữ liệu khách không để lại dấu vết | auditLogs chỉ cho create, không update/delete; Officer không được ghi balance trực tiếp | Thấp |
| T9 | Lộ ảnh/vector khuôn mặt | Đọc kyc của người khác | Collection kyc riêng, chỉ chủ tài khoản và Officer đọc; không lưu ở nơi khác | Trung bình (vector nằm ở client khi verify) |
| T10 | Lộ khóa trong APK | Giải nén APK lấy key | Key trong local.properties, không commit; chỉ dùng khóa free/sandbox; **Smart OTP secret 20 byte bọc AES-GCM trong Keystore, không bao giờ lên Firestore hay log; PIN chỉ lưu băm PBKDF2**; `trusted` của thiết bị do khách tự khai (BACKLOG #86) | Chấp nhận (khóa sandbox) |
| T11 | Lộ màn hình | Chụp/ghi màn hình số dư, OTP | FLAG_SECURE ở màn hình nhạy cảm | Thấp |
| T12 | APK bị sửa để bỏ qua OTP/sinh trắc | Kẻ có kỹ năng chỉnh app | Rules vẫn chặn những gì kiểm chứng được từ dữ liệu (T1, T3, T5). Không chặn được việc giả mạo trường authMethod | **Cao, ghi vào report** (cần server để giải quyết) |
| T13 | Giả mạo phiên VNPay | Sửa kết quả trả về | Kiểm tra chữ ký HMAC SHA512 của kết quả (bỏ `vnp_SecureHash`, `vnp_SecureHashType`), `vnp_TmnCode`, `vnp_Amount` khớp đơn, `vnp_ResponseCode` và `vnp_TransactionStatus` đều `00`; không cộng tiền nếu sai; cộng qua `TransactionService` idempotent theo `vnp_TxnRef`. Cổng sandbox không bao giờ được app ký giùm kết quả | Trung bình (sandbox thật nhưng không có IPN) |
| T14 | Dò tên chủ tài khoản và spam thông báo | Duyệt accountDirectory để thu thập tên; gửi thông báo rác cho người khác | accountDirectory chỉ cho get theo số tài khoản, cấm list; notification chỉ cho create với type và field hợp lệ, chỉ chủ nhân đọc và đánh dấu đã đọc | Thấp đến trung bình (chấp nhận, ghi report) |

Các biện pháp "an toàn mặc định" khác: TLS (Firebase mặc định), mã hóa at-rest do Google, không log dữ liệu nhạy cảm, không hardcode secret.

Điểm kỹ thuật cần biết sớm:
- Tạo user Firebase Auth từ phía Officer: `createUserWithEmailAndPassword` sẽ đăng nhập luôn vào user mới và đá Officer ra. Cách xử lý: khởi tạo một **FirebaseApp phụ (secondary)** để tạo user, Officer giữ nguyên phiên.
- Rules có giới hạn số lần gọi get/exists/getAfter trong mỗi request. Thiết kế giao dịch chỉ chạm tối đa 2 account và 1 transaction (cộng notification, accountDirectory không cần đọc trong Rules) để nằm trong giới hạn.
- Firestore client transaction không chạy được query, nên mọi thứ transaction cần đọc phải truy cập bằng document id (đã đưa dailyUsed vào account).
- Thông báo đẩy khi app đã tắt cần FCM kèm server gửi, nên MAV Bank không có push khi app đóng (ghi vào report).
# PHẦN B. DATA MODEL (Firestore)

Nguyên tắc: tiền là số nguyên (long, đơn vị đồng); id có ý nghĩa nghiệp vụ dùng làm document id để đảm bảo duy nhất (số tài khoản, txnId); dữ liệu hay đọc cùng nhau thì lưu cùng nhau (denormalize có kiểm soát); thời gian dùng Timestamp.

## B1. users/{uid}  (uid = Firebase Auth uid)
| Field | Kiểu | Ghi chú |
|---|---|---|
| role | string | CUSTOMER hoặc OFFICER. Bất biến với user |
| fullName, email, phone | string | |
| nationalId, dateOfBirth, address | string, string, string | Thông tin KYC văn bản |
| status | string | ACTIVE, LOCKED, PENDING_KYC |
| kycStatus | string | NONE, ENROLLED |
| failedAuthCount, lockedUntil | number, timestamp | Chống brute force |
| createdAt, createdBy | timestamp, string | createdBy = uid Officer |

Subcollection users/{uid}/devices/{deviceId}: deviceModel, registeredAt, lastActiveAt, trusted (bool), smartOtpActivated (bool). deviceId = SHA-256(ANDROID_ID + UUID cài đặt) cắt 32 ký tự hex (`DeviceId`), nên gỡ cài đặt là thành thiết bị mới. Không có document hoặc trusted=false là thiết bị lạ.

Subcollection users/{uid}/beneficiaries/{id} (danh bạ người nhận, bắt buộc): bankCode, accountNumber, name (tên chủ tài khoản đã xác minh lúc lưu), alias (tên gợi nhớ), createdAt.

Subcollection users/{uid}/notifications/{id} (thông báo, bắt buộc): type, title, body, deepLink (đích điều hướng trong app), read (bool), createdAt.
- type gồm: TRANSFER_RECEIVED, TRANSFER_SENT, PAYMENT_SENT (thanh toán tiện ích: hóa đơn, nạp điện thoại, mua vé/hàng), DEPOSIT_RECEIVED (tiền vào từ nạp ban đầu, giải ngân hoặc cổng thanh toán, không phải chuyển khoản), ACCOUNT_LOCKED, RATE_CHANGED, LOAN_DUE_SOON, LOAN_OVERDUE, KYC_ENROLLED, SECURITY_ALERT, SAVING_MATURED.
- Ai ghi: TransactionService ghi thông báo cho người nhận trong cùng batch với giao dịch; Officer ghi khi khóa tài khoản hoặc đổi lãi suất; app tự sinh (ở máy người dùng) cho LOAN_DUE_SOON, LOAN_OVERDUE, SAVING_MATURED khi mở app.
- Rules: chỉ chủ nhân đọc; chủ nhân chỉ được sửa trường read; người khác chỉ được create và chỉ với type, field hợp lệ.
## B2. kyc/{uid}
faceJpegBase64 (ảnh mặt đã căn chỉnh 112x112, JPEG chất lượng 85, vài KB; thay cho faceImageB64 trong thiết kế ban đầu), embedding (array number, 128 số đã chuẩn hóa L2, trung bình của 3 khung), modelVersion (phiên bản model sinh vector; khác model đang chạy thì không so được), enrolledBy (uid Officer), enrolledAt.
Tách riêng để Rules chặt hơn và không kéo ảnh theo mỗi lần đọc users. Bản ghi giữ chỗ (luồng tạo khách chưa quét thật) không có embedding và được coi là CHƯA ĐĂNG KÝ.
Rules (Khối 12 pha B): chỉ Officer ghi, `enrolledBy` phải là chính Officer, chỉ các trường trên, embedding (nếu có) 16 đến 512 số, ảnh tối đa 60.000 ký tự; khách đọc được hồ sơ của chính mình (app so khớp trên máy, giới hạn T9 và BACKLOG 93). Audit: `RE_ENROLL_FACE` (Officer; `before` chỉ `modelVersion`, `enrolledAt`; `after` thêm `reason`) và `FACE_VERIFY_FAILED` (khách; `after` chỉ `txnId`, `attempts`); Rules chặn mọi khóa khác để vector và ảnh không lọt vào log.

## B3. accounts/{accountNumber}  (document id = số tài khoản 10 chữ số, duy nhất)
Một Customer có thể có nhiều account cùng loại.

Trường chung:
| Field | Kiểu | Ghi chú |
|---|---|---|
| ownerUid | string | |
| type | string | CHECKING, SAVING, MORTGAGE |
| status | string | ACTIVE, FROZEN, CLOSED |
| openedAt | timestamp | |
| dailyUsed, dailyDate | number, string (yyyy-MM-dd) | Cộng dồn trong ngày (đặt lại khi sang ngày) |
| perTxnLimit, dailyLimit | number | Customer tự đặt, không vượt policy |

Trường theo loại:
- CHECKING: balance.
- SAVING: principal, termMonths, annualRate (chốt tại ngày gửi), startDate, maturityDate, payoutAccount (CHECKING nhận tiền khi đáo hạn), settled (bool).
- MORTGAGE: principal, outstanding (dư nợ gốc còn lại), annualRate, termYears, repaymentMethod (REDUCING_BALANCE hoặc ANNUITY), frequency (MONTHLY hoặc BIWEEKLY), startDate, nextDueDate, nextDueAmount, repayAccount (CHECKING trả nợ), status con (CURRENT, OVERDUE, PAID_OFF).
  Subcollection accounts/{accountNumber}/installments/{no} (chỉ MORTGAGE, tạo một lần lúc Officer lập khoản vay bằng batch): no, dueDate, principalPart, interestPart, total, balanceAfter, status (PENDING, PAID, OVERDUE), paidTxnId.

## B3b. accountDirectory/{accountNumber}  (tra tên người nhận)
ownerName, type, status, bankCode ("MAV"). Được tạo cùng lúc với account (cùng batch của Officer). Mọi user đã đăng nhập được get theo số tài khoản; cấm list. Dùng để hiện "Tên chủ tài khoản" khi nhập số tài khoản người nhận (như app ngân hàng thật) và để lưu beneficiary. Chỉ tài khoản CHECKING nhận chuyển tiền.

## B4. transactions/{txnId}  (txnId = UUID client sinh, đóng vai idempotency key)
| Field | Kiểu | Ghi chú |
|---|---|---|
| type | string | TRANSFER_INTERNAL, TRANSFER_EXTERNAL, DEPOSIT, WITHDRAW, BILL_PAYMENT, TOPUP, CHECKOUT, LOAN_REPAYMENT, SAVING_OPEN, INTEREST_CREDIT |
| fromAccount, toAccount | string | null nếu một phía ngoài hệ thống (nạp từ VNPay, rút tại quầy) |
| toBankCode, toAccountNumber, toName | string | Chỉ dùng cho liên ngân hàng |
| accountIds | array string | Gồm các account liên quan, phục vụ truy vấn lịch sử (array-contains) |
| participantUids | array string | Để Rules cho phép đọc |
| amount, fee | number | |
| fromBalanceAfter, toBalanceAfter | number | Dùng cho sao kê |
| status | string | PENDING, SUCCESS, FAILED, REVERSED |
| refCode | string | Mã tham chiếu hiển thị cho người dùng |
| description | string | |
| authMethod | string | OTP, OTP_FACE (OTP_FINGERPRINT chỉ còn trong lịch sử cũ, Rules không cho tạo mới) |
| deviceId | string | |
| orderId | string | Nếu là thanh toán tiện ích |
| createdAt | timestamp | |

Index cần tạo: accountIds (array-contains) + createdAt (giảm dần). Firestore sẽ báo link tạo index ở lần chạy đầu.

## B5. orders/{orderId}  (đơn tiện ích)
serviceType (ELECTRICITY, WATER, PHONE_TOPUP, FLIGHT, MOVIE, HOTEL, ECOMMERCE), providerId, ownerUid, payload (map, chứa chi tiết theo loại), amount, txnId, status, ticketCode (nếu có), createdAt.

## B6. Dữ liệu tham chiếu và mock
- banks/{bankCode}: name, shortName, active (danh sách ngân hàng liên ngân hàng mô phỏng).
- branches/{id}: name, address, latitude, longitude, openHours (dạng "08:00-17:00"), phone, type (BRANCH hoặc ATM).
- interestRates/{termMonths}: termMonths = 0 là lãi suất KHÔNG KỲ HẠN (tất toán trước hạn đọc từ đây, `policy/main.demandRate` chỉ là mặc định khi chưa có), annualRate, updatedBy, updatedAt (Officer chỉnh; ghi audit log).
- policy/main: biometricPerTxn (10000000), biometricDaily (20000000), defaultPerTxnLimit, defaultDailyLimit, feeTable, otpMaxAttempts, lockMinutes, demandRate (lãi suất không kỳ hạn %/năm, dùng khi rút sổ tiết kiệm trước hạn; mô phỏng 0,5).
- mockBills/{customerCode}: providerId, customerName, period, amount, status (dữ liệu hóa đơn điện, nước giả).
- catalog/{itemId}: category (FLIGHT, MOVIE, HOTEL, PRODUCT), title, details (map), price, stock hoặc giờ chiếu.
- topupProviders/{id}: name, denominations (array).
## B7. auditLogs/{id}  (bất biến)
actorUid, actorRole, action (ví dụ UPDATE_INTEREST_RATE, EDIT_CUSTOMER, CREATE_ACCOUNT, TRANSFER), targetType, targetId, before (map), after (map), deviceId, at. Rules chỉ cho create.
- `EDIT_CUSTOMER` (Officer sửa SĐT, email, địa chỉ của khách): targetId là uid khách; before và after chỉ gồm các trường có đổi (`phone`, `email`, `address`); lý do bắt buộc nằm ở `after.reason`.
- `CUSTOMER_SELF_EDIT` (khách tự sửa email và địa chỉ của chính mình, Khối 13B): actorUid = targetId = uid khách, actorRole `CUSTOMER`; before và after có đúng hai khóa `email`, `address`. Id cố định `selfedit-<uid>-<SHA-256 hex chữ HOA của "emailTrước|địaChỉTrước|emailSau|địaChỉSau">` để Rules buộc mỗi lần sửa hồ sơ phải đi kèm đúng một audit (xem H.13B).
- `UPDATE_INTEREST_RATE`: một dòng cho mỗi kỳ hạn đổi, targetId là số tháng ("0" là lãi suất không kỳ hạn), before và after có `annualRatePercent`.

## B8. Ba quyết định thiết kế (đã chốt, ưu tiên bám đề trước, thực tế sau)
Đề bài chỉ yêu cầu VIEW đối với saving và mortgage. Phần thực tế hơn được làm sau khi phần đề bắt buộc xong.

| # | Quyết định | Phần đề bắt buộc (P0) | Phần mở rộng thực tế (P1) |
|---|---|---|---|
| 1 | Mortgage | Xem số tiền phải trả mỗi tháng hoặc mỗi 2 tuần, bảng lịch trả nợ, 2 phương pháp tính | Nút "Thanh toán kỳ này" đi qua pipeline đầy đủ (OTP); kỳ quá hạn tự đánh dấu OVERDUE khi mở app; không tự trừ tiền ngầm |
| 2 | Saving | Xem lãi suất và lãi mỗi tháng (tính từ công thức, không lưu); Officer chỉnh lãi suất | Đáo hạn xử lý lười (lazy settlement): khi Customer mở app, sổ tới hạn mà chưa settled thì app tạo giao dịch INTEREST_CREDIT trả gốc cộng lãi về payoutAccount; rút trước hạn tính lãi không kỳ hạn |
| 3 | Hạn mức | Hạn mức mặc định theo policy | Customer tự đặt hạn mức thấp hơn cho từng account |

# PHẦN C. ERD

```mermaid
erDiagram
    USER ||--o{ ACCOUNT : owns
    USER ||--o| KYC_PROFILE : has
    USER ||--o{ DEVICE : registers
    USER ||--o{ BENEFICIARY : saves
    USER ||--o{ NOTIFICATION : receives
    USER ||--o{ AUDIT_LOG : "acts in"
    ACCOUNT ||--o| ACCOUNT_DIRECTORY : "listed in"
    ACCOUNT ||--o{ TRANSACTION : "takes part in"
    ACCOUNT ||--o{ INSTALLMENT : "has (mortgage)"
    ACCOUNT }o--o| ACCOUNT : "linked payout or repay"
    TRANSACTION ||--o| ORDER : "pays for"
    BANK ||--o{ TRANSACTION : "external destination"
    CATALOG_ITEM ||--o{ ORDER : "referenced by"
    MOCK_BILL ||--o{ ORDER : "referenced by"
 
    USER {
        string uid PK
        string role
        string fullName
        string email
        string status
        string kycStatus
    }
    KYC_PROFILE {
        string uid PK
        string faceImageB64
        array embedding
        string enrolledBy
    }
    DEVICE {
        string deviceId PK
        boolean trusted
        boolean smartOtpActivated
    }
    BENEFICIARY {
        string id PK
        string bankCode
        string accountNumber
        string name
        string alias
    }
    NOTIFICATION {
        string id PK
        string type
        string title
        string deepLink
        boolean read
        timestamp createdAt
    }
    ACCOUNT {
        string accountNumber PK
        string ownerUid FK
        string type
        string status
        long balance
        long dailyUsed
    }
    ACCOUNT_DIRECTORY {
        string accountNumber PK
        string ownerName
        string type
        string status
    }
    INSTALLMENT {
        int no PK
        date dueDate
        long principalPart
        long interestPart
        string status
    }
    TRANSACTION {
        string txnId PK
        string type
        string fromAccount FK
        string toAccount FK
        long amount
        long fee
        string status
        string authMethod
    }
    ORDER {
        string orderId PK
        string serviceType
        string txnId FK
        long amount
    }
    BANK {
        string bankCode PK
        string name
    }
    BRANCH {
        string id PK
        string name
        double latitude
        double longitude
    }
    INTEREST_RATE {
        int termMonths PK
        double annualRate
    }
    POLICY {
        string id PK
        long biometricPerTxn
        long biometricDaily
    }
    CATALOG_ITEM {
        string itemId PK
        string category
        long price
    }
    MOCK_BILL {
        string customerCode PK
        long amount
    }
    AUDIT_LOG {
        string id PK
        string actorUid FK
        string action
        timestamp at
    }
```

# PHẦN D. CLASS DIAGRAM (domain)

```mermaid
classDiagram
    class User {
        <<abstract>>
        +String uid
        +String fullName
        +String email
        +UserStatus status
    }
    class Customer {
        +String nationalId
        +KycStatus kycStatus
    }
    class Officer
    User <|-- Customer
    User <|-- Officer
 
    class Account {
        <<abstract>>
        +String accountNumber
        +String ownerUid
        +AccountStatus status
        +long dailyUsed
        +long dailyLimit
    }
    class CheckingAccount {
        +long balance
    }
    class SavingAccount {
        +long principal
        +int termMonths
        +double annualRate
        +LocalDate maturityDate
        +long monthlyProfit()
    }
    class MortgageAccount {
        +long outstanding
        +RepaymentMethod method
        +PaymentFrequency frequency
        +LocalDate nextDueDate
        +long nextDueAmount
    }
    Account <|-- CheckingAccount
    Account <|-- SavingAccount
    Account <|-- MortgageAccount
    Customer "1" --> "*" Account : owns
    Customer "1" --> "*" Beneficiary : saves
    Customer "1" --> "*" Notification : receives
    MortgageAccount "1" --> "*" Installment : schedule
 
    class Beneficiary {
        +String bankCode
        +String accountNumber
        +String name
        +String alias
    }
    class Notification {
        +NotificationType type
        +String title
        +String body
        +String deepLink
        +boolean read
    }
    class Installment {
        +int no
        +LocalDate dueDate
        +long principalPart
        +long interestPart
        +InstallmentStatus status
    }
 
    class LoanScheduler {
        <<interface>>
        +generate(LoanTerms) List~Installment~
    }
    class ReducingBalanceScheduler
    class AnnuityScheduler
    LoanScheduler <|.. ReducingBalanceScheduler
    LoanScheduler <|.. AnnuityScheduler
    MortgageAccount ..> LoanScheduler : uses
 
    class Transaction {
        +String txnId
        +TransactionType type
        +long amount
        +long fee
        +TransactionStatus status
        +AuthMethod authMethod
    }
    Account "1" --> "*" Transaction : takes part in
 
    class BiometricRule {
        +requiresBiometric(amount, dailyUsed, newDevice) boolean
    }
    class TransferLimitRule {
        +validate(Account, amount) ValidationResult
    }
    class TransactionService {
        +execute(TransferRequest) Resource~Transaction~
    }
    class NotificationService {
        +notify(uid, type, payload)
    }
    TransactionService ..> BiometricRule
    TransactionService ..> TransferLimitRule
    TransactionService ..> OtpVerifier
    TransactionService ..> FaceVerifier
    TransactionService ..> TransactionRepository
    TransactionService ..> NotificationService
 
    class OtpVerifier {
        <<interface>>
        +verify(code) boolean
    }
    class SmartOtp
    OtpVerifier <|.. SmartOtp
 
    class FaceVerifier {
        <<interface>>
        +verify(liveFrame, storedEmbedding) boolean
    }
 
    class UtilityProvider {
        <<interface>>
        +lookup(request) Quote
        +fulfill(order) Receipt
    }
    class MockBillProvider
    class MockTopupProvider
    class MockCatalogProvider
    UtilityProvider <|.. MockBillProvider
    UtilityProvider <|.. MockTopupProvider
    UtilityProvider <|.. MockCatalogProvider
 
    class PaymentGateway {
        <<interface>>
        +createPaymentUrl(amount, txnId) String
        +verifyReturn(params) boolean
    }
    class VnPayGateway
    class MockGateway
    PaymentGateway <|.. VnPayGateway
    PaymentGateway <|.. MockGateway
 
    class TransactionRepository {
        <<interface>>
    }
    class AccountRepository {
        <<interface>>
    }
    class FirestoreTransactionRepository
    TransactionRepository <|.. FirestoreTransactionRepository
```

# PHẦN E. DESIGN PATTERNS (để viết vào report)
| Pattern | Áp dụng ở đâu | Lý do |
|---|---|---|
| MVVM | Mọi màn hình | Tách UI và trạng thái |
| Repository | Truy cập dữ liệu | Domain không biết Firebase |
| Strategy | LoanScheduler (2 phương pháp), UtilityProvider, PaymentGateway | Đổi thuật toán/nhà cung cấp không sửa luồng |
| Template/Facade | TransactionService | Một cửa cho mọi dòng tiền |
| Observer | LiveData, Firestore listener (thông báo realtime) | UI tự cập nhật |
| Factory | Tạo Account theo type, Scheduler theo method | Tập trung logic khởi tạo |
| Singleton | ServiceLocator | Dùng chung đối tượng |
| Adapter | Bọc Firebase/VNPay/ORS sau interface | Dễ thay, dễ test |

# PHẦN F. QUYẾT ĐỊNH ĐÃ CHỐT
1. Có màn hình thông báo (trong app + thông báo hệ thống khi app đang chạy, không push khi app đóng).
2. Có danh bạ người nhận (beneficiary), tra tên chủ tài khoản qua accountDirectory.
3. Ba quyết định B8 đã chốt theo hướng đề bắt buộc trước (P0), thực tế sau (P1).
4. Khách có nhiều tài khoản cùng loại.
5. Dữ liệu cá nhân: họ tên, CCCD, ngày sinh, SĐT chỉ Officer sửa (đề bài); email và địa chỉ do Officer sửa hoặc **khách tự sửa (Khối 13B, thay quyết định "khách chỉ đọc" trước đó)**. Officer sửa ghi audit `EDIT_CUSTOMER` (actor là Officer, target là khách, before/after chỉ gồm các trường đổi, lý do bắt buộc nằm ở after.reason). Khách tự sửa phải qua Smart OTP, ghi audit `CUSTOMER_SELF_EDIT` (before/after là email và address) và nhận thông báo. Chỉnh lãi suất ghi `UPDATE_INTEREST_RATE` cho mỗi kỳ hạn đổi và tạo thông báo `RATE_CHANGED` cho khách có sổ tiết kiệm.
6. Phạm vi mock của Khối 8b (rủi ro tồn dư, sẽ làm cùng Firebase Auth): đăng nhập sinh trắc học mới ở mức mock (BiometricPrompt thật nhưng phiên mở lại dựa vào thiết bị tin cậy, chưa có token phiên thật; token thật là refresh token Firebase Auth khóa Keystore gắn sinh trắc). Mật khẩu, danh sách thiết bị đăng nhập và cờ `mustChangePassword` đang giữ trong bộ nhớ, mất khi tắt app. Lịch sử 3 mật khẩu gần nhất chưa có, hiện chỉ yêu cầu khác mật khẩu hiện tại. Hủy kích hoạt Smart OTP đăng xuất người dùng và lần đăng nhập sau phải tạo PIN mới.
7. Quyết định triển khai Firebase ở Khối 9 (25/10/2026):
   - Đăng nhập bằng Firebase Auth Email/Password với email giả `<sđt>@mavbank.app` (cán bộ: `<tên đăng nhập>@mavbank.app`). Cờ `mustChangePassword` nằm ở `users/{uid}`; khách chỉ bỏ được cờ này (Rules). Cán bộ tạo khách bằng FirebaseApp phụ rồi ghi `users` và `kyc` cùng một batch; mở tài khoản ghi `accounts` và `accountDirectory` cùng một batch (account mới phải có số dư 0).
   - Lệch nhẹ so với Phần B: `users` có thêm `cif` và `mustChangePassword`; `accounts` có thêm `name`, SAVING có thêm `originalPrincipal`, MORTGAGE dùng `outstanding` làm dư nợ và `loanStatus` làm trạng thái con; ngày (`startDate`, `maturityDate`, `nextDueDate`, `dueDate`) lưu chuỗi `yyyy-MM-dd`; `accountDirectory` chứa cả bản ghi ngân hàng khác (danh bạ Napas mô phỏng, `bankCode` khác MAV) do seed nạp; `kyc/{uid}` do luồng tạo khách ghi dưới dạng bản giữ chỗ (`modelVersion: "mock"`, không vector); vector thật do "Đăng ký lại khuôn mặt" của Officer ghi (Khối 12 pha B).
   - Đăng xuất chỉ xóa phiên trong app; token Firebase Auth được giữ lại khi khách đã bật đăng nhập sinh trắc học (để mở lại phiên), ngược lại đăng xuất hẳn.
   - Bootstrap (T2): Firestore ở test mode lúc nạp dữ liệu mẫu (user cán bộ đầu tiên không tạo được từ client), sau đó dán `firestore.rules`. Rules được kiểm bằng Emulator ở `firebase/rules-test`.
   - Phần tiền (sổ cái, transactions, thông báo người nhận) chưa lên Firestore, xem BACKLOG mục 68.
8. Khối 10 (25/10/2026): mọi dòng tiền chạy trên Firestore bằng MỘT pipeline (`TransactionService` qua `FirestoreTransferLedger`, `runTransaction`) và Security Rules v2 chặn ghi số dư tùy ý. Chi tiết ở Phần G.

# PHẦN G. PIPELINE GIAO DỊCH TRÊN FIRESTORE VÀ SECURITY RULES V2

## G1. Pipeline duy nhất
```
UI -> ViewModel -> UseCase (TransferUseCase, PayUtility, LoanRepayment, SettleMaturedSaving, GatewayDeposit, OpenAccount...)
   -> TransactionService.transfer / pay / credit(deposit) / withdraw      (quy tắc nghiệp vụ thuần Java)
      -> TransferLedger.atomically  =  Firestore runTransaction            (FirestoreTransferLedger)
            1. ĐỌC (tx.get): tài khoản gửi và nhận, transactions/{txnId}, refCodes, ...
            2. KIỂM TRA lại trong giao dịch: ACTIVE, số dư, hạn mức mỗi giao dịch, hạn mức ngày (dailyUsed, dailyDate)
            3. GOM thay đổi trong bộ nhớ (đọc lại được điều vừa ghi)
            4. GHI một lần ở cuối, tất cả hoặc không gì cả
```
Không còn đường ghi tiền nào khác: nạp tiền VNPay, đáo hạn và tất toán sớm (INTEREST_CREDIT), trả nợ (LOAN_REPAYMENT), thanh toán hóa đơn/nạp điện thoại/mua vé (BILL_PAYMENT, TOPUP, CHECKOUT), nạp ban đầu và giải ngân (DEPOSIT), rút tại quầy (WITHDRAW) đều gọi `TransactionService`. Mã lỗi nghiệp vụ giữ nguyên bộ `TransferFailure` mà giao diện đã ánh xạ sang thông báo Figma: `INSUFFICIENT_BALANCE`, `EXCEEDS_PER_TXN_LIMIT`, `EXCEEDS_DAILY_LIMIT`, `EXCEEDS_INTERBANK_LIMIT`, `ACCOUNT_NOT_ACTIVE` (gồm tài khoản bị khóa), `RECIPIENT_NOT_FOUND`... Lỗi nghiệp vụ sau xác thực được ghi thành giao dịch `FAILED`. Gửi lại cùng `txnId` không phải lỗi mà trả đúng kết quả cũ (idempotent). Sổ cái không phản hồi (mất mạng, quá số lần thử lại) là `LedgerUnavailableException` và hiện thành `SYSTEM_ERROR`, không crash.

## G2. Document transactions/{txnId} (mở rộng B4)
Một document cho một lần chuyển, thay cho hai dòng OUT/IN của domain (domain vẫn dựng lại hai dòng từ document, id `<txnId>-out` và `<txnId>-in`). Ngoài các trường B4 còn có: `actorUid` (người thực hiện, phải bằng `request.auth.uid`), `day` (ngày giờ VN của `createdAt`, Rules tự tính lại và so), `relatedAccount` (sổ tiết kiệm được tất toán hoặc khoản vay được trả nợ trong cùng giao dịch), `toBankName`, `note`, `descriptionIn`, `failure`. `participantUids` gồm người thực hiện và chủ hai tài khoản, dùng để Rules cho đọc; truy vấn lịch sử BẮT BUỘC có `participantUids array-contains uid` (Rules không phải bộ lọc), rồi lọc theo số tài khoản ở máy khách, nên không cần index tổng hợp.

`refCodes/{mã}` là sổ đăng ký mã tham chiếu (`MAV` + ngày + 6 chữ số suy từ băm của txnId, gặp trùng thì băm lại); chỉ create nên mỗi mã thuộc đúng một giao dịch và các giao dịch không tranh nhau một document bộ đếm. `orders/ord-<txnId>` được ghi cùng giao dịch thanh toán. `auditLogs/txn-<txnId>` (action `TRANSFER` hoặc `TRANSACTION`) được ghi trong cùng giao dịch.

Tài khoản đổi số dư luôn kèm `lastTxnId` trỏ tới giao dịch vừa tạo; đó là cách Rules nối "ghi vào account" với "document giao dịch" trong cùng batch.

## G3. Rules v2: ai được ghi gì (firestore.rules)
| Mối đe dọa | Điều khoản Rules | Kiểm bằng |
|---|---|---|
| T1 Sửa balance trực tiếp | `accounts` chỉ đổi số dư khi `lastTxnId` trỏ tới giao dịch MỚI tạo trong cùng batch (`txIsNew`: chưa tồn tại trước, tồn tại sau), người ghi là participant; chủ account chỉ sửa được hạn mức, cán bộ chỉ khóa/mở khóa | ledger.rules.test.mjs (ghi balance trần, thiếu hoặc sai lastTxnId, thiếu giao dịch) |
| Bảo toàn tiền | Ở `transactions`: nội bộ `ra = vào + phí` (get so với getAfter của hai tài khoản), liên ngân hàng/thanh toán `ra = số tiền + phí`, số dư sau khớp `fromBalanceAfter/toBalanceAfter`, số dư mới không âm | cộng thừa 1 đồng, trừ thiếu, lệch số tiền, số dư âm |
| T3 Phát lại | `transactions` chỉ create; txnId đã có thì mọi lần ghi lại bị từ chối; `refCodes` chỉ create | phát lại cùng txnId, mã tham chiếu trùng |
| T4 Double spend | Phía client do `runTransaction` (G5), Rules chặn số dư cũ vì phải khớp `get()` trước batch | test sổ cái hai thiết bị |
| T5 Hạn mức | Trong Rules: `amount <= perTxnLimit`, `dailyUsed` mới = (cùng ngày ? cũ : 0) + số tiền, không vượt `dailyLimit`, `dailyDate = day`, `day` tính từ `createdAt` và `createdAt` lệch `request.time` tối đa 30 phút | vượt hạn mức, không cộng dồn, khai ngày giả |
| Phí | Nội bộ bằng `policy.feeTable.internalFee`, liên ngân hàng theo bậc `externalTiers` | miễn phí, sai bậc |
| Nạp/rút | Cán bộ rút tại quầy (không tính hạn mức khách); **chủ tài khoản tự rút tiền mặt** (Khối 13B): giao dịch WITHDRAW `authMethod` OTP hoặc OTP_FACE, trừ đúng số tiền, số dư mới không âm, tính vào `perTxnLimit` và `dailyLimit` như chuyển khoản (cùng điều khoản T5); nạp vào tài khoản người khác chỉ cán bộ; khách nạp vào tài khoản mình tối đa 50 triệu mỗi lần | các biến thể nạp/rút, rút vượt số dư, vượt hạn mức, không tính vào hạn mức ngày, khai `authMethod` OFFICER, rút hộ tài khoản người khác |
| Lãi tiết kiệm | Sổ liên quan phải được tất toán trong cùng batch (`settled` false thành true, gốc về 0); tiền nhận từ gốc đến gốc + lãi tối đa theo `annualRate`, `termMonths` | lãi cao bất thường, nhận ít hơn gốc, không tất toán sổ |
| Mở sổ tiết kiệm (khách tự mở) | Sổ mới tạo cùng batch với giao dịch `SAVING_OPEN` trỏ đúng sổ (`relatedAccount`); gốc và `originalPrincipal` bằng số tiền bị trừ ở tài khoản thanh toán, tối thiểu 1.000.000, sổ thuộc chính khách, `termMonths` và `annualRate` khớp `interestRates`, `settled` false; kèm `accountDirectory` của sổ (loại SAVING). Ngày gửi và đáo hạn do app tính, Rules không kiểm lịch | sổ lớn hơn số tiền trừ, lãi suất hoặc kỳ hạn tự đặt, sổ đứng tên người khác, ghi đè sổ có sẵn, thiếu bản ghi danh bạ |
| Trả nợ | Dư nợ không tăng và giảm không quá số tiền trả; kỳ chỉ thành PAID kèm giao dịch LOAN_REPAYMENT mới tạo, PENDING thành OVERDUE tự do nhưng không đụng tiền | các biến thể khoản vay |
| T8 | `transactions`, `auditLogs`, `refCodes` chỉ create; audit dòng tiền phải đi cùng giao dịch có thật | update/delete bị từ chối |
| T14 | Thông báo: người khác chỉ create với type và field hợp lệ | rules.test.mjs |

Số lần gọi `get/getAfter/exists` của một lần chuyển nội bộ (7 document ghi) nằm trong giới hạn 20 của batch (Phần A đã dặn); kiểm chứng bằng chính batch thật trong emulator.

## G4. Cách kiểm thử
- `firebase/rules-test/fixtures/ledger-scenarios.json` do `RulesFixtureTest` (JUnit) sinh từ CHÍNH các lần ghi của sổ cái cho từng nghiệp vụ (19 kịch bản, gồm 3 kịch bản rút tiền của khách ở Khối 13B); JUnit so với file đã commit nên đổi sổ cái mà quên cập nhật fixture thì test đỏ (`UPDATE_RULES_FIXTURES=1 ./gradlew testDebugUnitTest --tests *RulesFixtureTest*`).
- `npm test` ở `firebase/rules-test` (Firestore Emulator, cần JDK 21): phát lại các nghiệp vụ hợp lệ (phải được chấp nhận) và các biến thể gian lận (phải bị từ chối), cùng các ca của Rules cơ bản (47 test ở Khối 13B).
- `FirestoreTransferLedgerTest` và `FirestoreLedgerUseCasesTest`: logic sổ cái trên Firestore giả mô phỏng tranh chấp (document đã đọc bị sửa thì chạy lại), ghi đè mù và đọc sau khi ghi (Firestore cấm).
- Chưa tự động hóa: đường đi qua Firestore SDK thật trên thiết bị (`FirestoreDocRunner`), xem TEST_CHECKLIST mục H.

## G5. Vì sao runTransaction bảo đảm số dư khi hai thiết bị cùng chuyển
SDK Firestore trên Android dùng điều khiển đồng thời lạc quan: `runTransaction` đọc các document (ghi nhận phiên bản của từng document trong "tập đọc"), chạy hàm cập nhật, rồi gửi các lệnh ghi kèm điều kiện "các document đã đọc chưa đổi kể từ lúc đọc". Máy chủ kiểm tra điều kiện đó và commit một cách nguyên tử; nếu bất kỳ document nào trong tập đọc đã bị giao dịch khác sửa thì commit bị từ chối (ABORTED) và SDK chạy LẠI CẢ HÀM (tối đa 5 lần) với dữ liệu mới.

Hệ quả cho tài khoản `A` có 5.000.000 ₫, thiết bị 1 và 2 cùng chuyển 4.000.000 ₫:
1. Cả hai đọc `A = 5.000.000` (phiên bản v1) và đều thấy đủ tiền.
2. Thiết bị 1 commit trước: `A = 1.000.000`, phiên bản v2.
3. Thiết bị 2 commit với điều kiện "A còn ở v1" nên bị từ chối, SDK chạy lại hàm: lần này đọc `A = 1.000.000`, kiểm tra `INSUFFICIENT_BALANCE`, ghi giao dịch FAILED. Số dư không bao giờ âm và không bị trừ hai lần.

Cùng cơ chế bảo vệ người nhận (hai người cùng gửi cho một tài khoản đều được cộng, không mất cập nhật vì mỗi lần đọc `B` lại là số mới) và tính idempotent: `transactions/{txnId}` nằm trong tập đọc (use case đọc nó đầu khối) nên hai lần gửi cùng txnId chạy song song thì một lần thấy document đã tồn tại và trả kết quả cũ. Khoản vay: document tài khoản vay nằm trong tập đọc và được ghi lại, nên hai thiết bị cùng trả một kỳ thì kỳ thứ hai chạy lại, thấy kỳ đã PAID và trả `INSTALLMENT_NOT_PAYABLE`.

Điều kiện để lập luận trên đúng, đã áp dụng trong code:
- Mọi lần đọc dùng `tx.get` trong giao dịch; ghi chỉ dồn xuống cuối, sau mọi lần đọc (Firestore cấm đọc sau ghi).
- Hàm chạy lại nhiều lần nên KHÔNG được có tác dụng phụ ngoài Firestore, trừ khi idempotent. Nhà cung cấp danh mục (trừ kho) được làm idempotent theo mã đơn; ghi audit log của một số use case (đổi hạn mức, mật khẩu...) đi qua kênh riêng nên có thể trùng một dòng khi chạy lại (BACKLOG).
- Truy vấn không chạy được trong giao dịch phía client. Lịch trả nợ đọc bằng truy vấn ngoài giao dịch; vì chạy lại cả hàm nên lần thử sau đọc bản mới, và tài khoản vay trong tập đọc là chốt chặn.
- Hết thời gian chờ ở máy khách (20 giây) không có nghĩa giao dịch thất bại: nó có thể được commit sau đó. Vì vậy `txnId` sinh một lần cho mỗi ý định của người dùng và dùng lại khi thử lại.

Giới hạn: một document bị tranh nhau liên tục (ví dụ tài khoản công ty nhận hàng trăm giao dịch mỗi giây) sẽ chậm vì chạy lại và có thể hết 5 lần thử; ở quy mô đồ án không xảy ra, và đó là lý do mã tham chiếu không dùng bộ đếm chung.

## G6. Giới hạn đã chấp nhận (ghi vào report)
Đây là các rủi ro tồn dư được chấp nhận có chủ đích ở Khối 10 vì dự án không có server (0 đồng, không Cloud Functions). Với mỗi mục, phần Rules vẫn chặn những gì kiểm chứng được từ dữ liệu.

| # | Giới hạn | Vì sao chấp nhận | Phần vẫn được Rules bảo vệ |
|---|---|---|---|
| 1 | **VNPay không có IPN (T13).** Kết quả nạp tiền chỉ được kiểm chữ ký HMAC ở client qua return URL trong WebView. Một APK bị sửa có thể bỏ qua bước này và tự "nạp" tiền. | IPN là callback từ máy chủ VNPay tới máy chủ của merchant; không có server thì không nhận được. Cổng chạy ở sandbox, tiền không thật. | Khách chỉ nạp được vào tài khoản của chính mình, tối đa 50 triệu mỗi lần, bắt buộc có document `transactions` DEPOSIT hợp lệ và audit log. |
| 2 | **`authMethod` do app tự khai (T12).** Rules không kiểm chứng được OTP, khuôn mặt hay vân tay đã thật sự diễn ra; người sửa APK có thể ghi `OTP_FACE` mà không xác thực. | Xác thực nằm trên thiết bị, bằng chứng không thể mang lên Firestore mà không có máy chủ ký. Rủi ro **Cao** đã ghi ở T12, giải quyết triệt để cần server. | Dù bỏ qua OTP/sinh trắc, kẻ gian không ghi được balance tùy ý, không vượt hạn mức, không bỏ phí, không phát lại giao dịch, không tạo tiền ngoài các đường được phép (deposit có trần, lãi có cận). |
| 3 | **Lãi tiết kiệm trong Rules là cận trên (BACKLOG #80).** Tiền nhận khi tất toán chỉ được kiểm nằm trong `[gốc, gốc + gốc x lãi x (kỳ hạn + 1 tháng) / 12]`, không tính lại đúng theo số ngày/365 của `InterestCalculator`. | Công thức theo ngày và lãi không kỳ hạn của tất toán sớm phức tạp trong ngôn ngữ Rules. | Không thể nhận ít hơn gốc, không nhận lãi vượt cận, sổ phải được tất toán và đóng trong cùng batch, chỉ làm được một lần (txnId cố định `settle-<số sổ>`). |
| 4 | **Audit log có thể trùng khi chạy lại (BACKLOG #78).** Audit của một số use case (đổi hạn mức, mật khẩu, PIN...) ghi qua `AuditLogRepository`, không nằm trong `runTransaction`; khi giao dịch bị chạy lại do tranh chấp thì có thể có hai dòng giống nhau. Audit của dòng tiền không bị ảnh hưởng vì nằm trong cùng giao dịch (id cố định `txn-<txnId>`). | Trùng dòng chỉ làm nhật ký dư một dòng, không mất dấu vết nào. | `auditLogs` chỉ create; không sửa hay xóa được dòng nào đã ghi. |
| 5 | **Không có hàng đợi offline cho giao dịch tiền.** `runTransaction` cần mạng; mất mạng thì giao dịch thất bại với `TransferFailure.UNAVAILABLE` (hiện thông báo lỗi hệ thống), không được xếp hàng để gửi sau. Hết thời gian chờ 20 giây ở máy khách không có nghĩa giao dịch chưa được ghi. | Hàng đợi ngoại tuyến cho tiền cần xử lý xung đột và xác nhận từ máy chủ. | Xem "Thử lại an toàn" bên dưới: gửi lại cùng `txnId` không bao giờ trừ tiền hai lần. |
| 6 | Thông báo cho người khác (T14), lịch sử giao dịch chưa phân trang, push khi app đóng không có. | Chi phí và quy mô đồ án. | Thông báo chỉ create với type và field hợp lệ; chỉ chủ nhân đọc. |
| 7 | **Khóa khách của cán bộ chặn ở Smart OTP, chưa chặn ở Rules (BACKLOG 100).** Khách bị khóa không đăng nhập và Smart OTP từ chối, nhưng Rules `accounts` chưa kiểm `users/{uid}.status`; APK sửa bỏ qua Smart OTP vẫn ghi được giao dịch hợp lệ về số liệu. | Thêm `get(users/uid)` vào luật trừ tiền làm đổi toàn bộ fixture Rules và tăng số lần đọc tài liệu của mỗi giao dịch. | Cùng các ràng buộc số dư, hạn mức, phí của Rules; cán bộ khóa/mở khóa phải ghi đúng một kiểu (mở khóa phải kèm `unlockedAt` bằng giờ máy chủ). |
| 8 | **Nạp ban đầu và giải ngân do cán bộ làm không qua Smart OTP của khách (`authMethod` `OFFICER`).** | Tiền VÀO tài khoản khách tại quầy; thao tác nghiệp vụ của cán bộ đã đăng nhập, `RoleGuard` + Rules `isOfficer()` và audit; khách không có mặt trong luồng. | Chỉ cán bộ ghi được; audit `OPEN_ACCOUNT`/`CREATE_LOAN`; Rules kiểm số dư sau. |
| 9 | **Ảnh CCCD nằm trong `kyc/{uid}` (khách đọc được ảnh của chính mình) và mỗi lần quét mặt tải cả document.** | Yêu cầu của đề (lưu ảnh lên hệ thống); ảnh được thu nhỏ (cạnh dài 1000 px, JPEG 70, khoảng 100 đến 150 KB mỗi mặt). Chỉ cán bộ ghi (`validKyc` giới hạn 350.000 ký tự mỗi ảnh). | Khách khác và người chưa đăng nhập không đọc được; khách không ghi được (BACKLOG 101). |

**Thử lại an toàn.** Khi kết quả là `UNAVAILABLE` (mất mạng, timeout) thì chưa biết giao dịch đã được ghi hay chưa, và không có dấu vết FAILED nào. Vì vậy nút "Thử lại" PHẢI gửi lại đúng `txnId` của lần trước: `RetryableTxnId` (dùng ở `TransferViewModel`, `UtilitiesViewModel`, `ProductActionViewModel`) chỉ giữ nguyên txnId khi lượt trước kết thúc bằng `UNAVAILABLE`; mọi kết quả khác (thành công, lỗi nghiệp vụ đã ghi FAILED, sai OTP quá số lần) thì lượt kế tiếp là giao dịch mới. Nhờ `transactions/{txnId}` nằm trong tập đọc của `runTransaction` (G5), nếu lần trước đã commit thì lần thử lại trả đúng kết quả cũ, nếu chưa thì chạy đúng một lần. Test: `RetryAfterUnavailableTest` (timeout sau commit và mất mạng trước commit) và `RetryableTxnIdTest`.

## H. Smart OTP thật, thiết bị và khóa tài khoản (Khối 11, Rules v3)
Mọi mục dưới đây chạy ở client vì không có server; phần Rules kiểm chứng được nằm ở cột cuối.

**H1. Smart OTP.** Khi kích hoạt app sinh secret 20 byte (SecureRandom), bọc AES-GCM bằng khóa trong Android Keystore (`KeystoreSecretVault`) và lưu bản bọc cục bộ; secret không lên Firestore, không vào log. PIN 6 số phải qua `PinPolicy` (không toàn số giống nhau, không dãy tăng/giảm kể cả vòng 9 về 0), lưu dạng `pbkdf2-sha256$lặp$salt$hash`. Mở khóa bằng PIN hoặc bằng vân tay: vân tay dùng một khóa Keystore thứ hai (`setUserAuthenticationRequired(true)`, `setInvalidatedByBiometricEnrollment(true)`, BIOMETRIC_STRONG) bọc lại secret; đổi vân tay thì khóa vô hiệu và phải mở bằng PIN rồi bật lại. Mã TOTP theo RFC 6238 (SHA-1, 6 chữ số, 30 giây), kiểm cửa sổ ±1 bước. Màn Quản lý Smart OTP phải mở khóa mới hiện mã, rời màn là khóa lại. Mã cố định 123456 chỉ tồn tại ở bản debug sau công tắc "cho phép OTP cố định" (mặc định tắt) để máy ảo chưa có vân tay vẫn chạy được.

**H2. Khóa tạm và khóa tài khoản.** `LockoutPolicy` (thuần Java, có test): cứ `otpMaxAttempts` lần sai thì khóa `lockMinutes` phút (`policy/main`, mặc định mô phỏng 5 lần/15 phút); 3 lần khóa tạm liên tiếp thì khóa tài khoản: `users.status=LOCKED`, audit `LOCK_CUSTOMER`. Khách LOCKED không đăng nhập được, không giao dịch được. Officer mở khóa ở màn Sửa thông tin khách (`UnlockCustomerUseCase`: lý do bắt buộc, status về ACTIVE, đặt lại `failedAuthCount` và `lockedUntil`, audit `UNLOCK_CUSTOMER`, `SECURITY_ALERT`). Khi đọc được, bộ đếm trên server là nguồn sự thật nên mở khóa có hiệu lực trên máy khách ở lần kiểm kế tiếp; mất mạng thì dùng bộ đếm cục bộ.

**H3. Thiết bị mới.** Đăng nhập trên thiết bị chưa trusted: bắt tạo lại PIN Smart OTP (không còn màn xác thực vân tay lúc đăng nhập, đã bỏ 09/11/2026; bản Smart OTP cũ trên máy bị ghi đè khi tạo PIN mới). Chỉ sau khi PIN tạo xong thiết bị mới được ghi `trusted=true`, `smartOtpActivated=true`, kèm audit `TRUST_DEVICE` và `SECURITY_ALERT` cho khách. Xóa thiết bị (màn Thiết bị) xóa document nên thiết bị đó là thiết bị lạ ở lần đăng nhập sau; Officer đổi SĐT của khách thì `revokeAllTrust` đặt `trusted=false` mọi thiết bị.

**H4. Phiên và màn hình.** Đăng nhập sinh trắc (`LoginGate`): khối nhỏ mã hóa bằng khóa Keystore gắn sinh trắc, mở app sau khi tắt hẳn chỉ được vào khi BiometricPrompt gắn CryptoObject giải mã đúng khối đó; hủy hoặc thất bại thì `signOutLocal` (token Firebase bị hủy trên máy); tắt công tắc xóa khóa và lần đăng xuất kế tiếp xóa token. Token Firebase do SDK giữ nên đây là cổng chặn mở lại phiên, không phải mã hóa token. `AppLock` tự khóa sau 2 phút ở nền (ẩn nội dung, FLAG_SECURE, mở lại bằng PIN hoặc vân tay; người không có Smart OTP bị đăng xuất). FLAG_SECURE bật ở mọi màn Smart OTP, PIN, thiết bị mới, đổi mật khẩu.

**H5. Rules v3 (firestore.rules).**

| Đối tượng | Được phép | Bị chặn |
|---|---|---|
| `users/{uid}` (chủ tài khoản) | `failedAuthCount` đổi thành 0 hoặc đúng cũ + 1; `lockedUntil` là null hoặc trong 24 giờ tới; `status` ACTIVE sang LOCKED | Nhảy số, số âm hoặc thập phân, tự mở khóa, kèm field lạ |
| `users/{uid}` (Officer) | `status` ACTIVE hoặc LOCKED, `failedAuthCount` về 0, `lockedUntil` về null; hoặc phone, email, address | Đổi status sang giá trị khác, đặt `lockedUntil` tương lai, đổi cùng lúc field khác |
| `users/{uid}/devices/{id}` | Chủ tài khoản tạo và cập nhật đúng field (`deviceModel`, `registeredAt`, `lastActiveAt`, `trusted`, `smartOtpActivated`) và xóa; Officer đọc và chỉ đặt `trusted=false` | Field lạ, kiểu sai, người khác đọc hoặc ghi, Officer bật `trusted` hay xóa |
| `auditLogs` | thêm `ACTIVATE_SMART_OTP`, `TRUST_DEVICE`, `LOCK_CUSTOMER`, `UNLOCK_CUSTOMER` (chỉ Officer) | Khách ghi `UNLOCK_CUSTOMER` |

Giới hạn còn lại (ghi vào report): (1) **T6 mức trung bình**: Rules không biết "về 0" là hợp lệ sau PIN đúng hay do kẻ sửa APK, nên bộ đếm trên server vẫn bị xóa được; lớp chống chính là PBKDF2 + Keystore + khóa tạm cục bộ. (2) `trusted=true` do khách tự khai (T10, T12). (3) TOTP do app sinh và tự kiểm, không có máy chủ độc lập (BACKLOG #84). (4) Khuôn mặt (eKYC) vẫn mô phỏng (BACKLOG #83). Test: `firebase/rules-test/rules.test.mjs` (8 ca Rules v3), JUnit `LockoutPolicyTest`, `PinPolicyAndHasherTest`, `TotpTest`, `SmartOtpManagerTest`, `UnlockCustomerUseCaseTest`, `DeviceIdTest`.

### H.v3.1. Khóa PIN: một ngưỡng, bộ đếm cục bộ là nguồn quyết định, mở khóa bằng users.unlockedAt
- **Một ngưỡng:** bộ đếm sai cộng dồn theo `policy.otpMaxAttempts` (mặc định 5, hợp lệ 1 đến 10; ngoài khoảng thì dùng 5), vượt ngưỡng thì khóa `lockMinutes` (mặc định 15, hợp lệ 1 đến 1440). Không còn giới hạn 3 lần mỗi lượt. Lần sai chạm ngưỡng làm giao dịch bị hủy (`OTP_ATTEMPTS_EXCEEDED`); vào lại bước OTP khi đang khóa thì màn hiện đếm ngược và bàn phím bị vô hiệu.
- **Nguồn quyết định chặn** là `failedAuthCount` và `lockedUntil` lưu cục bộ (`PrefsSecretStore`, bọc Keystore, sống qua tắt app). Server không bao giờ hạ bộ đếm hay xóa khóa cục bộ (chỉ được nâng lên), trừ hai trường hợp: (a) `lockedUntil` cục bộ đã quá hạn và không còn gì chưa đồng bộ; (b) cán bộ mở khóa thật: `users.unlockedAt` lớn hơn lần sai gần nhất của máy và lớn hơn mốc máy đã áp dụng.
- **Đồng bộ lên server:** mỗi thay đổi đặt cờ `dirty` bền vững (cùng bản ghi `locksync` trong `PrefsSecretStore`); cờ chỉ tắt khi server đã nhận đúng. Vì Rules chỉ cho `failedAuthCount` tăng đúng 1 mỗi lần, `FirestoreAuthLockRepository` phát lại từng bước +1 (lần cuối kèm `lockedUntil`) và chạy lại ở lần nhập PIN kế tiếp hoặc sau đăng nhập (`syncLockState`).
- **Rules v3.1:** thêm `users.unlockedAt` (timestamp). Chỉ cán bộ ghi được và phải bằng `request.time` (`serverTimestamp()`); chuyển `LOCKED` sang `ACTIVE` bắt buộc kèm `unlockedAt`. Chủ tài khoản không ghi được field này.
- **Giới hạn còn lại:** kẻ sửa APK hoặc xóa dữ liệu app vẫn đặt lại được bộ đếm cục bộ (T6); khi đó dữ liệu server chỉ nâng bộ đếm lên nếu đã đồng bộ được.

## I. Khối 13B: khách tự sửa email, địa chỉ và rút tiền (Rules v3.2)

**I1. Khách tự sửa thông tin.** Quyết định "khách chỉ đọc" của Khối 8b được thay: khách tự sửa được đúng `email` và `address` của mình; SĐT, họ tên, CCCD, ngày sinh, `role`, `status` vẫn đóng.
- Luồng: Thông tin cá nhân, Chỉnh sửa, form (email đúng định dạng, địa chỉ không rỗng và tối đa 200 ký tự), Smart OTP (không quét mặt), `SelfEditProfileUseCase`. Sai OTP quá số lần thì không đổi gì. Thành công thì gửi thông báo `SECURITY_ALERT` "Thông tin cá nhân đã thay đổi" (cảnh báo nếu không phải khách làm).
- Rules `users/{uid}`: `isOwner` và `changedKeys().hasOnly(['email','address'])` và kiểu/độ dài/định dạng hợp lệ và `existsAfter` auditLogs/`selfedit-<uid>-<hash>` có `action` = `CUSTOMER_SELF_EDIT`. Rules `auditLogs`: `CUSTOMER_SELF_EDIT` chỉ khách ghi, `targetId` là chính mình, before/after chỉ có `email` và `address`, `before` khớp hồ sơ hiện tại (`get`), `after` khớp hồ sơ sau batch (`getAfter`), id đúng công thức hash. `hashing.sha256(...).toHexString()` của Rules trả chữ HOA nên phía Java (`SelfEditProfileUseCase.auditId`) cũng ghi chữ HOA.
- Ghi bằng MỘT batch (`FirebaseCustomerRepository.updateOwnContact`: update users + create auditLogs) để hai bên đối chiếu được nhau.
- **Giới hạn đã biết:** vì id audit tính từ cặp (trước, sau) và `auditLogs` chỉ create, cùng một cặp (trước, sau) không ghi được lần hai (đổi A sang B, về lại A, rồi lại A sang B thì lần cuối bị Rules từ chối và app báo lỗi, hồ sơ không đổi). Rules không có nonce nào khác để dùng vì `hasOnly(['email','address'])` cấm thêm field vào `users`. Cách khắc phục nếu cần: thêm bộ đếm (`users/{uid}/selfEdits` hoặc số lần sửa) vào id audit (xem BACKLOG).
- Test: `rules.test.mjs` (4 ca "Khối 13B tự sửa": cho phép email/address kèm audit; thiếu hoặc sai audit; từng trường bị cấm phone, fullName, nationalId, dateOfBirth, role, status, cif, kycStatus; dữ liệu sai, người khác, cán bộ), JUnit `SelfEditProfileUseCaseTest`.

**I2. Rút tiền của khách (mô phỏng ATM hoặc quầy).**
- Luồng: Chi tiết tài khoản, ô Rút tiền, form (tài khoản thanh toán, số tiền, ghi chú), quét mặt khi `BiometricRule` yêu cầu (trên `biometricPerTxn`, vượt `biometricDaily` trong ngày, thiết bị mới), Smart OTP, `WithdrawUseCase`, `TransactionService.withdrawAsCustomer` (nguyên tử, idempotent theo `txnId`, mã tham chiếu), màn thành công hoặc thất bại. Giao dịch `WITHDRAW` có `authMethod` OTP hoặc OTP_FACE, không phí, tính vào `dailyUsed`; ghi thông báo `PAYMENT_SENT` và audit `TRANSACTION` cùng giao dịch.
- Chỉ checking rút được: tiết kiệm và khoản vay bị chặn ở UI và ở use case (`ACCOUNT_NOT_WITHDRAWABLE`); Rules `isDebit` đã chỉ cho trừ tiền tài khoản `CHECKING` đang `ACTIVE`.
- Lỗi có thông báo tiếng Việt: không đủ số dư, vượt hạn mức mỗi giao dịch, vượt hạn mức ngày, tài khoản bị khóa, sai OTP quá số lần, hết lượt quét mặt. Mọi thất bại có tài khoản hợp lệ để lại giao dịch FAILED kèm lý do, tiền không bị trừ.
- Rules: `isDebit` cho khách sở hữu trừ tiền với `WITHDRAW` theo cùng điều khoản như chuyển khoản (`perTxnLimit`, `dailyUsed` cộng dồn trong ngày, `dailyLimit`, `balance >= 0`); `withdrawOk` cho cán bộ hoặc chủ tài khoản có `authMethod` OTP/OTP_FACE. Nhánh cán bộ giữ nguyên (chỉ đổi `balance`, `lastTxnId`).
- **Giới hạn đã chấp nhận:** Rules không kiểm chứng được OTP hay quét mặt đã diễn ra (T12), nên APK bị sửa có thể rút trên ngưỡng sinh trắc mà không quét mặt; hạn mức mỗi giao dịch, hạn mức ngày và số dư vẫn bị Rules chặn.
- Test: `ledger.rules.test.mjs` (3 nghiệp vụ hợp lệ từ `RulesFixtureTest`: `withdrawByCustomer`, `withdrawByCustomerWithFace`, `failedWithdrawByCustomer`, và các biến thể gian lận: vượt số dư, trừ thiếu, vượt hạn mức giao dịch và ngày, không tính hạn mức ngày, khai OFFICER, không có giao dịch, rút hộ, đổi loại giao dịch), JUnit `WithdrawUseCaseTest`, `WithdrawViewModelTest`.
