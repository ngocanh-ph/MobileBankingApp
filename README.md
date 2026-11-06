# MAV Bank (Android)

Ứng dụng ngân hàng số minh họa cho môn Mobile Apps Development, TDTU. Nhóm 3 người, hạn nộp 1/12/2026.

- Java 11, XML + ViewBinding, một Activity nhiều Fragment, Navigation Component, MVVM + UseCase + Repository.
- Firebase Authentication + Firestore (gói Spark, **0 đồng**), bản đồ osmdroid + OpenRouteService, nhận diện khuôn mặt chạy trên máy (ML Kit + TensorFlow Lite).
- Thiết kế chi tiết nằm trong thư mục `docs/`; đọc `docs/` trước khi làm tính năng mới.

Tài liệu này dẫn từng bước để máy của bạn chạy được giống máy của chủ dự án. Làm lần lượt từ Bước 1; mỗi bước có cách kiểm tra xong chưa.

---

## Bước 1. Cài công cụ

| Công cụ | Phiên bản | Dùng cho | Kiểm tra |
|---|---|---|---|
| Git | bản mới | lấy mã nguồn | `git --version` |
| Android Studio | **bản mới nhất** (dự án dùng Android Gradle Plugin 9.3, Gradle 9.5) | build và chạy app | mở được, vào `Help > About` |
| Android SDK | cài qua Android Studio, `minSdk 26`, `targetSdk 37` | chạy app | `Tools > SDK Manager` |
| JDK | dùng **JDK đi kèm Android Studio** (thư mục `jbr`) | build bằng Gradle | xem Bước 3 |
| Node.js | **20 trở lên** (chỉ khi nạp dữ liệu mẫu hoặc test Firestore Rules) | script trong `firebase/` | `node -v` |

Gợi ý: để Gradle chạy ổn trên máy 8 GB RAM, đóng bớt ứng dụng nặng khi build lần đầu (lần đầu tải khoảng vài trăm MB thư viện).

## Bước 2. Lấy mã nguồn

```bash
git clone https://github.com/ngocanh-ph/MobileBankingApp.git
cd MobileBankingApp
git checkout main
```

Mở Android Studio, chọn `Open`, trỏ vào thư mục `MobileBankingApp` vừa clone (thư mục có file `settings.gradle.kts`), rồi **chờ Gradle sync xong** (thanh tiến trình ở góc dưới).

## Bước 3. Chọn JDK cho Gradle

Nếu sync báo lỗi về phiên bản Java:

1. `File > Settings > Build, Execution, Deployment > Build Tools > Gradle`.
2. Mục **Gradle JDK**: chọn `jbr-21` (hoặc "Embedded JDK" / JetBrains Runtime đi kèm Android Studio).
3. Bấm `Apply`, rồi `File > Sync Project with Gradle Files`.

Không cần cài JDK riêng. Mã nguồn dự án viết ở mức Java 11 nhưng công cụ build cần JDK mới hơn.

## Bước 4. Hai file bí mật (không có trong Git)

Mã nguồn **cố ý không chứa** khóa và cấu hình Firebase. Bạn cần **xin chủ dự án** hai thứ dưới đây, gửi qua kênh riêng của nhóm (không đăng lên nhóm công khai, không commit):

### 4.1. `app/google-services.json`

- Là file cấu hình Firebase của project dùng chung của nhóm (id project: `mav-bank`).
- Đặt đúng đường dẫn `app/google-services.json` (cùng thư mục với `app/build.gradle.kts`).
- Thiếu file này thì app vẫn build được nhưng khi chạy sẽ báo thiếu `google-services.json`, vì app chạy hoàn toàn trên Firebase.
- `app/google-services.json.example` chỉ là mẫu giá trị giả để xem cấu trúc.

### 4.2. `local.properties` ở thư mục gốc

1. Android Studio tự tạo `local.properties` và thêm dòng `sdk.dir=...` khi mở dự án. **Giữ nguyên dòng đó.**
2. Mở file `local.properties.example`, chép các dòng dưới đây vào cuối `local.properties` rồi điền giá trị (xin chủ dự án):

| Khóa | Dùng cho | Nếu thiếu |
|---|---|---|
| `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` | Nạp tiền qua VNPay (ký và kiểm tra chữ ký HMAC SHA512) | App vẫn chạy; màn Nạp tiền VNPay báo chưa được cấu hình hoặc dùng trang giả lập |
| `USE_VNPAY_SANDBOX=true` | Dùng cổng **VNPay sandbox thật** (`sandbox.vnpayment.vn`) thay vì trang giả lập | Dùng trang giả lập |
| `ORS_API_KEY` | Chỉ đường đi bộ qua OpenRouteService (đăng ký miễn phí tại openrouteservice.org) | Bản đồ tự dùng đường thẳng ước tính (khoảng cách × 1,3, đi bộ 5 km/h), có nhãn "Đang dùng ước tính" |

3. Các khóa được đưa vào `BuildConfig` lúc build. **Sửa `local.properties` xong phải build lại** (`Build > Rebuild Project`).

Cả hai file đều đã nằm trong `.gitignore`. Trước khi commit luôn xem `git status` để chắc chắn không có file bí mật trong danh sách.

Kiểm tra xong Bước 4: có đủ `app/google-services.json` và `local.properties` (có dòng `sdk.dir` cùng các khóa ở bảng trên).

## Bước 5. Tạo máy ảo

`Tools > Device Manager > Create Device`. Mỗi màn hình của dự án phải đạt trên **ba cỡ máy**, chỉ chiều dọc:

| Máy ảo | Vai trò |
|---|---|
| Pixel 4a | màn nhỏ |
| Medium Phone | màn trung bình |
| Pixel 8 Pro | màn lớn |

- System image: chọn Android **API 34 trở lên**, loại có **Google APIs** (chọn bản "Recommended" tải về cho nhanh).
- Muốn thử khuôn mặt: trong cấu hình máy ảo, `Show Advanced Settings`, mục Camera đặt **Front: Webcam0** (hoặc VirtualScene). Với máy ảo đã tạo: sửa trong `Device Manager > Edit`.
- Có thể dùng **điện thoại thật** thay máy ảo: bật `Tùy chọn nhà phát triển > Gỡ lỗi USB`, cắm cáp, chọn máy trong thanh công cụ. Camera và GPS thật cho kết quả sát nhất khi thử khuôn mặt và bản đồ.

## Bước 6. Chạy app

1. Chọn máy ảo trong thanh công cụ, cấu hình chạy `app`.
2. Bấm `Run` (nút tam giác xanh). Lần đầu build mất vài phút.
3. App mở ra màn Splash rồi màn Đăng nhập.

Hoặc build từ dòng lệnh (PowerShell, ở thư mục gốc dự án):

```powershell
.\gradlew.bat assembleDebug
```

APK nằm ở `app\build\outputs\apk\debug\app-debug.apk`.

## Bước 7. Đăng nhập thử

Mật khẩu chung của mọi tài khoản mẫu: `Mav@12345`. Khách đăng nhập bằng **số điện thoại**, cán bộ bằng **tên đăng nhập** (không dùng CCCD).

| Vai trò | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | vào khu vực cán bộ (Tổng quan dạng lưới) |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | 3 tài khoản thanh toán, 1 sổ tiết kiệm, 1 khoản vay; tài khoản `5588776611` có 150 triệu để thử sinh trắc học |
| Khách 2 | `0933221100` | Trần Minh Khoa | 1 tài khoản thanh toán, dùng làm người nhận |
| Khách 3 | `0912345678` | Đỗ Thị Mai | chưa có khuôn mặt |

Lưu ý quan trọng:

- **Mọi khách mẫu đều dùng mật khẩu tạm.** Lần đăng nhập đầu: Đăng nhập, bắt buộc **Đổi mật khẩu** (không hỏi mật khẩu cũ), xác thực thiết bị bằng vân tay, **tạo PIN Smart OTP 6 số** (PIN yếu như `111111`, `123456` bị từ chối), rồi vào Trang chủ.
- Sau khi một người đổi mật khẩu, mật khẩu `Mav@12345` của khách đó **không còn dùng được** cho tới khi nạp lại dữ liệu mẫu (xem Bước 10). Vì project Firebase là dùng chung, hãy báo trong nhóm khi bạn đổi mật khẩu một khách mẫu.
- Đăng nhập sai mật khẩu 5 lần thì bị chặn 15 phút trên máy đó (đếm trên thiết bị).
- Smart OTP: mã sai nhiều lần sẽ khóa tài khoản khách; **cán bộ** mở khóa ở `Tra cứu & sửa thông tin > chọn khách > Mở khóa`.
- Ở bản debug, nhập OTP có thể gợi ý mã giả lập `123456` cho luồng mock.

Danh sách đầy đủ các màn cần thử nằm ở `docs/TEST_CHECKLIST.md` và `docs/HUONG_DAN_TU_TEST.md`.

## Bước 8. Thử luồng khách và cán bộ cùng lúc

Chạy **hai máy ảo cùng lúc** (hoặc một máy ảo và một điện thoại thật):

1. Máy A đăng nhập `officer01`, máy B đăng nhập một khách.
2. Ví dụ: ở máy A, cán bộ `Tạo khách hàng mới`, rồi `Đăng ký khuôn mặt > Khách tự đăng ký trên app`. Máy B (khách) nhận thông báo và bấm vào để quét khuôn mặt.
3. Ví dụ khác: cán bộ `Nạp tiền tại quầy` vào tài khoản của khách, khách tải lại Trang chủ thấy số dư mới.

## Bước 9. Thử các tính năng cần cấu hình thêm

- **Khuôn mặt (giao dịch trên 10 triệu một lần, hoặc tổng trong ngày trên 20 triệu, hoặc thiết bị mới):** cần camera trước. Mô hình nhận diện nằm sẵn trong `app/src/main/assets/face/` nên không phải tải thêm.
  Demo "Khớp": cán bộ quét khuôn mặt của chính bạn cho Khách 1 (xem mục "Khuôn mặt" ở `docs/TEST_CHECKLIST.md`), đăng nhập Khách 1, chuyển 12.000.000 ₫ sang `1122334455`, quét đúng mặt đó.
- **Bản đồ và chỉ đường:** cần vị trí. Máy ảo: `... > Location`, đặt tọa độ (ví dụ Quận 7, TP.HCM) rồi `Send`. Cần `ORS_API_KEY` thật để có đường đi bộ chuẩn.
- **Nạp tiền VNPay sandbox:** cần `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` và `USE_VNPAY_SANDBOX=true`. Trên trang VNPay chọn ngân hàng **NCB** và dùng thẻ test: số thẻ `9704198526191432198`, tên `NGUYEN VAN A`, ngày phát hành `07/15`, OTP `123456`. Thiếu khóa hoặc mất mạng thì app tự dùng trang giả lập.

## Bước 10. (Chỉ chủ dự án hoặc khi dùng Firebase riêng) Tạo và nạp dữ liệu Firebase

**Cả nhóm dùng chung một project Firebase thì chỉ một người làm bước này, một lần.** Chạy lại `npm run seed` sẽ **đặt lại mật khẩu và dữ liệu mẫu cho tất cả mọi người**, nên đừng chạy tùy tiện.

Nếu bạn muốn một project Firebase **riêng** để thử nghiệm không ảnh hưởng ai:

1. Vào [Firebase Console](https://console.firebase.google.com), tạo project (gói **Spark**, không cần thẻ).
2. `Project settings > Your apps`: thêm app **Android** với package `com.example.mobilebanking`, tải `google-services.json` và đặt vào `app/google-services.json` (thay bản chủ dự án gửi).
3. `Authentication > Sign-in method`: bật **Email/Password**.
4. `Firestore Database`: tạo database (chế độ nào cũng được, script nạp dùng Admin SDK nên bỏ qua Rules).
5. `Project settings > Service accounts > Generate new private key`: lưu thành `firebase/seed/service-account.json` (file này **không được commit**).
6. Sửa `.firebaserc` cho `default` trỏ đúng id project của bạn.
7. Nạp dữ liệu mẫu (cần Node 20 trở lên và JDK như khi build app):

   ```powershell
   cd firebase\seed
   npm install
   npm run seed
   ```

   Lệnh này tạo 4 người dùng Auth và khoảng 380 tài liệu. Chạy lại được: người dùng đã có thì đặt lại mật khẩu mẫu, tài liệu ghi đè theo id. Chỉ kiểm tra dữ liệu, không kết nối Firebase: `node seed.mjs --dry`. Chi tiết: `firebase/seed/README.md`.
8. **Sau khi nạp xong**, dán toàn bộ nội dung `firestore.rules` vào `Firestore Database > Rules` rồi `Publish`. Rules chặn client tự sửa số dư (số dư chỉ đổi kèm tài liệu `transactions`), nên phải dán sau khi đã nạp dữ liệu.

## Bước 11. Kiểm tra trước khi commit

Ở thư mục gốc dự án (PowerShell):

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

Cả ba phải qua. Kiểm tra Firestore Rules bằng Emulator (không đụng project thật, cần Node 20 và **JDK 21 trở lên**; Android Studio có sẵn ở `jbr`, thêm `<thư mục Android Studio>\jbr\bin` vào PATH):

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;" + $env:Path
cd firebase\rules-test
npm install
npm test
```

Chi tiết: `firebase/rules-test/README.md`.

## Sự cố thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| Gradle sync báo lỗi Java, hoặc "Unsupported class file major version" | Chọn lại **Gradle JDK** như Bước 3 |
| App mở lên báo thiếu `google-services.json` | Chưa đặt `app/google-services.json` (Bước 4.1); sau khi đặt hãy `Build > Clean Project` rồi chạy lại |
| Đăng nhập báo "Thông tin đăng nhập hoặc mật khẩu không đúng" dù đúng | Khách mẫu đã đổi mật khẩu trước đó; nhờ chủ dự án nạp lại dữ liệu mẫu (Bước 10) |
| Đăng nhập báo "Bạn đã nhập sai quá nhiều lần" | Chờ hết thời gian chặn, hoặc xóa dữ liệu ứng dụng ở máy ảo |
| Tài khoản khách bị khóa (nhập sai Smart OTP) | Đăng nhập `officer01`, Tra cứu & sửa thông tin, Mở khóa |
| Bản đồ không có đường đi bộ | Thiếu `ORS_API_KEY`, app dùng đường thẳng ước tính (đúng thiết kế) |
| Nạp VNPay báo chưa cấu hình | Thiếu `VNPAY_TMN_CODE` hoặc `VNPAY_HASH_SECRET` trong `local.properties`, rồi build lại |
| Sửa `local.properties` mà app không đổi | Khóa chỉ đọc lúc build: `Build > Rebuild Project` |
| `npm run seed` báo thiếu service account | Chưa có `firebase/seed/service-account.json` (Bước 10, mục 5) |
| `npm test` ở `firebase/rules-test` báo JDK cũ | Đặt `JAVA_HOME` về `jbr` của Android Studio như Bước 11 |
| Màn đen khi mở bản đồ trên máy ảo | Thử máy thật hoặc bật `Graphics: Hardware` trong cấu hình máy ảo |

## Quy ước làm việc nhóm

- **Không commit** `local.properties`, `app/google-services.json`, `firebase/seed/service-account.json`, `firebase/seed/seed-data.json` (đều đã nằm trong `.gitignore`).
- Mỗi lần làm một màn hình: làm với dữ liệu mẫu, build kiểm tra, rồi mới sang màn tiếp. Message commit ngắn, một dòng, tiếng Việt.
- Không hardcode màu và kích thước: dùng `colors.xml` (`mav_<nhóm>_<tên>`), `dimens.xml` (`mav_space_*`, `mav_radius_*`), style chữ `MAV.TextAppearance.*`. Layout phone dọc, dùng dp và sp, nội dung dài phải cuộn được.
- Giao diện tiếng Việt, font Plus Jakarta Sans. Thiết kế Figma: https://www.figma.com/design/JHXA8omuGZISghmzykQA1J/MAV-Bank-UI

## Tài liệu trong `docs/`

| File | Nội dung |
|---|---|
| `MAV Bank Product Definition.md` | định nghĩa sản phẩm và nghiệp vụ |
| `MAV Bank Architecture.md` | kiến trúc, lý do chọn công nghệ |
| `MAV Bank Security and Data Model.md` | bảo mật và mô hình dữ liệu |
| `MAV Bank UI Design.md` | hệ thống thiết kế giao diện |
| `TEST_CHECKLIST.md`, `HUONG_DAN_TU_TEST.md`, `KICH_BAN_TEST_HE_THONG.md` | tài khoản mẫu và các kịch bản thử |
| `REVIEW_FIGMA_V3_VA_RUBRIC.md` | đối chiếu Figma, rubric chấm điểm, tiến độ từng bước |
| `RUBRIC_AUDIT.md`, `BACKLOG.md`, `THIRD_PARTY.md` | rà soát rubric, việc tồn đọng, thư viện bên thứ ba |
