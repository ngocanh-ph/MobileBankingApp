<div align="center">

# MAV Bank - Ứng dụng ngân hàng di động (Android)

Đồ án cuối kỳ môn **Phát triển ứng dụng di động**, Khoa Công nghệ thông tin, Trường Đại học Tôn Đức Thắng.

![Android](https://img.shields.io/badge/Android-minSdk_26-3DDC84?style=flat-square&logo=android&logoColor=white)
![Java](https://img.shields.io/badge/Java-11-ED8B00?style=flat-square&logo=openjdk&logoColor=white)
![Firebase](https://img.shields.io/badge/Firebase-Auth_%7C_Firestore-FFCA28?style=flat-square&logo=firebase&logoColor=black)
![Architecture](https://img.shields.io/badge/MVVM-UseCase_%2B_Repository-6C3FC5?style=flat-square)

[![Video demo](https://img.shields.io/badge/%E2%96%B6_Video_demo-YouTube-FF0000?style=for-the-badge&logo=youtube&logoColor=white)](https://www.youtube.com/watch?v=v2LNs9j7OdA)
&nbsp;
[![Thiết kế giao diện (Figma)](https://img.shields.io/badge/Thi%E1%BA%BFt_k%E1%BA%BF_giao_di%E1%BB%87n-Figma-F24E1E?style=for-the-badge&logo=figma&logoColor=white)](https://www.figma.com/design/JHXA8omuGZISghmzykQA1J/MAV-Bank?node-id=0-1&t=gfElh9rp8XBOo36Q-1)

</div>

---

MAV Bank là ứng dụng ngân hàng di động trên Android cho hai nhóm người dùng: **khách hàng** (quản lý tài khoản, chuyển tiền, thanh toán, tiết kiệm, vay) và **cán bộ ngân hàng** (tạo hồ sơ khách và định danh điện tử, mở tài khoản, lập khoản vay, nạp tiền tại quầy). Ứng dụng dùng Firebase làm hệ thống xác thực và cơ sở dữ liệu, kết hợp xác thực nhiều lớp (mật khẩu, Smart OTP, khuôn mặt) cho các giao dịch lớn.

## Mục lục

1. ✨ [Tính năng chính](#1-tính-năng-chính)
2. 🧰 [Công nghệ sử dụng](#2-công-nghệ-sử-dụng)
3. 📋 [Yêu cầu môi trường](#3-yêu-cầu-môi-trường)
4. 🚀 [Hướng dẫn cài đặt và chạy](#4-hướng-dẫn-cài-đặt-và-chạy)
5. 🔑 [Tài khoản dùng thử](#5-tài-khoản-dùng-thử)
6. 🗂️ [Cấu trúc thư mục](#6-cấu-trúc-thư-mục)

---

## 1. Tính năng chính

**Phân hệ khách hàng**

| Nhóm chức năng | Nội dung |
|---|---|
| Đăng nhập và bảo mật | Đăng nhập bằng số điện thoại, đổi mật khẩu bắt buộc ở lần đầu, tạo PIN Smart OTP, nhận biết thiết bị mới, chặn đăng nhập tạm thời khi nhập sai nhiều lần, khóa tài khoản khi nhập sai Smart OTP nhiều lần |
| Tài khoản | Xem tài khoản thanh toán, sổ tiết kiệm, khoản vay; tự mở sổ tiết kiệm từ tài khoản thanh toán; tất toán hoặc rút một phần sổ tiết kiệm; trả nợ khoản vay thế chấp |
| Lịch sử và thống kê | Lịch sử giao dịch theo ngày, chọn tháng xem, thống kê thu chi 6 tháng |
| Chuyển tiền | Chuyển nội bộ MAV Bank và liên ngân hàng (mô phỏng Napas, chỉ trừ tiền bên gửi), danh bạ người nhận |
| Nạp tiền | Nạp tiền vào tài khoản qua cổng VNPay (giả lập hoặc VNPay sandbox) |
| Tiện ích | Thanh toán hóa đơn điện, nước; nạp điện thoại; thanh toán đơn hàng Shopee, Lazada, Tiki; đặt vé xem phim, vé máy bay, khách sạn |
| Chi nhánh | Bản đồ chi nhánh và máy ATM bằng Google Maps, tìm điểm gần nhất, chỉ đường đi bộ |
| Trợ lý chatbot | Hỏi số dư, giao dịch, lãi suất, hạn mức, chi nhánh gần nhất...; hiểu câu hỏi bằng từ khóa và Gemini API |

**Phân hệ cán bộ ngân hàng**

- Tạo khách hàng mới kèm định danh điện tử (eKYC) bằng ảnh CCCD, cấp mật khẩu tạm.
- Mở tài khoản thanh toán và sổ tiết kiệm cho khách, lập khoản vay.
- Nạp tiền mặt tại quầy, cập nhật thông tin khách, mở khóa khách hàng.
- Điều chỉnh lãi suất tiết kiệm.

**Quy tắc xác thực giao dịch**

| Điều kiện | Cách xác nhận |
|---|---|
| Giao dịch nhỏ | Smart OTP (hoặc khuôn mặt nếu khách bật FaceID) |
| Trên 10 triệu một lần, trên 20 triệu một ngày, hoặc thiết bị mới | Bắt buộc Smart OTP và quét khuôn mặt |
| Tất toán, rút tiết kiệm về tài khoản của chính khách | Chỉ cần Smart OTP |

> [!NOTE]
> Khách hàng không tự đăng ký tài khoản: tài khoản do cán bộ tạo ở quầy. Khuôn mặt do khách tự đăng ký trong **Cài đặt xác thực giao dịch, Đăng ký FaceID**.

---

## 2. Công nghệ sử dụng

| Hạng mục | Công nghệ và phiên bản |
|---|---|
| Ngôn ngữ | Java 11 |
| Giao diện | XML + ViewBinding, Material Components 1.14.0, ConstraintLayout 2.2.2, font Plus Jakarta Sans |
| Kiến trúc | Single Activity + Fragment, Navigation Component 2.10.2, MVVM + UseCase + Repository, ServiceLocator (không dùng Hilt) |
| Nền tảng | Android SDK: minSdk 26, targetSdk 37, compileSdk 37 |
| Công cụ build | Android Gradle Plugin 9.3.3, Gradle 9.5.0 |
| Dữ liệu và xác thực | Firebase Authentication, Cloud Firestore, Firestore Security Rules (Firebase BoM 35.1.0) |
| Bản đồ | Google Maps SDK for Android (play-services-maps 19.2.0), Google Routes API (chỉ đường đi bộ) |
| Khuôn mặt | CameraX 1.6.2, ML Kit Face Detection 16.1.7, TensorFlow Lite 2.16.1 (mô hình MobileFaceNet) |
| Sinh trắc học thiết bị | AndroidX Biometric 1.1.0 |
| Thanh toán | VNPay (cổng giả lập trong ứng dụng và VNPay sandbox) |
| Chatbot | Lớp từ khóa chạy trên máy và Gemini API gói miễn phí (mặc định `gemini-3.5-flash-lite`) |
| Kiểm thử luật bảo mật | Node.js, Firestore Emulator (`firebase/rules-test`) |

---

## 3. Yêu cầu môi trường

Để **chạy ứng dụng**:

- **Android Studio** bản mới, hỗ trợ Android Gradle Plugin 9.3.x. Dùng JDK đi kèm Android Studio (`jbr`, JDK 21); nếu báo lỗi Java thì vào *Settings, Build, Execution, Deployment, Build Tools, Gradle* và chọn **Gradle JDK** là `jbr-21`.
- **Android SDK Platform 37** và Build-Tools (Android Studio sẽ đề nghị cài khi đồng bộ Gradle).
- **Thiết bị chạy:** máy ảo Android có Google APIs hoặc Google Play (API 34 trở lên) hoặc điện thoại thật (API 26 trở lên) đã bật *Gỡ lỗi USB*. Muốn thử quét khuôn mặt trên máy ảo thì đặt camera trước của máy ảo là *Webcam0* (Device Manager, Edit, Show Advanced Settings, Camera).
- **Kết nối Internet** (đăng nhập và dữ liệu dùng Firebase).

Chỉ cần khi **nạp lại dữ liệu mẫu hoặc chạy bộ kiểm thử luật bảo mật** (không bắt buộc để chạy app):

- Node.js 20 trở lên.
- JDK 21 trở lên (để chạy Firestore Emulator).
- File khóa dịch vụ Firebase `firebase/seed/service-account.json` (không có trong Git, xin nhóm gửi riêng).

---

## 4. Hướng dẫn cài đặt và chạy

### Bước 1. Giải nén folder

### Bước 2. Mở dự án

Mở Android Studio, chọn **Open** và chọn thư mục `MobileBankingApp` (thư mục có file `settings.gradle.kts`). Chờ Android Studio đồng bộ Gradle; Android Studio tự tạo `local.properties` chứa đường dẫn Android SDK.

### Bước 3. Cấu hình khóa dịch vụ

File `app/google-services.json` (cấu hình Firebase phía ứng dụng) **đã có trong Git**, nên ứng dụng đăng nhập và dùng dữ liệu Firebase được ngay, không cần làm gì thêm.

Các khóa dịch vụ bên ngoài đặt trong **`team.properties`** (khóa dùng chung của nhóm, không nằm trong Git, xin nhóm gửi riêng, đặt ở thư mục gốc cạnh `settings.gradle.kts`) hoặc **`local.properties`** (riêng từng máy, ghi đè nếu trùng khóa). File mẫu: `local.properties.example`.

| Biến | Dùng cho | Nếu thiếu |
|---|---|---|
| `MAPS_API_KEY` | Hiển thị bản đồ chi nhánh (Maps SDK for Android) | Bản đồ không tải được ô bản đồ |
| `ROUTES_API_KEY` | Chỉ đường đi bộ (Routes API, cần bật Routes API và tài khoản thanh toán Google Cloud) | Chỉ đường dùng đường thẳng ước tính |
| `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` | Mã đơn vị và khóa bí mật của VNPay | Dùng giá trị giả lập, nạp tiền chạy ở cổng giả lập |
| `USE_VNPAY_SANDBOX` | Đặt `true` để dùng VNPay sandbox thật (cần hai giá trị VNPay ở trên do VNPay cấp) | Dùng cổng giả lập |
| `GEMINI_API_KEY` | Lớp Gemini của chatbot (lấy miễn phí ở aistudio.google.com/apikey) | Chatbot chỉ dùng từ khóa |
| `GEMINI_MODEL` | Đổi model Gemini (không bắt buộc) | Mặc định `gemini-3.5-flash-lite` |

Ví dụ nội dung `local.properties` (thay bằng khóa thật, **không commit file này**):

```properties
MAPS_API_KEY=thay-bang-key-maps-sdk
ROUTES_API_KEY=thay-bang-key-routes-api
GEMINI_API_KEY=thay-bang-key-gemini
```

> [!TIP]
> Thiếu hết các khóa trên ứng dụng vẫn chạy ở chế độ giảm chức năng: bản đồ trống, chỉ đường ước tính, nạp tiền dùng cổng giả lập, chatbot dùng từ khóa. Sau khi thêm hoặc đổi khóa cần **build lại** vì khóa được đưa vào mã lúc biên dịch.

### Bước 4. Chạy ứng dụng

1. Vào *Tools, Device Manager* tạo máy ảo (hoặc cắm điện thoại thật).
2. Chọn thiết bị, chọn cấu hình **app**, bấm **Run**. Lần chạy đầu có thể mất vài phút.
3. Đăng nhập bằng tài khoản ở mục [Tài khoản dùng thử](#5-tài-khoản-dùng-thử).

Tạo file APK (tùy chọn), trong PowerShell tại thư mục dự án:

```powershell
.\gradlew.bat assembleDebug
```

File APK nằm tại `app\build\outputs\apk\debug\app-debug.apk`.

### Nạp lại dữ liệu mẫu lên Firebase (tùy chọn)

Chỉ làm khi dữ liệu mẫu bị đổi hoặc mật khẩu khách mẫu đã bị thay.

> [!WARNING]
> Lệnh này **ghi đè** số dư, giao dịch, hồ sơ khuôn mặt và đặt lại mật khẩu mẫu của mọi tài khoản mẫu.

```bash
cd firebase/seed
npm install
node seed.mjs
```

Cần `firebase/seed/service-account.json` (Firebase Console, Project settings, Service accounts, Generate new private key). Chi tiết ở `firebase/seed/README.md`.

### Kiểm thử luật bảo mật Firestore (tùy chọn)

```bash
cd firebase/rules-test
npm install
npm test
```

Chi tiết ở `firebase/rules-test/README.md`.

---

## 5. Tài khoản dùng thử

Mật khẩu chung của mọi tài khoản mẫu: **`Mav@12345`**. Khách đăng nhập bằng **số điện thoại**, cán bộ bằng **tên đăng nhập**.

| Vai trò | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | Khu vực cán bộ: tạo khách, nạp tiền tại quầy, mở khóa |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | Thanh toán `3344345334` (4.055.000 ₫), `7788120944` (1.200.000 ₫), `5588776611` (150.000.000 ₫, để thử giao dịch lớn); tiết kiệm `5566001122`; khoản vay thế chấp `9900112233` và vay tiêu dùng `9900445566` |
| Khách 2 | `0933221100` | Mai Thu Minh | Thanh toán `1122334455` (10.000.000 ₫), tiết kiệm `2200110011`, vay `2200220022`; dùng làm người nhận chuyển tiền |
| Khách 3 | `0912345678` | Huỳnh Thị Kiều Vy | Thanh toán `6677889900` (10.000.000 ₫), tiết kiệm `3300110011`, vay `3300220022` |

**Đăng nhập khách lần đầu:** nhập mật khẩu tạm `Mav@12345`, đổi mật khẩu bắt buộc, tạo PIN Smart OTP 6 số (không dùng PIN yếu như `111111`, `123456`), rồi vào Trang chủ.

**Lưu ý khi dùng thử:**


- Cả 3 khách mẫu đều **chưa đăng ký khuôn mặt**. Muốn thử giao dịch lớn (trên 10 triệu một lần), vào *Cá nhân, Cài đặt xác thực giao dịch, Đăng ký FaceID* để đăng ký bằng khuôn mặt của bạn trước.
- Firebase **dùng chung cả nhóm**: ai đổi mật khẩu của một khách mẫu thì mật khẩu `Mav@12345` của khách đó hết dùng cho tới khi nạp lại dữ liệu mẫu.
- Nhập sai mật khẩu 5 lần bị chặn 15 phút trên máy đó. Nhập sai Smart OTP nhiều lần thì khóa khách; cán bộ mở khóa ở *Tra cứu và sửa thông tin, chọn khách, Mở khóa*.
- Muốn thử cùng lúc cán bộ và khách: chạy hai máy ảo.
- Chuyển nội bộ thử bằng cách chuyển từ Khách 1 sang `1122334455` (Mai Thu Minh). Chuyển liên ngân hàng thử với `007100123456` (Vietcombank, TRAN THI BINH) hoặc `01234567890` (Techcombank, NGUYEN VAN NAM).
- Thanh toán hóa đơn thử với mã điện `PE0123456789` hoặc mã nước `WA0123456789`; mỗi mã chỉ thanh toán được một lần.
- Nạp tiền VNPay ở chế độ giả lập nhập OTP `123456`. Ở chế độ VNPay sandbox, trên trang thanh toán dùng thẻ thử của VNPay: số thẻ `9704198526191432198`, tên `NGUYEN VAN A`, ngày phát hành `07/15`, OTP `123456`.

---

## 6. Cấu trúc thư mục

```text
MobileBankingApp/
├── app/
│   ├── google-services.json          Cấu hình Firebase phía ứng dụng (đã commit)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/                    Mô hình khuôn mặt (.tflite), ảnh CCCD mẫu, trang VNPay giả lập, danh bạ địa chỉ
│       ├── res/                       Giao diện XML, drawable, navigation, chuỗi chữ, màu, font
│       └── java/com/example/mobilebanking/
│           ├── app/                   MainActivity, Application, ServiceLocator (khởi tạo phụ thuộc)
│           ├── common/                Tiện ích dùng chung (tiền, ngày, kết quả Resource)
│           ├── presentation/          Giao diện: common/ và feature/<tên> (Fragment + ViewModel)
│           ├── domain/                Nghiệp vụ thuần Java: model, repository, port, usecase, rules, service
│           └── data/                  Cài đặt truy cập dữ liệu: firebase, local, mock, payment, map, face, chatbot
├── firebase/
│   ├── seed/                          Nạp dữ liệu mẫu lên Firebase (seed.mjs)
│   └── rules-test/                    Kiểm thử Firestore Security Rules bằng Emulator
├── firestore.rules                    Luật bảo mật Cloud Firestore
├── firebase.json, .firebaserc         Cấu hình Firebase CLI
├── local.properties.example           Mẫu cấu hình khóa dịch vụ
├── build.gradle.kts, settings.gradle.kts, gradle/    Cấu hình build và phiên bản thư viện
└── README.md
```

Phụ thuộc giữa các tầng chỉ hướng vào trong: `presentation` và `data` phụ thuộc `domain`; `domain` không import `data`, `presentation` hay giao diện Android.

---

## Hạn chế hiện tại

- Chuyển liên ngân hàng, dữ liệu tiện ích (điện, nước, đơn hàng, vé) và cổng thanh toán VNPay ở mức mô phỏng.
- Chỉ hỗ trợ điện thoại màn hình dọc; không có bản đồ ngoại tuyến.
- Chưa phát hành trên Google Play.
