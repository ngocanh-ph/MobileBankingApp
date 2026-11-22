# MAV Bank

Ứng dụng ngân hàng trên Android.

## Cách chạy

1. **Cài Android Studio** và mở thư mục dự án `MobileBankingApp` (thư mục có file `settings.gradle.kts`).
2. **Chờ Android Studio tải và đồng bộ Gradle.** Nếu được hỏi, hãy cài Android SDK còn thiếu. Nếu báo lỗi Java, vào **Settings → Build, Execution, Deployment → Build Tools → Gradle** và chọn **Gradle JDK** đi kèm Android Studio (`jbr-21`), rồi đồng bộ lại.
3. **Kiểm tra cấu hình:** dự án cần có `app/google-services.json` (đã có trong Git) và `team.properties` (chứa khóa dịch vụ, **không nằm trong Git**: xin nhóm gửi riêng rồi đặt ở thư mục gốc, cạnh `settings.gradle.kts`; thiếu file thì bản đồ trống, chỉ đường dùng ước tính, nạp tiền dùng cổng giả lập). Android Studio sẽ tự tạo `local.properties` để trỏ đến Android SDK. Cần có Internet để đăng nhập và dùng dữ liệu Firebase.
4. **Chọn thiết bị:** vào **Tools → Device Manager** để tạo máy ảo Android có Google APIs (API 34 trở lên), hoặc cắm điện thoại đã bật **Gỡ lỗi USB**.
5. **Chạy ứng dụng:** chọn thiết bị, chọn cấu hình **app**, rồi bấm **Run ▶**. Lần chạy đầu có thể mất vài phút.

## Tài khoản test

Mật khẩu chung của mọi tài khoản: `Mav@12345`. Khách đăng nhập bằng **số điện thoại**, cán bộ bằng **tên đăng nhập**.

| Vai trò | Đăng nhập | Họ tên | Tài khoản và ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | Khu vực cán bộ: tạo khách, nạp tiền tại quầy, mở khóa |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | Thanh toán `3344345334` (4.055.000 ₫), `7788120944` (1.200.000 ₫), `5588776611` (150.000.000 ₫, để thử giao dịch lớn); tiết kiệm `5566001122` (50 triệu, 6 tháng); khoản vay `9900112233` (850 triệu, trả mỗi tháng) và `9900445566` (120 triệu, trả mỗi 2 tuần) |
| Khách 2 | `0933221100` | Mai Thu Minh | Thanh toán `1122334455` (10.000.000 ₫), tiết kiệm `2200110011` (10 triệu), vay `2200220022` (170 triệu), dùng làm người nhận |
| Khách 3 | `0912345678` | Huỳnh Thị Kiều Vy | Thanh toán `6677889900` (10.000.000 ₫), tiết kiệm `3300110011` (10 triệu), vay `3300220022` (170 triệu), chưa có khuôn mặt |

**Đăng nhập khách lần đầu:**
1. Đăng nhập bằng mật khẩu tạm `Mav@12345`.
2. Màn **Đổi mật khẩu** bắt buộc (không hỏi mật khẩu cũ).
3. Tạo **PIN Smart OTP 6 số** (không dùng PIN yếu như `111111`, `123456`).
4. Vào Trang chủ.

**Lưu ý:**
- Firebase **dùng chung cả nhóm**. Ai đổi mật khẩu một khách thì mật khẩu `Mav@12345` của khách đó hết dùng; hãy báo trong nhóm. 
- Sai mật khẩu 5 lần bị chặn 15 phút trên máy đó. Nhập sai Smart OTP nhiều lần thì khóa khách; cán bộ mở khóa ở `Tra cứu & sửa thông tin > chọn khách > Mở khóa`.
- Muốn thử cùng lúc cán bộ và khách: chạy 2 máy ảo.
- Ngày trong dữ liệu mẫu là ngày cố định lúc nạp: các sổ tiết kiệm 6 tháng đáo hạn 15/11/2026 nên từ 16/11/2026 đã quá hạn (dùng để thử đáo hạn và tất toán). Muốn sổ chưa đáo hạn thì để cán bộ mở sổ mới.
- Đổi ảnh đại diện ở trang Tài khoản thì Trang chủ và màn Đăng nhập (khi đã nhớ người dùng) cũng đổi theo. Ảnh lưu trên máy, không đẩy lên server.

## Chuyển tiền

- **Nội bộ MAV:** nhập số tài khoản nhận, ví dụ Khách 1 chuyển sang `1122334455` (Mai Thu Minh).
- **Liên ngân hàng (mô phỏng Napas, chỉ trừ tiền bên gửi, có phí):**

| Ngân hàng | Số tài khoản | Chủ tài khoản |
|---|---|---|
| Vietcombank (VCB) | `998877665544` | LE THU HA |
| Vietcombank (VCB) | `007100123456` | TRAN THI BINH |
| Techcombank (TCB) | `01234567890` | NGUYEN VAN NAM |
| MB Bank (MB) | `556677889900` | PHAM KHANH LINH |

- Số tài khoản không có trong danh sách trên báo "Không tìm thấy tài khoản".
- **Cần quét khuôn mặt:** chuyển trên 10 triệu một lần, hoặc tổng trên 20 triệu một ngày, hoặc thiết bị mới. Dùng tài khoản `5588776611` (150 triệu) của Khách 1 để thử. Khuôn mặt mẫu chưa khớp ai, nên trước đó cán bộ phải đăng ký mặt của bạn cho Khách 1 (`Tra cứu khách > Đăng ký lại khuôn mặt`).

## Thanh toán hóa đơn điện, nước

`Tiện ích > Điện` hoặc `Nước`, nhập **mã khách hàng**, tra cứu rồi thanh toán bằng Smart OTP. Mỗi mã chỉ thanh toán được một lần, lần hai báo "đã thanh toán".

| Loại | Mã khách hàng | Khách | Kỳ | Số tiền |
|---|---|---|---|---|
| Điện (EVN) | `PE0123456789` | Phạm Ngọc Anh | 09/2026 | 842.000 ₫ |
| Điện (EVN) | `PE0987654321` | Mai Thu Minh | 09/2026 | 1.260.500 ₫ |
| Điện (EVN) | `PE0555000111` | Huỳnh Thị Kiều Vy | 09/2026 | 478.300 ₫ |
| Nước (SAWACO) | `WA0123456789` | Phạm Ngọc Anh | 09/2026 | 215.000 ₫ |
| Nước (SAWACO) | `WA0777888999` | Võ Quốc Bảo | 09/2026 | 138.600 ₫ |

Mã lạ báo "không tìm thấy". Chọn nhầm loại (mã điện ở màn nước) cũng báo không tìm thấy.

## Các tiện ích khác

**Nạp điện thoại:** chọn nhà mạng (Viettel, Vinaphone, Mobifone), nhập số điện thoại 10 số bắt đầu bằng `0` (ví dụ `0901234567`), chọn mệnh giá 10.000 / 20.000 / 50.000 / 100.000 / 200.000 / 500.000 ₫.

**Thanh toán đơn hàng mua sắm:** chọn đúng sàn rồi nhập mã đơn. Mỗi mã thanh toán một lần.

| Sàn | Mã đơn | Người bán | Số tiền |
|---|---|---|---|
| Shopee | `SPX2610278841` | ABC Store | 590.000 ₫ |
| Shopee | `SPX2610270002` | Fashion House | 349.000 ₫ |
| Lazada | `LZD8800123456` | Gia Dụng Xanh | 1.250.000 ₫ |
| Lazada | `LZD8800654321` | Tech Zone | 2.490.000 ₫ |
| Tiki | `TKI7700112233` | Nhà Sách Phương Nam | 215.000 ₫ |
| Tiki | `TKI7700445566` | Tiki Trading | 830.000 ₫ |

**Vé xem phim, vé máy bay, khách sạn:** không cần mã, chọn phim / chuyến bay / khách sạn có sẵn trong app (phim: chọn suất và ghế liên tiếp). Màn thành công hiện mã vé hoặc mã đơn.

**Nạp tiền vào tài khoản (VNPay):**

Vào bằng nút tròn trắng có logo VNPay ở giữa thanh nav dưới, hoặc Nhận tiền → "Nạp qua VNPay". Tiền được nạp vào tài khoản thanh toán đang chọn.

1. Nhập số tiền (10.000 đến 50.000.000 ₫) hoặc chọn mệnh giá nhanh, bấm **Tiếp tục**.
2. Xác thực Smart OTP. Trên 10 triệu thì phải quét thêm khuôn mặt.
3. Trang thanh toán VNPay mở ra, thanh toán theo một trong hai chế độ bên dưới.
4. Thanh toán xong app tự quay về, báo thành công và số dư được cộng. Đóng trang giữa chừng hoặc thanh toán thất bại thì không cộng.

*Chế độ mặc định (giả lập):* trang VNPay giả lập hiện ra, nhập OTP `123456`.

*Chế độ VNPay sandbox thật:* thêm dòng `USE_VNPAY_SANDBOX=true` vào `local.properties` (cùng `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET` do VNPay cấp, xem `local.properties.example`), rồi build lại. Trên trang VNPay app mở thẳng form thẻ **NCB**, nhập:

| Trường | Giá trị |
|---|---|
| Số thẻ | `9704198526191432198` |
| Tên chủ thẻ | `NGUYEN VAN A` |
| Ngày phát hành | `07/15` |
| OTP | `123456` |

Giao dịch cũng hiện trong trang quản trị VNPay (Danh sách giao dịch). Mất mạng thì app tự quay về trang giả lập.

## Chatbot trợ lý MAV

Mở từ Trang chủ. Chatbot hoạt động 2 lớp:

1. **Lớp luật (luôn chạy, không cần mạng):** hiểu số dư, giao dịch gần đây (kể cả "tháng này"), hạn mức, chuyển tiền, nạp điện thoại, hóa đơn, chi nhánh gần nhất, lãi suất tiết kiệm, khoản vay, vé máy bay, vé phim, khách sạn, đơn hàng Shopee/Lazada/Tiki. Mỗi câu trả lời có nút dẫn thẳng tới màn tương ứng.
2. **Lớp Gemini (tùy chọn):** khi lớp luật không hiểu thì nhờ Gemini phân loại ý định (ví dụ "tháng rồi mình xài hết bao nhiêu"). Gemini chỉ chọn ý định, không thấy dữ liệu tài khoản; câu gửi đi đã che mọi chữ số. Dùng gói **miễn phí**, không cần thẻ.

**Bật lớp Gemini:**
1. Vào aistudio.google.com/apikey, đăng nhập Google và tạo API key.
2. Thêm vào `local.properties` (key riêng của từng máy, không đặt ở `team.properties` dùng chung): `GEMINI_API_KEY=...` (mẫu ở `local.properties.example`). Đổi model nếu cần bằng `GEMINI_MODEL` (mặc định `gemini-3.5-flash-lite`).
3. Build lại app (nút Run).

Thiếu key, mất mạng hoặc hết hạn mức thì chatbot vẫn chạy bằng luật, câu lạ trả lời "Mình chưa hiểu ý bạn lắm" kèm gợi ý.

## Nạp lại dữ liệu mẫu lên Firebase

Chỉ cần khi dữ liệu mẫu bị đổi hoặc mật khẩu khách mẫu đã bị đổi. Cần `firebase/seed/service-account.json` (không commit), xem `firebase/seed/README.md`. Lưu ý lệnh nạp chạy `node seed.mjs` trong thư mục `firebase/seed` và ghi đè số dư, mật khẩu mẫu của mọi tài khoản.

Danh sách đầy đủ các kịch bản thử nằm ở `docs/KICH_BAN_TEST_HE_THONG.md`.

## Tạo APK (tùy chọn)

Trong PowerShell, tại thư mục dự án, chạy:

```powershell
.\gradlew.bat assembleDebug
```

File APK nằm tại `app\build\outputs\apk\debug\app-debug.apk`.
