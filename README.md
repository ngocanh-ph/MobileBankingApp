# MAV Bank (Android)

Ứng dụng ngân hàng số cho môn Mobile Apps Development, TDTU. Nhóm 3 người, hạn nộp 1/12/2026.

- Java 11, XML + ViewBinding, một Activity nhiều Fragment, MVVM + UseCase + Repository.
- Firebase Auth + Firestore (gói Spark, 0 đồng), Google Maps + Routes API, nhận diện khuôn mặt chạy trên máy.
- Tài liệu thiết kế nằm trong `docs/`. Cấu trúc code: `docs/MAV Bank Architecture.md`, mục 9.

---

## Chạy app trong 6 bước

### Bước 1. Cài công cụ
- **Git**.
- **Android Studio** bản mới nhất (từ đây có cả Android SDK và JDK, không cần cài thêm Java).
- **Node.js 20+**: chỉ cần khi nạp dữ liệu mẫu hoặc test Firestore Rules, bình thường bỏ qua.

### Bước 2. Lấy mã nguồn
```bash
git clone https://github.com/ngocanh-ph/MobileBankingApp.git
cd MobileBankingApp
```
Mở Android Studio, chọn **Open**, trỏ vào thư mục `MobileBankingApp` (thư mục có `settings.gradle.kts`). Chờ Gradle sync xong (thanh tiến trình góc dưới).

### Bước 3. Chọn JDK cho Gradle (chỉ khi sync báo lỗi Java)
`File > Settings > Build, Execution, Deployment > Build Tools > Gradle`, mục **Gradle JDK** chọn `jbr-21`, bấm `Apply`, rồi `File > Sync Project with Gradle Files`.

### Bước 4. Kiểm tra file cấu hình
Trong thư mục gốc phải có:

| File | Có sẵn trong Git? | Việc cần làm |
|---|---|---|
| `app/google-services.json` | Có | Không |
| `team.properties` | Có | Không (chứa khóa Google Maps, Routes và VNPay sandbox của nhóm) |
| `local.properties` | Không | Android Studio tự tạo khi mở dự án |

- Nếu thiếu `team.properties`, nhờ chủ dự án gửi file qua chat riêng rồi đặt vào thư mục gốc.
- Muốn dùng khóa riêng của mình thì thêm vào cuối `local.properties` (khóa trùng tên sẽ ghi đè `team.properties`):
  ```properties
  MAPS_API_KEY=khoa-cua-ban
  ROUTES_API_KEY=khoa-cua-ban
  ```
- Sửa khóa xong phải build lại: `Build > Rebuild Project`.

### Bước 5. Tạo máy ảo
`Tools > Device Manager > Create Device`. Mỗi màn hình phải đạt trên **3 cỡ máy**, chỉ chiều dọc:

| Máy ảo | Cỡ |
|---|---|
| Pixel 4a | nhỏ |
| Medium Phone | vừa |
| Pixel 8 Pro | lớn |

- System image: Android **API 34 trở lên**, loại có **Google APIs**.
- Thử khuôn mặt: mục Camera của máy ảo đặt **Front: Webcam0**.
- Có thể dùng điện thoại thật: bật `Gỡ lỗi USB` rồi cắm cáp.

### Bước 6. Chạy
Chọn máy ảo, chọn cấu hình `app`, bấm nút **Run** (tam giác xanh). Lần đầu build mất vài phút. App mở ra màn Splash rồi màn Đăng nhập.

Build bằng dòng lệnh (PowerShell, thư mục gốc): `.\gradlew.bat assembleDebug`. APK ở `app\build\outputs\apk\debug\app-debug.apk`.

---

## Đăng nhập thử

Mật khẩu chung của mọi tài khoản mẫu: `Mav@12345`. Khách đăng nhập bằng **số điện thoại**, cán bộ bằng **tên đăng nhập**.

| Vai trò | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | vào khu vực cán bộ |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | 3 tài khoản thanh toán, 1 sổ tiết kiệm, 1 khoản vay; tài khoản `5588776611` có 150 triệu để thử sinh trắc học |
| Khách 2 | `0933221100` | Trần Minh Khoa | dùng làm người nhận |
| Khách 3 | `0912345678` | Đỗ Thị Mai | chưa có khuôn mặt |

Đăng nhập khách lần đầu:
1. Đăng nhập bằng mật khẩu tạm `Mav@12345`.
2. Màn **Đổi mật khẩu** bắt buộc (không hỏi mật khẩu cũ).
3. Tạo **PIN Smart OTP 6 số** (không dùng PIN yếu như `111111`, `123456`).
4. Vào Trang chủ.

Lưu ý:
- Firebase là **dùng chung cả nhóm**. Ai đổi mật khẩu một khách mẫu thì mật khẩu `Mav@12345` của khách đó hết dùng; hãy báo trong nhóm.
- Sai mật khẩu 5 lần bị chặn 15 phút trên máy đó.
- Nhập sai Smart OTP nhiều lần thì khóa khách; cán bộ mở khóa ở `Tra cứu & sửa thông tin > chọn khách > Mở khóa`.
- Test cùng lúc: chạy 2 máy ảo, một máy cán bộ, một máy khách.

---

## Thử các tính năng cần cấu hình thêm

- **Khuôn mặt** (giao dịch trên 10 triệu/lần, trên 20 triệu/ngày hoặc thiết bị mới): cần camera trước. Demo: cán bộ quét mặt của bạn cho Khách 1, đăng nhập Khách 1, chuyển 12.000.000 ₫ sang `1122334455`, quét đúng mặt đó. Chi tiết ở `docs/TEST_CHECKLIST.md`.
- **Bản đồ và chỉ đường**: máy ảo `... > Location`, đặt tọa độ (ví dụ Quận 7, TP.HCM) rồi `Send`.
- **Nạp tiền VNPay sandbox**: thêm `USE_VNPAY_SANDBOX=true` vào `local.properties`. Trên trang VNPay chọn ngân hàng **NCB**, thẻ test `9704198526191432198`, tên `NGUYEN VAN A`, ngày phát hành `07/15`, OTP `123456`. Mất mạng thì app tự dùng trang giả lập.

---

## Sự cố thường gặp

| Hiện tượng | Cách xử lý |
|---|---|
| Sync báo lỗi Java hoặc "Unsupported class file major version" | Chọn lại Gradle JDK (Bước 3) |
| App báo thiếu `google-services.json` | `git checkout app/google-services.json`, rồi `Build > Clean Project` và chạy lại |
| Đăng nhập báo sai dù đúng mật khẩu | Khách mẫu đã bị đổi mật khẩu; nhờ chủ dự án nạp lại dữ liệu mẫu |
| "Bạn đã nhập sai quá nhiều lần" | Chờ hết thời gian chặn, hoặc xóa dữ liệu ứng dụng trên máy ảo |
| Khách bị khóa do sai Smart OTP | Đăng nhập `officer01`, mở khóa |
| Bản đồ trống hoặc không có đường đi bộ | Thiếu hoặc sai khóa Google, hoặc SHA-1 máy bạn chưa được thêm vào khóa; chỉ đường sẽ dùng đường thẳng ước tính |
| Sửa khóa mà app không đổi | `Build > Rebuild Project` |
| Màn đen khi mở bản đồ trên máy ảo | Dùng máy thật hoặc bật `Graphics: Hardware` |

---

## Việc của chủ dự án (thành viên khác bỏ qua)

**Nạp lại dữ liệu mẫu** (ghi đè toàn bộ dữ liệu và mật khẩu trên Firebase chung, báo nhóm trước khi chạy):
```powershell
cd firebase\seed
npm install
npm run seed
```
Cần `firebase/seed/service-account.json` (khóa admin, **tuyệt đối không commit**). Seed xong, vào `Firestore Database > Rules`, dán lại `firestore.rules` rồi `Publish`. Chi tiết: `firebase/seed/README.md`.

**Test Firestore Rules bằng Emulator** (cần Node 20, JDK 21+ là `jbr` của Android Studio): xem `firebase/rules-test/README.md`.

---

## Quy ước làm việc nhóm

- **Không commit**: `local.properties`, `firebase/seed/service-account.json`, `firebase/seed/seed-data.json`. Trước khi commit chạy `git status` để chắc không lộ file bí mật.
- Mỗi lần làm một màn hình: làm với dữ liệu mẫu, build kiểm tra, rồi mới sang màn tiếp. Commit ngắn, một dòng, tiếng Việt.
- Không hardcode màu và kích thước: dùng `colors.xml` (`mav_<nhóm>_<tên>`), `dimens.xml` (`mav_space_*`, `mav_radius_*`), style `MAV.TextAppearance.*`. Layout phone dọc, dùng dp và sp, nội dung dài phải cuộn được.
- Giao diện tiếng Việt, font Plus Jakarta Sans. Figma: https://www.figma.com/design/JHXA8omuGZISghmzykQA1J/MAV-Bank-UI

## Tài liệu trong `docs/`

| File | Nội dung |
|---|---|
| `MAV Bank Product Definition.md` | sản phẩm và nghiệp vụ |
| `MAV Bank Architecture.md` | kiến trúc, cấu trúc thư mục |
| `MAV Bank Security and Data Model.md` | bảo mật, mô hình dữ liệu |
| `MAV Bank UI Design.md` | hệ thống thiết kế giao diện |
| `TEST_CHECKLIST.md`, `HUONG_DAN_TU_TEST.md`, `KICH_BAN_TEST_HE_THONG.md` | tài khoản mẫu, kịch bản thử |
| `REVIEW_FIGMA_V3_VA_RUBRIC.md`, `RUBRIC_AUDIT.md`, `BACKLOG.md`, `THIRD_PARTY.md` | đối chiếu Figma, rubric, việc tồn đọng, thư viện bên thứ ba |
