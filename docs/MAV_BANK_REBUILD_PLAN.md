# MAV Bank — Kế hoạch rebuild source

> Trạng thái: kế hoạch kiến trúc trước khi viết source mới.  
> Phạm vi: Android Mobile Banking MAV Bank, bám Figma V3 và các quy tắc nghiệp vụ đã chốt trong chat.  
> Không dùng cấu trúc source hiện tại làm khuôn. Source cũ chỉ là tài liệu để đối chiếu và chọn phần có thể tái sử dụng sau khi được kiểm chứng.

## 0. Cơ sở khảo sát

Kế hoạch này được lập sau khi đối chiếu ba nguồn tại ngày 04/11/2026:

- Figma `MAV Bank UI` (`JHXA8omuGZISghmzykQA1J`): một page với 9 section cấp cao. Các section gồm `00 Design System`, `V3 · 00 Components`, đăng nhập, customer/tài khoản, giao dịch/xác thực, tiện ích, bản đồ/chatbot, officer và bảo mật/khuôn mặt/Smart OTP.
- Navigation hiện tại: một XML graph lớn bắt đầu từ `SplashFragment`, chứa các nested graph cho officer, customer tabs, transfer, utilities, savings, loan và withdraw.
- Source hiện tại: một Gradle module `:app`, phần lớn là Java + XML + Fragment/ViewModel; domain, data, platform adapter, UI và test utility đang cùng nằm trong module. DI đang dựa vào `ServiceLocator`; Firebase, CameraX, ML Kit, TensorFlow Lite, QR, bản đồ và routing được gọi từ cùng ranh giới build.

### 0.1 Inventory Figma → phạm vi rebuild

| Figma section | Màn/biến thể chính đã đọc | Đích trong `:feature` |
|---|---|---|
| 01 Đăng nhập | Splash, đăng nhập đã nhớ, đăng nhập lần đầu | `shared/session`, `customer/auth`, role entry tại `:app` |
| 02 Customer · Tài khoản | Home, danh sách theo 3 loại, chi tiết thanh toán/tiết kiệm/vay, lịch sử, hồ sơ, avatar, đổi mật khẩu, logout dialog | `customer/home`, `accounts`, `savings`, `loans`, `history`, `profile`, `security` |
| 03 Giao dịch · Xác thực | Nhận VietQR, rút tiết kiệm, chọn tài khoản nhận, chuyển tiền thường/QR, bank picker, recipient picker, review, face, Smart OTP, success/failure | `customer/receive`, `transfer`, `savings`; auth dùng `shared/transactionauth` |
| 04 Tiện ích | Hóa đơn, top-up, máy bay một/khứ hồi, phim/rạp/suất/ghế, khách sạn, đơn hàng, checkout | `customer/utilities` |
| 05 Bản đồ & Chatbot | Chi nhánh gần nhất, chỉ đường đi bộ, trợ lý AI | `customer/branches`, `customer/chatbot` |
| 06 Officer | Dashboard, tạo khách, CCCD, mở tài khoản, mortgage, lookup/edit, lãi suất, giao dịch tại quầy, hồ sơ, hỗ trợ sinh trắc, quét tại quầy, gửi yêu cầu | `officer/dashboard`, `onboarding`, `customers`, `accountopening`, `mortgages`, `countertransactions`, `profile`, `biometrics` |
| 07 Bảo mật · Face · OTP | Cài đặt xác thực/đăng nhập, trạng thái face, xin quyền/chờ/quét/thành công, quên PIN, trạng thái OTP, đặt PIN, sửa email/địa chỉ | `customer/security`, `profile`; flow dùng `shared/transactionauth` |
| 00 Design System/Components | Foundations, icons, component A/B/C, Header V3, Bottom Nav V3, avatar | `:core:ui` |

Canvas có nhiều frame trạng thái và biến thể hơn số màn nghiệp vụ độc lập. Khi triển khai, các frame như “sai mã”, “khớp/không khớp”, “thành công/thất bại” ưu tiên biểu diễn bằng `UiState` hoặc reusable result screen, không mặc định tạo route riêng.

### 0.2 Những gì giữ và những gì không bê nguyên từ source cũ

| Nhóm hiện có | Quyết định rebuild |
|---|---|
| Pure Java rules/model và test như `Money`, fee/limit, loan scheduler, TOTP, VietQR parser | Port sang Kotlin, giữ test vector; chỉ giữ hành vi sau khi test characterization chạy xanh |
| Repository/use case interface | Chuẩn hóa lại contract về `suspend`/`Flow`, đưa interface vào `:domain`, implementation vào `:data` hoặc `:platform` |
| Fragment, Adapter, custom View, XML layout, XML navigation | Dùng làm behavioral/UI reference; viết lại bằng Compose và type-safe routes, không chuyển từng dòng |
| `ServiceLocator`, ViewModel factory thủ công | Loại bỏ sau khi Hilt graph thay thế và test wiring đã có |
| Firebase DTO/mapper/rules, CameraX/ML Kit/TFLite, QR, map/routing | Giữ thuật toán hoặc adapter đã chứng minh được; đặt sau port interface, không để type Android/Firebase lọt vào domain |
| Mock repositories/test fixtures | Chuyển dần vào `:core:testing` hoặc demo source set; fake theo feature nằm trong test source của feature |

## 1. Mục tiêu rebuild

Xây lại ứng dụng Android theo Kotlin, Jetpack Compose, MVVM, Coroutines/Flow và Hilt. App có hai role `CUSTOMER` và `OFFICER`; navigation, dữ liệu và quyền phải tách rõ theo role.

Kết quả cuối cần đạt:

- Navigation khớp Figma V3, bao gồm customer, officer, bảo mật, khuôn mặt, Smart OTP, chuyển/nhận tiền, tiết kiệm, khoản vay, tiện ích, chatbot và bản đồ.
- Quy tắc nghiệp vụ dưới đây là nguồn quyết định khi Figma và source cũ mâu thuẫn.
- Toàn bộ business logic chạy qua domain use case; UI không gọi Firebase hoặc Android platform API trực tiếp.
- Firebase production và dữ liệu demo là hai build flavor riêng; không có cờ runtime đổi qua mock.
- Chỉ xóa source/resource cũ sau khi chứng minh không còn được gọi và không còn cần cho đối chiếu.

## 2. Quy tắc nghiệp vụ bắt buộc

### Role và quyền

- `CUSTOMER`: dùng tài khoản của mình, chuyển/nhận tiền, quản lý tiết kiệm/khoản vay, dùng tiện ích, tự đăng ký khuôn mặt sau khi đủ điều kiện.
- `OFFICER`: quản lý khách hàng, xác minh CCCD/eKYC, mở tài khoản, tạo khoản vay, quản lý lãi suất, hỗ trợ tại quầy và hỗ trợ sinh trắc học.
- Officer chỉ xem **trạng thái** sinh trắc học; không có API, DTO hay màn hình để đọc/tải ảnh, URI ảnh hoặc embedding khuôn mặt của khách.

### Định danh và khuôn mặt

Định danh CCCD/eKYC và khuôn mặt là hai trạng thái riêng:

- Mở tài khoản yêu cầu CCCD/eKYC hợp lệ.
- Đăng ký khuôn mặt không bắt buộc khi mở tài khoản.
- Khuôn mặt cần cho giao dịch giá trị cao hoặc thiết bị mới.
- Luồng trạng thái khuôn mặt: `NOT_ENROLLED → PENDING → ENROLLED → RE_ENROLL_REQUIRED`.
- Khách tự quét khuôn mặt trên điện thoại là mặc định.
- Officer có thể quét tại quầy hoặc mở quyền/gửi yêu cầu để khách tự đăng ký.
- Sau khi officer mở quyền, customer phải có màn **“Đang chờ bạn đăng ký khuôn mặt”** với nút bắt đầu quét và nút để sau.

### Giao dịch và xác thực

```text
Giao dịch thường:
Kiểm tra thông tin → Smart OTP → Hoàn tất

Giá trị cao hoặc thiết bị mới:
Kiểm tra thông tin → Khuôn mặt → Smart OTP → Hoàn tất
```

- Smart OTP luôn là bước sau cùng trước khi gửi lệnh giao dịch.
- Smart OTP hiển thị dạng modal/bottom sheet, chặn tương tác nền và không giữ route xác thực cũ phía sau.
- Mỗi lệnh có `TransactionId`/idempotency key. Thay đổi người nhận, nguồn tiền, số tiền hoặc phí phải tạo lại bản xác nhận và xác thực lại.
- Chính sách ngưỡng giao dịch lớn nằm một nơi trong domain policy; UI không tự giữ ngưỡng.

### Tiền và sản phẩm

- Khách có thể có nhiều tài khoản thanh toán, một hoặc nhiều sổ tiết kiệm, khoản vay thế chấp.
- Chuyển tiền hỗ trợ cùng MAV Bank và liên ngân hàng.
- “Nhận tiền” là số tài khoản/VietQR cá nhân của tài khoản đã chọn.
- “Rút tiền” trong customer app là chuyển từ **tiết kiệm về tài khoản thanh toán nhận**, không phải rút ATM/tiền mặt.
- Luồng rút tiết kiệm chọn tài khoản nhận và không đi vào xác nhận chuyển tiền thông thường.
- VNPay chỉ có trong QR/VNPAY-QR; không có “Cổng VNPay” để tự nạp tiền.

## 3. Quyết định xử lý Figma và source cũ

Khi có mâu thuẫn, ưu tiên theo thứ tự:

1. Quy tắc nghiệp vụ đã chốt trong kế hoạch này.
2. Figma V3 và prototype, sau khi loại các lỗi đã biết.
3. Source hiện có, chỉ như bằng chứng về dữ liệu hoặc khả năng kỹ thuật.

Các lỗi Figma đã biết cần giữ khi code:

- Nút Chuyển tiền ở Home mở form chuyển tiền thủ công mới.
- Bản đồ tiện ích mở Chi nhánh gần nhất.
- Hồ sơ officer mở Hồ sơ officer.
- Giao dịch lớn: Xác nhận → Khuôn mặt → Smart OTP → Thành công.
- Smart OTP modal không để nền có route/nút cũ hoạt động.
- Rút tiết kiệm chọn tài khoản nhận.

Các điểm Figma cần được sửa ở code theo rule nghiệp vụ:

- Nội dung nói khuôn mặt thay Smart OTP cho giao dịch nhỏ: bỏ; OTP vẫn là bước bắt buộc.
- Prototype màn chờ đăng ký khuôn mặt đi thẳng đến thành công: sửa thành màn quét/đăng ký mặt.
- Lịch sử mẫu “Nạp tiền qua VNPay”: thay bằng giao dịch hợp lệ của hệ thống hoặc dữ liệu demo trung tính.

## 4. Kiến trúc Gradle đích: 10 module

```text
:app
:core:common
:core:model
:core:ui
:core:navigation
:core:testing
:domain
:data
:platform
:feature
```

Đây là modular monolith: một APK, boundary biên dịch thật. Không triển khai microservice trong Android app. Backend/Firebase được tổ chức theo bounded context để có thể tách service sau này nếu đề tài yêu cầu.

### 4.1 Dependency graph

```text
                         :app
                ┌─────────┼─────────┐
                │         │         │
            :feature   :data    :platform
                │         │         │
                ├─────────┴────┬────┘
                │             │
          :core:navigation  :domain
                │             │
          :core:ui      :core:model
                │             │
            :core:common ─────┘
```

Dependency rules:

- `:app` chỉ khởi động ứng dụng, lắp Hilt, chọn build flavor và xử lý root navigation.
- `:feature` phụ thuộc `:domain`, `:core:*`; không phụ thuộc `:data` hay `:platform`.
- `:domain` phụ thuộc duy nhất `:core:model` và `:core:common`.
- `:data` triển khai repository interface của `:domain`.
- `:platform` triển khai gateway interface của `:domain` cho CameraX, ML Kit, Keystore, QR, vị trí và sinh trắc thiết bị.
- `:core:*` không phụ thuộc feature, domain, data, platform hoặc app.
- Không có ngoại lệ bằng import trực tiếp, `ServiceLocator`, singleton global hay Context truyền ngược vào domain.

### 4.2 Trách nhiệm từng module

| Module | Chứa | Không chứa |
|---|---|---|
| `:app` | `MavApplication`, root Compose, Hilt entry point, root NavHost, flavor bootstrap | Business logic, Firebase repository, UI màn nghiệp vụ |
| `:core:common` | `AppResult`, lỗi chuẩn, coroutine dispatcher abstraction, clock abstraction | Model nghiệp vụ, Android framework |
| `:core:model` | `Money`, ID types, `Role`, `FaceEnrollmentStatus`, enum/type dùng xuyên module | Repository, use case, Firebase/Compose/DTO |
| `:core:ui` | Theme, token Figma, icon, button/input/card/bottom-sheet dùng lại | Logic feature hoặc navigation nghiệp vụ |
| `:core:navigation` | route type, `NavigationCommand`, cross-feature result contract | NavController, Compose destination implementation |
| `:core:testing` | test dispatcher, fake clock, fixture, test rule dùng chung | Test theo feature cụ thể |
| `:domain` | entity/domain model, repository/gateway interface, use case, policy | Firebase, LiveData, Context, Bitmap, Compose |
| `:data` | Firebase DTO/mapper/repository, mock data source, Firestore rules/schema support | UI state, ViewModel, navigation |
| `:platform` | implementations Android platform APIs | Business policy hoặc Firebase schema |
| `:feature` | screen, ViewModel, `UiState`, event/effect, feature graph | Firebase implementation, domain policy |

### 4.3 Cấu hình module và dependency được phép

| Module | Plugin chính | Dependency trực tiếp được phép |
|---|---|---|
| `:app` | Android application, Kotlin Android, Compose, Hilt, Google Services theo flavor | `:feature`, `:data`, `:platform`, `:core:navigation`, `:core:ui` |
| `:core:common` | Kotlin/JVM hoặc Android library chỉ khi thật sự cần Android | Kotlin stdlib, Coroutines core |
| `:core:model` | Kotlin/JVM | `:core:common` |
| `:core:ui` | Android library, Kotlin Android, Compose | `:core:model`, `:core:common`; Compose/Material |
| `:core:navigation` | Kotlin/JVM hoặc Android library nếu dùng Navigation Compose type-safe route | `:core:model`, `:core:common` |
| `:core:testing` | Kotlin/JVM/Android test fixtures | `:core:model`, `:core:common`, test libraries |
| `:domain` | Kotlin/JVM | `:core:model`, `:core:common` |
| `:data` | Android library, Kotlin Android, Hilt | `:domain`, `:core:model`, `:core:common`, Firebase/network/storage |
| `:platform` | Android library, Kotlin Android, Hilt | `:domain`, `:core:model`, `:core:common`, Android/CameraX/ML Kit/TFLite/location |
| `:feature` | Android library, Kotlin Android, Compose, Hilt | `:domain`, `:core:ui`, `:core:navigation`, `:core:model`, `:core:common` |

CI phải có dependency check để chặn `feature → data/platform`, `domain → Android/Firebase/Compose` và mọi `core → feature/domain/data/platform/app`. Implementation dependency chỉ được lắp tại Hilt modules trong `:app`, `:data` và `:platform`.

## 5. Cây thư mục chính

```text
feature/src/main/kotlin/com/mavbank/feature/
├── customer/
│   ├── auth/
│   ├── home/
│   ├── accounts/
│   ├── transfer/
│   ├── receive/
│   ├── savings/
│   ├── loans/
│   ├── security/
│   ├── profile/
│   ├── history/
│   ├── utilities/
│   ├── branches/
│   └── chatbot/
├── officer/
│   ├── dashboard/
│   ├── profile/
│   ├── customers/
│   ├── onboarding/
│   ├── accountopening/
│   ├── mortgages/
│   ├── biometrics/
│   ├── interestrates/
│   └── countertransactions/
└── shared/
    ├── transactionauth/
    ├── session/
    └── featurecomponents/

domain/src/main/kotlin/com/mavbank/domain/
├── identity/
├── biometric/
├── accounts/
├── transfer/
├── receive/
├── savings/
├── loans/
├── transactions/
├── utilities/
├── branches/
├── chatbot/
└── officer/
```

`customer/` và `officer/` dùng chung Gradle module cho đơn giản, nhưng không được import Screen, ViewModel hoặc UI state của nhau. Chia thành hai module Gradle riêng chỉ khi build time, ownership hoặc phạm vi source cho thấy cần thiết.

## 6. Quy ước code trong feature

Ví dụ `feature/customer/transfer/`:

```text
transfer/
├── TransferGraph.kt
├── TransferScreen.kt
├── TransferViewModel.kt
├── TransferContract.kt
├── TransferConfirmationScreen.kt
├── BankPickerSheet.kt
└── components/
    └── RecipientCard.kt
```

- `*Screen`: render state, không gọi repository.
- `*ViewModel`: nhận event, gọi use case, phát state/effect qua StateFlow/SharedFlow.
- `*Contract`: `UiState`, `UiEvent`, `UiEffect`; không dùng state mutable rải rác.
- `*Graph`: map route sang màn; không chứa logic nghiệp vụ.
- Cross-feature navigation phát `NavigationCommand`; root graph tại `:app` xử lý. Không truyền `NavController` xuống use case hoặc domain.
- ViewModel expose một `StateFlow<UiState>` bất biến; tác vụ một lần như navigation/snackbar dùng effect stream có semantics rõ và không replay nhầm sau rotation/process recreation.
- Compose chỉ collect bằng lifecycle-aware API; không launch coroutine nghiệp vụ trực tiếp trong composable ngoài effect gắn với key ổn định.
- Mỗi màn có preview cho trạng thái chính; component shared có screenshot test theo token Figma.
- Saved state chỉ giữ ID/draft nhỏ; không serialize DTO Firebase, bitmap, camera frame, face embedding hoặc command giao dịch đã xác thực.

Ví dụ domain transfer:

```text
domain/transfer/
├── TransferRepository.kt
├── RecipientDirectory.kt
├── ResolveRecipientUseCase.kt
├── PrepareTransferUseCase.kt
├── SubmitTransferUseCase.kt
├── TransferPolicy.kt
└── TransferModels.kt
```

## 7. Model và API boundary quan trọng

### 7.1 Trạng thái sinh trắc

```kotlin
enum class FaceEnrollmentStatus {
    NOT_ENROLLED,
    PENDING,
    ENROLLED,
    RE_ENROLL_REQUIRED
}

data class BiometricEnrollmentSummary(
    val customerId: UserId,
    val status: FaceEnrollmentStatus,
    val requestedAt: Instant?,
    val enrolledAt: Instant?
)
```

`BiometricEnrollmentSummary` là model cho officer. Nó tuyệt đối không có ảnh, Base64, URI, embedding hoặc raw camera frame.

### 7.2 Điều phối xác thực giao dịch

```text
Prepare transaction
  → TransactionAuthPolicy decides requirement
  → Face verification (if required)
  → Smart OTP verification
  → Submit immutable transaction command
  → Receipt / success / failure
```

`TransactionAuthPolicy` xét amount, thiết bị mới và policy; `TransactionAuthCoordinator` giữ phiên xác thực đang hoạt động. Transfer, rút tiết kiệm, thanh toán tiện ích và trả nợ dùng coordinator nhưng giữ use case nghiệp vụ riêng.

### 7.3 Rút tiết kiệm

```text
Select saving account
→ Enter amount
→ Select destination checking account
→ Review savings-withdrawal details
→ Face (when policy requires)
→ Smart OTP
→ atomic debit saving + credit checking
→ receipt
```

Không dùng `WithdrawUseCase` kiểu rút tiền mặt, không dùng transfer confirmation generic và không tạo giao dịch qua VNPay.

## 8. Firebase và build flavor

```text
src/prod/      Firebase repositories and production configuration
src/demo/      deterministic mock repositories and seeded demo data
```

- `prod`: chỉ Firebase/remote implementation.
- `demo`: chỉ mock/seed implementation; vẫn dùng use case và UI thật.
- Không fallback âm thầm từ Firebase sang mock khi mất mạng.
- `:data` cung cấp Hilt binding theo flavor. `:app` không quyết định `TransferRepository → FirebaseTransferRepository` bằng điều kiện runtime.

Tách dữ liệu theo ranh giới bảo mật:

```text
users/{uid}                    profile and role
identityProfiles/{uid}         CCCD/eKYC status
biometricStatuses/{uid}        status visible to officer/customer
enrollmentRequests/{id}        request/permission workflow
biometricPrivate/{uid}         private biometric material, never officer-readable
accounts/{id}
savings/{id}
loans/{id}
transactions/{id}
notifications/{id}
```

Firestore rules phải phản ánh boundary này. Không đặt ảnh CCCD, ảnh mặt hoặc embedding trong document mà officer có thể đọc chỉ để xem trạng thái.

### 8.1 Ownership và đồng bộ dữ liệu

- Repository trả domain model, không trả `DocumentSnapshot`, `Task`, listener token hoặc Firebase exception.
- Dòng dữ liệu quan sát lâu dài dùng cold `Flow`; listener được hủy khi collector kết thúc. Tác vụ ghi một lần dùng `suspend` và `AppResult`/typed error.
- Giao dịch chuyển tiền, rút tiết kiệm, trả nợ và counter transaction phải commit nguyên tử ở trusted boundary; client không tự ghi hai số dư rời rạc.
- Mọi lệnh tiền có idempotency key, server timestamp, audit actor/device và trạng thái `PENDING/SUCCEEDED/FAILED/REVERSED`.
- Cache chỉ là bản sao; quyền và số dư quyết định ở remote/trusted boundary. Offline không được báo thành công giao dịch tiền.

### 8.2 Hilt graph

```text
SingletonComponent
├── Session/Auth repositories
├── Firebase data sources and transaction gateway
├── Platform gateways (keystore, device, clock)
└── feature-independent policies/use cases

ViewModelComponent
└── screen/flow use cases and SavedStateHandle
```

`Activity`, `Composable` và ViewModel không tự tạo repository. Camera/location scanner có lifecycle ngắn hơn singleton và phải được đóng khi flow/screen kết thúc.

## 9. Lộ trình rebuild

### Giai đoạn 0 — Chốt trước khi code

- Tạo project plan này trong repository.
- Lập inventory Figma screen → route → feature → use case → data requirement.
- Chốt schema Firebase mới hay kế hoạch migration dữ liệu cũ.
- Chốt Compose/Kotlin là stack rebuild.
- Chụp baseline build/test source cũ; không sửa file `.md`, báo cáo, diagram, video hoặc Google Play.

### Giai đoạn 1 — Skeleton và quality gate

- Tạo 10 Gradle module, version catalog, convention dependency rules.
- Bật Compose, Hilt, Coroutines/Flow, unit test setup.
- Tạo theme/token/component nền từ Figma V3.
- Tạo root navigation, session state, role guard và demo/prod flavor.
- Build từng module và app sau khi hoàn tất nhóm thay đổi.

Thứ tự tạo module để luôn build được: `core:common` → `core:model` → `domain` → `core:navigation` → `core:ui` → `core:testing` → `data`/`platform` → `feature` → chuyển bootstrap sang `app`.

### Giai đoạn 2 — Identity, role, eKYC và security

- Đăng nhập, session, thiết bị mới, Smart OTP setup.
- Role entry: `CUSTOMER` vào customer graph, `OFFICER` vào officer graph.
- CCCD/eKYC độc lập khỏi face enrollment.
- Flow face status, self-enrollment, officer request/assistance, re-enrollment.
- Smart OTP sheet và transaction auth coordinator.

### Giai đoạn 3 — Customer core banking

- Home, danh sách nhiều tài khoản thanh toán, account detail, history.
- Transfer cùng/ngân hàng khác, bank picker, người nhận, QR-to-transfer.
- Receive money/VietQR cá nhân.
- Savings detail và withdrawal-to-checking.
- Loan detail và repayment schedule.

### Giai đoạn 4 — Customer support features

- Profile, đổi mật khẩu, avatar và chỉnh contact có OTP.
- Utilities: hóa đơn, nạp điện thoại, máy bay, phim, khách sạn, đơn hàng.
- Branch map/route và chatbot.
- Loại màn/call path nạp tiền VNPay; chỉ giữ VNPAY-QR trong scanner khi Figma yêu cầu.

### Giai đoạn 5 — Officer

- Dashboard và officer profile.
- Customer onboarding: thông tin → CCCD/eKYC → tùy chọn hỗ trợ face hoặc gửi request.
- Customer lookup/edit chỉ hiển thị biometric summary.
- Account opening, mortgage, interest rates, counter transaction.
- Role/ownership checks tại use case, repository/rules và navigation.

### Giai đoạn 6 — Migration và dọn source cũ

- Đối chiếu từng route cũ với route mới.
- Chỉ tái sử dụng asset/test/logic cũ khi đạt review business và architecture.
- Chứng minh reference bằng IDE/`rg`, manifest, resource merger và navigation before removal.
- Di chuyển/xóa theo từng nhóm nhỏ; build và test sau mỗi nhóm.

### 9.1 Chiến lược migration theo vertical slice

Không port toàn bộ layer theo kiểu “xong domain rồi mới có UI”. Sau skeleton, mỗi slice đi đủ tuyến `Compose → ViewModel → use case → repository/gateway → data/platform` và có test trước khi chuyển slice tiếp theo:

1. Session/login/role routing — tạo đường vào app và chứng minh Hilt/navigation.
2. Customer home + account read-only — chứng minh Flow/Firebase mapping/design system.
3. Transfer thường — chứng minh immutable draft, review, OTP, idempotency và receipt.
4. High-value/new-device auth — thêm Face → OTP trên coordinator dùng chung.
5. Savings withdrawal + loan — chứng minh product-specific policy và atomic ledger.
6. Officer onboarding/account/mortgage — chứng minh role boundary và eKYC độc lập face.
7. Utilities, map, chatbot, profile/security — hoàn thiện breadth sau core banking.

Trong thời gian song song, route mới và cũ chỉ cùng tồn tại qua một root switch nội bộ theo build configuration; không để hai implementation cùng ghi production data. Mỗi slice có tiêu chí cutover và rollback riêng.

## 10. Quality gate sau mỗi nhóm chỉnh sửa

1. Compile module ảnh hưởng và `app`.
2. Chạy unit test domain liên quan.
3. Chạy test navigation/role/transaction tương ứng.
4. Kiểm tra route Figma của flow đã làm.
5. Báo file sửa, migration, test đã chạy và các rủi ro còn lại.

Test tối thiểu bắt buộc:

- Customer không mở được officer route hoặc API.
- Officer không nhận dữ liệu ảnh/vector khuôn mặt.
- Customer có nhiều checking account; receive và rút tiết kiệm chọn được account nhận.
- Transfer thường đi OTP; high-value/new-device đi Face → OTP.
- Face status chuyển đúng bốn trạng thái.
- Smart OTP đóng/mở không gửi lệnh giao dịch hai lần.
- VNPay không là nguồn nạp tiền, VNPAY-QR chỉ thuộc QR scanning/payment flow.

Phân tầng test:

| Tầng | Nơi đặt | Nội dung |
|---|---|---|
| Pure unit | `:domain`, `:core:model` | Policy, validation, money/date, state machine, auth requirement |
| Repository contract | `:data` | Mapper, query/listener lifecycle, typed error, emulator transaction/idempotency |
| Platform contract | `:platform` | QR parser/scanner boundary, keystore, camera/liveness adapter; hardware-only test được gắn nhãn |
| ViewModel | `:feature` | Event → state/effect với test dispatcher/fake use case |
| Compose UI | `:feature` | Semantics, input, loading/error/empty, role/action visibility, screenshot component |
| Navigation/integration | `:app` | Deep link, role guard, process restore, Face → OTP → submit, no double-submit |
| Rules/security | Firebase emulator/CI | Customer ownership, officer scope, biometric-private deny, atomic money write |

## 11. Quyết định cần chốt trước giai đoạn tương ứng

Kotlin, Jetpack Compose, MVVM, Coroutines/Flow và Hilt đã được chốt cho rebuild. Hai quyết định sau không chặn skeleton nhưng phải chốt trước khi nối production/migration:

1. Firebase hiện tại sẽ được thay bằng schema mới hoàn toàn, hay phải migration dữ liệu/simulator hiện có?
2. Đồ án yêu cầu giữ Firebase trực tiếp từ Android hay được phép bổ sung backend/API tin cậy cho giao dịch tiền và vật liệu sinh trắc?

Không xóa source cũ trước khi có câu trả lời cho migration, nhưng có thể tạo module mới và port các pure rule/test không phụ thuộc schema.

## 12. Definition of done

- App build được ở `demo` và `prod` flavor.
- All customer/officer routes theo Figma đã được inventory và có implementation hoặc trạng thái ghi rõ.
- Không còn business logic nằm trong Screen/Fragment/ViewModel hoặc `ServiceLocator`.
- Không còn route nạp tiền VNPay/rút tiền mặt mâu thuẫn rule.
- Face enrollment, OTP, role boundary và savings withdrawal đạt test nghiệp vụ.
- Source cũ chỉ được xoá sau khi dependency/reference audit hoàn tất.
- Không có dependency bị cấm theo graph 10 module; `domain` build/test được như Kotlin thuần.
- Mọi screen/variant Figma đã có dòng trong traceability matrix `Figma node → route → feature → use case → test → trạng thái`.
- Màn Compose chính đạt kiểm tra 360×800 theo Figma và thêm ít nhất compact/large font/landscape hoặc tablet phù hợp; không hard-code theo đúng một canvas.
