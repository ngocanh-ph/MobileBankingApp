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
| T6 | Brute force OTP/PIN | Thử mã liên tục | Đếm số lần sai trong Keystore-backed storage và trong users/{uid}; khóa tạm; TOTP chỉ chấp nhận cửa sổ +-1 bước | Trung bình (không có rate limit server) |
| T7 | Mất điện thoại | Kẻ trộm mở app | Smart OTP khóa bằng PIN/vân tay; auto-logout khi rảnh; thiết bị mới bắt buộc sinh trắc và kích hoạt lại Smart OTP; Officer khóa tài khoản được | Thấp |
| T8 | Officer lạm quyền | Sửa dữ liệu khách không để lại dấu vết | auditLogs chỉ cho create, không update/delete; Officer không được ghi balance trực tiếp | Thấp |
| T9 | Lộ ảnh/vector khuôn mặt | Đọc kyc của người khác | Collection kyc riêng, chỉ chủ tài khoản và Officer đọc; không lưu ở nơi khác | Trung bình (vector nằm ở client khi verify) |
| T10 | Lộ khóa trong APK | Giải nén APK lấy key | Key trong local.properties, không commit; chỉ dùng khóa free/sandbox; Smart OTP secret chỉ trong Keystore, không lên Firestore | Chấp nhận (khóa sandbox) |
| T11 | Lộ màn hình | Chụp/ghi màn hình số dư, OTP | FLAG_SECURE ở màn hình nhạy cảm | Thấp |
| T12 | APK bị sửa để bỏ qua OTP/sinh trắc | Kẻ có kỹ năng chỉnh app | Rules vẫn chặn những gì kiểm chứng được từ dữ liệu (T1, T3, T5). Không chặn được việc giả mạo trường authMethod | **Cao, ghi vào report** (cần server để giải quyết) |
| T13 | Giả mạo phiên VNPay | Sửa kết quả trả về | Kiểm tra chữ ký HMAC của kết quả; không cộng tiền nếu chữ ký sai | Trung bình (không có IPN) |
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

Subcollection users/{uid}/devices/{deviceId}: deviceModel, registeredAt, trusted (bool), smartOtpActivated (bool).

Subcollection users/{uid}/beneficiaries/{id} (danh bạ người nhận, bắt buộc): bankCode, accountNumber, name (tên chủ tài khoản đã xác minh lúc lưu), alias (tên gợi nhớ), createdAt.

Subcollection users/{uid}/notifications/{id} (thông báo, bắt buộc): type, title, body, deepLink (đích điều hướng trong app), read (bool), createdAt.
- type gồm: TRANSFER_RECEIVED, TRANSFER_SENT, PAYMENT_SENT (thanh toán tiện ích: hóa đơn, nạp điện thoại, mua vé/hàng), DEPOSIT_RECEIVED (tiền vào từ nạp ban đầu, giải ngân hoặc cổng thanh toán, không phải chuyển khoản), ACCOUNT_LOCKED, RATE_CHANGED, LOAN_DUE_SOON, LOAN_OVERDUE, KYC_ENROLLED, SECURITY_ALERT, SAVING_MATURED.
- Ai ghi: TransactionService ghi thông báo cho người nhận trong cùng batch với giao dịch; Officer ghi khi khóa tài khoản hoặc đổi lãi suất; app tự sinh (ở máy người dùng) cho LOAN_DUE_SOON, LOAN_OVERDUE, SAVING_MATURED khi mở app.
- Rules: chỉ chủ nhân đọc; chủ nhân chỉ được sửa trường read; người khác chỉ được create và chỉ với type, field hợp lệ.
## B2. kyc/{uid}
faceImageB64 (ảnh đã nén, khoảng 50 đến 100 KB), embedding (array number), modelVersion, enrolledBy (uid Officer), enrolledAt.
Tách riêng để Rules chặt hơn và không kéo ảnh theo mỗi lần đọc users.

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
| type | string | TRANSFER_INTERNAL, TRANSFER_EXTERNAL, DEPOSIT, WITHDRAW, BILL_PAYMENT, TOPUP, CHECKOUT, LOAN_REPAYMENT, INTEREST_CREDIT |
| fromAccount, toAccount | string | null nếu một phía ngoài hệ thống (nạp từ VNPay, rút tại quầy) |
| toBankCode, toAccountNumber, toName | string | Chỉ dùng cho liên ngân hàng |
| accountIds | array string | Gồm các account liên quan, phục vụ truy vấn lịch sử (array-contains) |
| participantUids | array string | Để Rules cho phép đọc |
| amount, fee | number | |
| fromBalanceAfter, toBalanceAfter | number | Dùng cho sao kê |
| status | string | PENDING, SUCCESS, FAILED, REVERSED |
| refCode | string | Mã tham chiếu hiển thị cho người dùng |
| description | string | |
| authMethod | string | OTP, OTP_FACE, OTP_FINGERPRINT |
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
5. Dữ liệu cá nhân (họ tên, CCCD, ngày sinh, SĐT, email, địa chỉ) chỉ Officer sửa (đề bài), mỗi lần sửa ghi audit `EDIT_CUSTOMER` (actor là Officer, target là khách, before/after chỉ gồm các trường đổi, lý do bắt buộc nằm ở after.reason). Khách chỉ đọc. Chỉnh lãi suất ghi `UPDATE_INTEREST_RATE` cho mỗi kỳ hạn đổi và tạo thông báo `RATE_CHANGED` cho khách có sổ tiết kiệm.
6. Phạm vi mock của Khối 8b (rủi ro tồn dư, sẽ làm cùng Firebase Auth): đăng nhập sinh trắc học mới ở mức mock (BiometricPrompt thật nhưng phiên mở lại dựa vào thiết bị tin cậy, chưa có token phiên thật; token thật là refresh token Firebase Auth khóa Keystore gắn sinh trắc). Mật khẩu, danh sách thiết bị đăng nhập và cờ `mustChangePassword` đang giữ trong bộ nhớ, mất khi tắt app. Lịch sử 3 mật khẩu gần nhất chưa có, hiện chỉ yêu cầu khác mật khẩu hiện tại. Hủy kích hoạt Smart OTP đăng xuất người dùng và lần đăng nhập sau phải tạo PIN mới.
7. Quyết định triển khai Firebase ở Khối 9 (25/10/2026):
   - Đăng nhập bằng Firebase Auth Email/Password với email giả `<sđt>@mavbank.app` (cán bộ: `<tên đăng nhập>@mavbank.app`). Cờ `mustChangePassword` nằm ở `users/{uid}`; khách chỉ bỏ được cờ này (Rules). Cán bộ tạo khách bằng FirebaseApp phụ rồi ghi `users` và `kyc` cùng một batch; mở tài khoản ghi `accounts` và `accountDirectory` cùng một batch (account mới phải có số dư 0).
   - Lệch nhẹ so với Phần B: `users` có thêm `cif` và `mustChangePassword`; `accounts` có thêm `name`, SAVING có thêm `originalPrincipal`, MORTGAGE dùng `outstanding` làm dư nợ và `loanStatus` làm trạng thái con; ngày (`startDate`, `maturityDate`, `nextDueDate`, `dueDate`) lưu chuỗi `yyyy-MM-dd`; `accountDirectory` chứa cả bản ghi ngân hàng khác (danh bạ Napas mô phỏng, `bankCode` khác MAV) do seed nạp; `kyc/{uid}` hiện chỉ là bản giữ chỗ (`modelVersion: "mock"`).
   - Đăng xuất chỉ xóa phiên trong app; token Firebase Auth được giữ lại khi khách đã bật đăng nhập sinh trắc học (để mở lại phiên), ngược lại đăng xuất hẳn.
   - Bootstrap (T2): Firestore ở test mode lúc nạp dữ liệu mẫu (user cán bộ đầu tiên không tạo được từ client), sau đó dán `firestore.rules`. Rules được kiểm bằng Emulator ở `firebase/rules-test`.
   - Phần tiền (sổ cái, transactions, thông báo người nhận) chưa lên Firestore, xem BACKLOG mục 68.

