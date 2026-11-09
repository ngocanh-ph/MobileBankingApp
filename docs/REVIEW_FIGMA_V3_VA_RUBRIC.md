# Review code so với Figma V3 và rubric chấm điểm

Ngày review: 05/11/2026. Nhánh: `main`. Nguồn đối chiếu:
- Figma `MAV Bank UI`, page `0:1`, các section `V3 · 01` đến `V3 · 07` (khoảng 100 frame, bỏ qua V2 theo quyết định đã chốt).
- Đề `FinalProject_2026_2027` và rubric `Marking (1).xlsx`.
- 3 file yêu cầu sửa của chủ dự án: `docs/Fix/Login hệ thống.docx`, `Role Khách.docx`, `Role office.docx` (thư mục `Final/docs/Fix`, ngoài repo).
- Bản rà soát đề trước đó: `Final/docs/Report/MAV_Bank_RaSoat_De_v2.xlsx`.

## 0. Phạm vi và độ tin cậy

Đây là review **tĩnh**: đọc nav graph, 97 layout XML, strings, Java, manifest, firestore.rules và đối chiếu với metadata + ảnh Figma. **Chưa chạy app, chưa build, chưa test trên 3 cỡ màn hình.**

Mức tin cậy ghi theo từng dòng:
- **[Chắc]**: đã thấy trực tiếp trong code (layout/class có hoặc không có).
- **[Suy ra]**: suy từ text layout, tên class; cần mở app xác nhận.

Kết luận chung: code đang ở trạng thái **trước các yêu cầu sửa của Figma V3**. Phần nghiệp vụ lõi (chuyển tiền, hạn mức, sinh trắc theo ngưỡng, Smart OTP, bản đồ, chatbot rule-based, 89 file test) đã vững. Phần lệch nằm ở UI V3 và ba luồng mới: **khách tự đăng ký khuôn mặt + cài đặt bảo mật**, **chuyển tiền thiết kế lại**, **officer đơn giản hóa + hồ sơ + nạp/rút quầy**.

---

## 1. Rubric: điểm đang có và điểm đang mất

| Tiêu chí | Điểm | Tình trạng | Việc cần làm để đạt tối đa |
|---|---|---|---|
| Architecture | 1 | Tài liệu đã bị xoá khỏi repo (git status: `D docs/MAV Bank Architecture.md`...) | Khôi phục hoặc viết lại, có giải thích **vì sao** chọn MVVM+UseCase+Repository, ServiceLocator, Firebase, osmdroid/ORS |
| Class diagrams | 1 | **`Final/docs/Diagram` đang trống** [Chắc] | Vẽ class diagram theo tầng (model, usecase, repository, rule) có quan hệ. Đây là mục dễ mất điểm nhất |
| UI | 1 | Cần khớp V3 để đạt mức "đẹp, chuyên nghiệp" | Xử lý mục 3 |
| Database design | 1 | `firestore.rules` có 17 collection nhưng doc mô tả đã bị xoá | Viết lại ER (users, accounts, transactions, installments, kyc, devices, beneficiaries, interestRates, policy, branches, banks, notifications, orders, auditLogs, accountDirectory, refCodes) |
| User profiles | 1 | Thiếu hồ sơ officer, thiếu khách tự đăng ký mặt | Mục 3.6, 3.12, 3.13 |
| Security | 1 | Có Smart OTP, BiometricRule, lockout. Lệch V3: FaceID toggle, PIN reset bằng mặt | Mục 3.6 và 3.7 |
| Account management | 0.5 | Đủ 3 loại TK, lãi/tháng, trả kỳ | Chỉnh UI theo V3 (3 tab danh sách) |
| Transaction management | 1 | Logic đủ. UI chuyển tiền chưa theo V3. VNPay sandbox phụ thuộc key | Mục 3.8 |
| Utilities | 0.5 | Có đủ. Dữ liệu mock trong RAM | Mục 3.10 |
| Navigation | 0.5 | Có osmdroid + ORS. Từng màn đen trên emulator, chưa kiểm lại | Mục 3.11 |
| Chatbot | 0.5 | Rule-based 9 ý định, có link | Mục 3.11 |
| Báo cáo, demo | 1 | Chưa thấy báo cáo/mẫu Khoa trong repo | Ngoài code, cần kế hoạch |

Ngoài rubric nhưng **đề yêu cầu**: demo video, báo cáo có use case + ER + class + solution diagram. Chưa thấy bằng chứng nào trong repo. Deploy Google Play: **giảng viên xác nhận không cần** (05/11/2026), báo cáo ghi rõ và nộp APK.

**Quyết định đã chốt 05/11/2026**: sửa code theo từng bước; officer theo Figma V3 (tạo khách 3 bước, tự sinh TK thanh toán, tiết kiệm/vay mở riêng); khôi phục `docs/` từ git rồi cập nhật theo V3.

---

## 2. Quy ước dự án đang bị vi phạm [Chắc]

| # | Vấn đề | Bằng chứng | Cách sửa |
|---|---|---|---|
| Q1 | Không khóa phone dọc | `AndroidManifest.xml` không có `screenOrientation` | Thêm `android:screenOrientation="portrait"` |
| Q2 | `allowBackup="true"` | Manifest dòng 19. Secret bọc Keystore nằm trong SharedPreferences; restore sang máy mới làm Smart OTP hỏng | Đổi thành `false` |
| Q3 | Hardcode màu | `drawable/bg_hotel_banner_overlay.xml` (`#263D0CA6`, `#8C3D0CA6`) | Đưa vào `colors.xml` dạng `mav_*` |
| Q4 | Đặt width/height cố định | **204 chỗ** `android:layout_width/height="…dp"` trong layout | Rà từng chỗ: icon 24dp chấp nhận được, container lớn phải đổi sang `0dp`/guideline/`match_parent` |
| Q5 | `isSimulateNewDevice()` không bọc `BuildConfig.DEBUG` | `ServiceLocator.java:546` | `() -> BuildConfig.DEBUG && debugSettings().isSimulateNewDevice()` |
| Q6 | Tên `Mock*` gây hiểu nhầm | `MockPaymentGateway`, `MockVnPayServer`, `MockTransferFaultInjector`, `MockOtpVerifier` | Đổi tên (chưa làm, chờ quyết định) |
| Q7 | Chưa có bằng chứng test 3 cỡ màn hình | CLAUDE.md yêu cầu mỗi màn | Lập checklist test Pixel 4a / Medium Phone / Pixel 8 Pro |

Gợi ý OTP `123456`: `SmartOtpFragment.java:106` và `:145` đã bọc `BuildConfig.DEBUG`. Mục "KIỂM LẠI" của bản rà soát cũ **đã ổn**.

---

## 3. Chưa khớp theo chức năng

Ký hiệu: **P0** = ảnh hưởng điểm rubric hoặc logic bảo mật; **P1** = lệch Figma rõ; **P2** = tinh chỉnh.

### 3.1 Đăng nhập (V3 · 01: Splash, Đã nhớ, Lần đầu)

Code: `SplashFragment`, `LoginFragment`, `fragment_login.xml` (có "Đổi tài khoản", ghi nhớ SĐT) [Chắc].

| # | Lệch | Mức |
|---|---|---|
| 3.1.1 | Yêu cầu `Login hệ thống.docx`: nếu **chưa đăng ký khuôn mặt** mà bấm nút quét khuôn mặt thì toast "Bạn vui lòng đăng ký khuôn mặt ở tài khoản". Cần xác nhận LoginFragment có nhánh này | P1 [Suy ra] |
| 3.1.2 | Ô đăng nhập còn chữ CCCD theo bản rà soát cũ, nhưng layout hiện chỉ ghi "Số điện thoại". Kiểm lại strings | P2 |
| 3.1.3 | "Quên mật khẩu" chỉ giả lập. Figma V3 không có màn quên mật khẩu, nên ghi rõ "cán bộ đặt lại tại quầy" | P2 |

### 3.2 Trang chủ khách (232:1466, 290:2058)

Code: `HomeFragment`, `fragment_home.xml`. Ảnh Figma: hero có chuông thông báo (chấm đỏ), tên khách, số TK kèm mũi tên `>`, 2 nút Nạp tiền / Chuyển tiền, lưới tiện ích **8 ô** (Tiền điện, Tiền nước, Nạp ĐT, Máy bay, Vé phim, Khách sạn, Đơn hàng, **Bản đồ**), khối "Hỗ trợ 24/7".

| # | Lệch | Mức |
|---|---|---|
| 3.2.1 | **Chưa có chuông thông báo** trên hero. `HomeViewModel` đã nhận `NotificationRepository` nhưng `HomeFragment` và layout không có icon bell, không có màn danh sách thông báo (trừ tiền, nhận tiền...) | P0 [Chắc] |
| 3.2.2 | Hero phải **ẩn số dư**, chỉ hiện nhãn "Tài khoản thanh toán" + số TK + mũi tên. Code hiện thẻ số dư kiểu cũ (`view_account_card`, nút eye) | P1 [Suy ra] |
| 3.2.3 | Mũi tên cạnh số TK phải mở màn danh sách TK (3 tab). Chưa có | P1 |
| 3.2.4 | Lưới tiện ích có **7** `IconTileView`, Figma 8 ô. Thiếu ô "Bản đồ" | P1 [Chắc] |
| 3.2.5 | Shortcut "Chi nhánh gần nhất" đang là **hàng riêng** (`HomeFragment.java:213-217`). Yêu cầu: gộp vào tiện ích với tên "Bản đồ", bỏ hàng riêng | P1 [Chắc] |
| 3.2.6 | Khối "Tài khoản của tôi" + "Xem tất cả" ở body không có trong Figma (nằm trong màn danh sách TK) | P2 |
| 3.2.7 | Dialog đăng xuất khớp text ("Đăng xuất?", "Bạn cần đăng nhập lại để tiếp tục.") | OK |

### 3.3 Danh sách tài khoản (232:1629, 342:2189, 342:2227)

Code: `AccountListFragment`, `fragment_account_list.xml`: tiêu đề "Tài khoản", mô tả "3 loại tài khoản của bạn", một RecyclerView [Chắc].

| # | Lệch | Mức |
|---|---|---|
| 3.3.1 | Figma có **3 tab/nhóm**: Thanh toán, Tiết kiệm, Tiền vay. Code là một danh sách gộp | P1 |
| 3.3.2 | Thẻ mỗi loại hiển thị khác nhau: thanh toán (số dư khả dụng), tiết kiệm ("Lãi 5,5%/năm · ≈ 458.333 ₫/tháng"), vay ("Phải trả 6.333.000 ₫ mỗi tháng"). Cần so lại `item_account.xml` với 3 biến thể | P1 [Suy ra] |
| 3.3.3 | Danh sách phải hỗ trợ **nhiều TK thanh toán** (mẫu "Tài khoản thanh toán 2") | P1 |

### 3.4 Chi tiết tài khoản, tiết kiệm, khoản vay, lịch sử (232:1758, 1913, 2009, 2105)

| # | Lệch | Mức |
|---|---|---|
| 3.4.1 | Chi tiết tiết kiệm: có bảng tháng, "Tất toán trước hạn". Figma V3 bổ sung "Lợi nhuận mỗi tháng ≈ 458.333 ₫" và "Ngày gửi / Đáo hạn". Kiểm `fragment_saving_detail.xml` có đủ 4 `InfoRowView` + 1 dòng lợi nhuận | P2 [Suy ra] |
| 3.4.2 | Chi tiết vay: có "Mỗi tháng / Mỗi 2 tuần", lịch trả nợ. Đủ yêu cầu đề. Kiểm định dạng cột "2,58tr" (triệu) | P2 |
| 3.4.3 | Lịch sử: có biểu đồ 6 tháng, lọc, StatCard. Khớp. Chưa phân trang | P2 |
| 3.4.4 | Chi tiết TK thanh toán còn nút "Nạp tiền", "Rút tiền". Xem mục 3.9 | P1 |

### 3.5 Thông tin cá nhân khách (232:2209, 2341, Group 15/16, 17/18)

Code: `ProfileFragment`, `fragment_profile.xml`: có 3 `TextInputLayout` sửa tại chỗ (SĐT, email, địa chỉ), nút "Lưu thay đổi", 1 switch "Đăng nhập sinh trắc học", "Đổi mật khẩu" [Chắc].

| # | Lệch | Mức |
|---|---|---|
| 3.5.1 | Figma: thông tin hiển thị dạng dòng chỉ-đọc; **chỉ Email và Địa chỉ có icon cây bút**, bấm mở **popup** sửa ("Sửa email", "Sửa địa chỉ"). Code đang là form sửa trực tiếp + nút lưu | P0 |
| 3.5.2 | Họ tên, CCCD, ngày sinh, SĐT là "Do ngân hàng quản lý" (không sửa). Code cho nhập ô SĐT (có `TextInputLayout`) | P1 |
| 3.5.3 | Ghi chú "Bấm biểu tượng bút để sửa. Thay đổi cần xác thực Smart OTP." Code ghi "Thay đổi cần xác thực OTP" | P2 |
| 3.5.4 | Địa chỉ phải dùng **picker Tỉnh/Thành → Phường/Xã + số nhà** (Group 17/18). Code không có picker nào (chỉ có trong Flight/Hotel) | P1 [Chắc] |
| 3.5.5 | Thiếu nhóm **"Cài đặt An toàn – Bảo mật"** gồm: Đổi mật khẩu, Cài đặt xác thực giao dịch, Cài đặt đăng nhập. Hiện chỉ có 1 switch và 1 dòng đổi mật khẩu | P0 |
| 3.5.6 | Đổi mật khẩu: Figma có thanh độ mạnh "Mật khẩu khá mạnh", quy tắc "Từ 8 đến 20 ký tự". Code ghi "Tối thiểu 8 ký tự". Khớp `PasswordPolicy`? | P1 [Suy ra] |

### 3.6 Bảo mật, FaceID, Smart OTP (V3 · 07, Group 5 đến 14)

Code: có `SmartOtpSetupFragment`, `SmartOtpManager`, nav `profileSmartOtpFragment`, `FaceVerifyFragment`, `ReEnrollScanFragment` (**dành cho officer**) [Chắc].

| # | Lệch | Mức |
|---|---|---|
| 3.6.1 | **Không có chuỗi "FaceID" nào trong code** [Chắc]. Thiếu màn **Cài đặt xác thực giao dịch** (2 dòng: FaceID, Smart OTP) | P0 |
| 3.6.2 | Bật FaceID: nếu đã có mặt thì giao dịch mặc định xác nhận bằng mặt (vẫn cho chuyển sang Smart OTP); tắt thì về Smart OTP. Cần cờ cấu hình + sửa `AuthRequirement`/`AuthStepFragment` | P0 |
| 3.6.3 | **Khách tự đăng ký khuôn mặt** (Group 10, 346:2368, 397:2820). Code chỉ có luồng officer quét mặt cho khách (`ReEnrollScanFragment`, `EkycFragment`) | P0 |
| 3.6.4 | Trạng thái quyền đăng ký: Figma có 3 màn: "Bạn chưa đăng ký khuôn mặt" (Group 6), "Chưa thể đăng ký khuôn mặt" khi cán bộ chưa mở quyền (Group 7), "Đang chờ bạn đăng ký" (397:2820). Cần field quyền trong `kyc/{uid}` và `firestore.rules` | P0 |
| 3.6.5 | Quên PIN Smart OTP: xác thực mặt đã đăng ký rồi đặt PIN mới (Group 9, 11, 13). Code có `forgotPin` ở `AuthViewModel`/`SmartOtpSetupFragment` nhưng **không đi qua xác thực mặt** [Suy ra] | P0 |
| 3.6.6 | Màn "Smart OTP" trong cài đặt: trạng thái "Đã kích hoạt", "Đổi mã PIN" (nhập PIN cũ), mục "Lưu ý" 3 gạch đầu dòng (Group 12). `SmartOtpManager` có `changePin`, chưa có UI | P1 |
| 3.6.7 | Cài đặt đăng nhập (Group 14): switch "Đăng nhập bằng sinh trắc học thiết bị", "Ghi nhớ số điện thoại, không lưu mật khẩu". Code chỉ có switch thứ nhất | P1 |
| 3.6.8 | Nếu **chưa đăng ký mặt** mà chạm FaceID hoặc quên PIN: đưa sang luồng tự đăng ký, không dùng luồng officer | P0 |

Quyết định cũ trong memory (`Mô hình đăng ký khuôn mặt`): khách tự quét, cán bộ cấp quyền, giao dịch lớn bắt buộc mặt. Figma V3 đã áp, **code chưa**. Mục 3.6 là cụm việc lớn nhất.

### 3.7 Xác thực giao dịch (368:2743, 369:2826, 233:2332, 233:2380, 266:1621, 268:1683/1749, 268:1884, 347:2790)

Code: `fragment_confirm.xml`, `fragment_smart_otp.xml`, `fragment_face_verify.xml`, `OtpInputView`.

| # | Lệch | Mức |
|---|---|---|
| 3.7.1 | Nhãn: Figma "Nhập PIN Smart OTP / PIN bảo vệ mã xác nhận trên thiết bị này", code "Nhập mã Smart OTP / Nhập mã PIN 6 số của bạn". Đồng bộ chữ | P2 |
| 3.7.2 | Figma có màn **Xác nhận Smart OTP** hiển thị mã 6 số + "Đếm ngược OTP" + "Chi tiết Smart OTP". Code chỉ có ô nhập PIN | P1 [Suy ra] |
| 3.7.3 | Sai mã: "Sai mã, còn 2 lần thử". Kiểm `OtpAttempts` hiển thị số lần còn lại | P2 |
| 3.7.4 | Quét mặt: "Khớp" và "Không khớp, còn 2 lần thử", bước "Phát hiện người thật / Chớp mắt / Khớp hồ sơ khuôn mặt". Code có chớp mắt, quay trái. Figma xác thực dùng "Chớp mắt"; đăng ký dùng "Quay đầu theo hướng dẫn" | P1 |
| 3.7.5 | Giao dịch lớn khi **chưa có mặt**: popup "Cần đăng ký khuôn mặt" (347:2790). Chưa có. Cần chặn giao dịch >10tr hoặc thiết bị mới | P0 |
| 3.7.6 | Rút tiết kiệm trên 10 triệu: "Trên 10 triệu cần quét khuôn mặt" (268:1884) | P1 |
| 3.7.7 | Luật sinh trắc (>10tr/lần, >20tr/ngày, thiết bị mới) đã đúng `BiometricRule`, đúng CLAUDE.md | OK |

### 3.8 Chuyển tiền (264:1601, 233:2143, 233:2197, 270:1748-1781, 275:1833, 233:2262, 233:2438/2473)

Code: `TransferFormFragment` (293 dòng layout): hai chip "Cùng ngân hàng" / "Ngân hàng khác", ô số TK, số tiền, nội dung [Chắc].

| # | Lệch | Mức |
|---|---|---|
| 3.8.1 | **Bỏ** thanh chip Cùng/Khác ngân hàng. Mặc định ngân hàng thụ hưởng = MAV Bank, mô tả "Ngân hàng MAV"; icon mũi tên xuống mở `BankPickerFragment` | P0 |
| 3.8.2 | Thêm **switch "Cùng chủ"** (mặc định tắt). Bật thì hiện chọn TK thụ hưởng của chính khách. Chưa có (grep `Cùng chủ|sameOwner` trống) | P0 [Chắc] |
| 3.8.3 | **Danh bạ thụ hưởng** (hiện avatar chữ + tên + ngân hàng·số TK). `BeneficiaryBook` đã có ở domain nhưng layout form không có danh sách | P0 |
| 3.8.4 | Luồng: chọn từ danh bạ thì **sang thẳng** màn thông tin chuyển tiền; nhập số TK thì có nút "Tiếp tục". Code luôn qua form + "Tiếp tục" | P1 |
| 3.8.5 | **Xóa** các dòng cố định: "Số tài khoản MAV Bank gồm đúng 10 số" (chỉ hiện khi bấm Tiếp tục mà thiếu), "Miễn phí nội bộ", "Ngân hàng của bạn", "Phí từ 1.100đ Tối đa 50000000" kèm tính năng liên quan | P1 |
| 3.8.6 | Ô số tiền tự chèn dấu chấm (5.000.000). Có `MoneyTextWatcher`, cần xác nhận áp cho ô này | P2 [Suy ra] |
| 3.8.7 | Màn thông tin chuyển tiền mới: TK nguồn + số dư, người nhận, số tiền, "Bằng chữ", nội dung + đếm ký tự, lưu ý phí. Code chưa có "Bằng chữ" | P1 |
| 3.8.8 | QR: đã bỏ cùng tính năng quét QR (xem bước 7d) | Đã bỏ |
| 3.8.9 | Màn xác nhận V3 chia bảng chi tiết (TK nguồn, người nhận, TK, ngân hàng, hình thức, phí, số tiền, nội dung, tổng trừ) và nhắc "không hoàn tiền". Code có 7 `InfoRowView` nhưng thiếu "Hình thức" và nhắc nhở | P2 |
| 3.8.10 | Tích hợp VNPay: sandbox chạy khi điền `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`; thiếu thì rơi về mock. Cần điền key + chạy thử trước khi demo | P1 |

### 3.9 Rút tiền, nạp tiền

Figma V3 không còn "Rút tiền ATM" của khách. Thay vào đó:
- Khách: **Rút từ tiết kiệm** về TK thanh toán (233:2079, 347:2665, 268:1817/1852).
- Officer: **Nạp / rút tiền tại quầy** (350:2843).

Code: `WithdrawFragment` (rút khỏi TK, kiểu mô phỏng ATM) và `VnPayFragment` (nạp). Nav graph có `savingDetailFragment`, `withdrawFragment`.

| # | Lệch | Mức |
|---|---|---|
| 3.9.1 | Rút tiết kiệm → TK thanh toán chưa khớp màn Figma (chọn TK nhận, loại sổ, số dư tiết kiệm). Code chỉ có rút từ TK đang chọn | P0 |
| 3.9.2 | Màn thành công/thất bại riêng cho "Chuyển về thanh toán" (tiêu đề, "Từ sổ tiết kiệm", "Về tài khoản") | P1 |
| 3.9.3 | Officer nạp/rút quầy: chưa có màn. `TransactionService.withdraw` (bản cán bộ) không ai gọi; cán bộ nạp/giải ngân đang đi `AuthMethod.OFFICER`, không qua OTP, vi phạm "mọi giao dịch qua 2FA" | P0 |

### 3.10 Tiện ích (V3 · 04)

| # | Lệch | Mức |
|---|---|---|
| 3.10.1 | Danh sách tiện ích: Figma có thẻ "Sắp đến hạn · 05/11, Tiền điện tháng 10, 850.000 ₫" và dòng **Bản đồ**. Code đã có phần lớn nhãn, thiếu thẻ "Sắp đến hạn" [Suy ra] | P1 |
| 3.10.2 | Thanh toán hóa đơn: thêm "Chủ hộ"; "Kỳ cước: Tháng 10/2026". Mã mẫu chỉ trả được 1 lần/phiên (`MockBillProvider`) | P1 |
| 3.10.3 | Vé máy bay: Figma có danh sách chuyến + **Tổng 2 chặng** khi khứ hồi (283:1912) và màn xác nhận có Chuyến đi / Chuyến về. Code có `FlightFragment` + `item_flight_option`. Kiểm tổng 2 chặng | P1 |
| 3.10.4 | Vé phim: tab Đang chiếu/Sắp chiếu, đếm "35 phim từ 12 rạp", chọn rạp, chọn ghế, tổng tiền. Có đủ màn; cần so chi tiết text phụ ("Khởi chiếu", T13...) | P2 |
| 3.10.5 | Khách sạn: tóm tắt "T4 28/10 → T5 29/10 · 1 đêm", "1 phòng · 2 người lớn" | P2 |
| 3.10.6 | Thiếu màn **Đơn/vé đã mua** (`OrderRepository.findByOwner` có sẵn) | P2 |
| 3.10.7 | Tồn kho vé mock trong RAM, mất khi tắt app. Nêu rõ là mô phỏng khi demo | P2 |

### 3.11 Bản đồ và chatbot (V3 · 05)

| # | Lệch | Mức |
|---|---|---|
| 3.11.1 | Bản đồ: từng đen màn trên emulator, chưa kiểm lại. **Phải test máy thật** trước demo | P0 |
| 3.11.2 | Đường đi bộ: cần `ORS_API_KEY` thật. Lỗi thì rơi về đường thẳng ×1,3 (nhãn "Đang dùng ước tính"). Demo phải chạy bằng key thật | P0 |
| 3.11.3 | Danh sách chi nhánh Figma: tên + địa chỉ + "Mở đến 17:00" + khoảng cách "0,4 km". Kiểm `item_branch.xml` có giờ mở cửa | P2 |
| 3.11.4 | Chatbot: Figma có 3 mẫu hội thoại (chi tiêu tháng, nạp điện thoại, tiền điện) kèm nút link. Code có 9 ý định, nhưng thiếu ý định hạn mức, Smart OTP, mở sổ, "tháng trước"; không bắt số tiền/kỳ hạn | P1 |
| 3.11.5 | Tiêu đề màn: Figma "Trợ lý AI", code "Trợ lý MAV" | P2 |

### 3.12 Officer: trang chủ, hồ sơ, đăng xuất (236:2750, 289:2021, 350:2901)

Code: `OfficerHomeFragment`, `fragment_officer_home.xml` (136 dòng; chỉ có "Chào buổi tối!", "CN Quận 7 · Mã CB 00128", "Officer", các hàng điều hướng) [Chắc].

| # | Lệch | Mức |
|---|---|---|
| 3.12.1 | "Mã CB 00128" đổi thành **"Mã nhân viên: 00128"**; chi nhánh Figma "CN Tân Hưng" (code ghi "CN Quận 7") | P1 [Chắc] |
| 3.12.2 | Thiếu **nền gradient** giống khách cho toàn bộ role officer | P1 |
| 3.12.3 | Thiếu khối thống kê "3 Khách mới · 5 TK mới mở · 1 Khoản vay mới" | P1 |
| 3.12.4 | Mô tả các thẻ chức năng khác Figma (ví dụ "Tạo khách hàng mới / Thông tin, CCCD, tài khoản", "Nạp / rút tiền tại quầy / Tiền mặt, xác thực Smart OTP") | P2 |
| 3.12.5 | **Thiếu hồ sơ officer** (350:2901): họ tên, mã NV, chi nhánh, SĐT, email, địa chỉ có bút sửa, đổi mật khẩu, "Mọi thay đổi được ghi nhật ký". Chưa có fragment | P0 [Chắc] |

### 3.13 Officer: tạo khách, eKYC, mở TK, vay, tra cứu, lãi suất (236:2837 đến 236:3305, 349:2969, 350:2742)

| # | Lệch | Mức |
|---|---|---|
| 3.13.1 | Số bước: code "Bước 1/2" + "Bước 2/2 · CCCD và khuôn mặt". Figma **3 bước**: 1/3 thông tin, 2/3 CCCD, 3/3 TK thanh toán mặc định. **Khuôn mặt không còn là bước của officer** (khách tự quét) | P0 |
| 3.13.2 | Địa chỉ: tách 3 trường Tỉnh/Thành (picker có search, bắt buộc), Phường/Xã (phụ thuộc tỉnh, khóa đến khi chọn tỉnh, bắt buộc), Số nhà/tên đường (tùy chọn). Hiện là 1 ô text tự do | P0 |
| 3.13.3 | Nút "Tiếp tục: eKYC" đổi thành "Tiếp tục"; "Hoàn tất eKYC" thành "Hoàn tất" | P2 [Chắc] |
| 3.13.4 | Tách CCCD và khuôn mặt thành 2 trang. Bước 2 chỉ còn CCCD (hai mặt) | P0 |
| 3.13.5 | Xóa phần quay đầu phải, giữ lời hướng dẫn "Hãy quay đầu sang phải". Xóa câu "Khách làm theo hướng dẫn... vector đặc trưng..." (hiện nằm ở `fragment_re_enroll_scan.xml`) | P1 [Chắc] |
| 3.13.6 | Màn thành công: xóa dòng "Hồ sơ eKYC đã xác minh. Đưa thông tin đăng nhập tạm...". Thay bằng bảng: Khách hàng, CIF, Tên đăng nhập, Mật khẩu tạm, CCCD đã xác minh, TK thanh toán, Khuôn mặt "Khách tự đăng ký" | P1 |
| 3.13.7 | **Flow lệch hiểu**: sau tạo khách, về tổng quan thì khách chưa có TK; phải qua "Mở tài khoản". Figma V3 giải bằng bước 3/3 tự mở TK thanh toán mặc định ("Tự sinh khi hoàn tất", hạn mức 50.000.000 ₫/lần) và ghi chú "mở thêm ở mục Mở tài khoản". Code chưa có bước này | P0 |
| 3.13.8 | Chọn khách (Mở tài khoản, Tạo vay): chủ dự án báo **"chọn khách không được dù đã có danh sách"** → có thể là bug. Figma có màn "Chọn khách hàng" (350:2742, 2 kết quả, nhãn "Chưa có khuôn mặt"). Code chưa có màn này, `OfficerCustomerCardView` chỉ hiển thị | P0 [Chắc] |
| 3.13.9 | Mở TK: bỏ dòng "Tài khoản đã sẵn sàng, khách hàng thấy ngay trong ứng dụng" ở màn thành công. Figma: loại TK, kỳ hạn, "Lãi suất áp dụng 5,5%/năm", "Lãi ước tính mỗi tháng", "Ngày đáo hạn" | P1 |
| 3.13.10 | Tạo vay: thêm "Số tiền phải trả mỗi kỳ ≈ 6.333.000 ₫", "120 kỳ · Lãi ≈ 259,96 triệu" | P2 |
| 3.13.11 | Tra cứu khách: Figma hiển thị "Tìm thấy 2 khách hàng", SĐT che `0901 *** 567 · CIF 100245`, nhãn trạng thái. Code `fragment_customer_lookup` + `item_customer_lookup` có khung tương tự | P2 [Suy ra] |
| 3.13.12 | Sửa thông tin khách: Figma thêm trạng thái "Khuôn mặt: Đã đăng ký", **"Quyền đăng ký khuôn mặt: Đang đóng"** (nút mở quyền), "Trạng thái tài khoản". Code có khóa/mở khóa nhưng **không có điều khiển quyền đăng ký mặt** | P0 |
| 3.13.13 | Lãi suất: đổi 2 câu theo yêu cầu: `ℹ Chỉ áp dụng cho sổ mở sau khi lưu. Sổ đang gửi giữ lãi suất đã chốt.` và `⚠ Khách có sổ tiết kiệm sẽ nhận thông báo đổi lãi suất.` (hiện còn câu dài, kèm "ghi nhật ký kiểm toán") | P2 [Chắc] |
| 3.13.14 | Sau tạo khách / quy trình tách "tạo khách" và "mở TK/vay": chủ dự án hỏi vì sao tách và vì sao 3 loại TK là loại riêng. Cần chốt (câu hỏi 2) | P0 |

---

## 4. Thứ tự đề xuất (nếu được làm)

Mỗi bước là một màn/cụm, có diff xem trước, build rồi mới sang bước sau (theo CLAUDE.md):

1. **Nền kỹ thuật nhanh**: Q1, Q2, Q3, Q5 (vài dòng, không đổi hành vi).
2. **Khuôn mặt tự đăng ký + quyền của officer** (3.6.3, 3.6.4, 3.13.12) vì nhiều màn khác phụ thuộc.
3. **Hồ sơ khách + cài đặt bảo mật** (3.5, 3.6.1, 3.6.2, 3.6.5 đến 3.6.8).
4. **Chuyển tiền thiết kế lại** (3.8).
5. **Trang chủ + danh sách TK 3 tab + chuông thông báo** (3.2, 3.3).
6. **Officer**: home, hồ sơ, tạo khách 3 bước, chọn khách, nạp/rút quầy (3.12, 3.13, 3.9.3).
7. **Rút tiết kiệm** (3.9.1, 3.9.2), tiện ích (3.10), chatbot (3.11.4).
8. **Tài liệu rubric**: Architecture, class diagram, ER, báo cáo (mục 1).
9. **Test 3 cỡ màn hình + máy thật** cho bản đồ.

## 5. Điểm cần chủ dự án quyết trước khi làm

Đã chốt: xem đầu mục 1. Còn mở: cách xử lý chữ "ATM" cho rút tiền của khách (Figma V3 thay bằng rút tiết kiệm và nạp/rút tại quầy), Q6 đổi tên `Mock*`, Q4 rà 204 chỗ dp cố định.

## 6. Tiến độ

| Bước | Trạng thái |
|---|---|
| Khôi phục `docs/` từ git | Xong |
| Bước 1: Q1, Q2, Q3, Q5 | Xong. `assembleDebug` và `lintDebug` chạy qua, chưa chạy test unit, chưa chạy trên máy |
| Bước 2: khách tự đăng ký khuôn mặt + quyền của cán bộ | Xong phần lõi. `testDebugUnitTest` (681 test), `lintDebug` và 49 test Firestore rules đều qua. Chưa chạy trên máy/emulator, chưa test 3 cỡ màn hình. Chi tiết bên dưới |
| Bước 3: hồ sơ khách, Cài đặt bảo mật | Xong phần giao diện và luồng PIN. `testDebugUnitTest` và `lintDebug` qua. Chưa chạy trên máy/emulator. Chi tiết bên dưới |
| Bước 3b: nối FaceID vào giao dịch | Xong. Unit test, lint và 50 test Firestore rules qua. Chưa chạy trên máy/emulator. Chi tiết bên dưới |
| Bước 4: chuyển tiền thiết kế lại | Xong. Unit test và lint qua. Chưa chạy trên máy/emulator. Chi tiết bên dưới |
| Bước 5: trang chủ, danh sách tài khoản, thông báo | Xong. Unit test và lint qua. Chưa chạy trên máy/emulator. Chi tiết bên dưới |
| Bước 6: cán bộ (trừ nạp/rút tại quầy) | Xong phần còn lại. Unit test, lint và 51 test rules qua. Chưa chạy trên máy/emulator. Nạp/rút tại quầy đã chốt ở bước 7: bỏ |
| Bước 7: nạp/rút sát nghiệp vụ (Nhận tiền, rút một phần tiết kiệm, thông báo quyền khuôn mặt) | Xong. Unit test, lint và 52 test rules qua. Chưa chạy trên máy/emulator. Chi tiết bên dưới |
| Bước 8 trở đi | Chưa làm |

Ghi chú cho bước 6 (chọn khách không được): `Customer.isEligibleForAccounts()` vẫn đòi `kycStatus == ENROLLED`, trong khi mô hình mới chỉ cần CCCD đã xác minh. Cần sửa điều kiện này khi làm màn Chọn khách hàng.

### Bước 2: đã làm gì

Mô hình mới: **cán bộ không quét mặt hộ khách nữa**. Cán bộ chụp CCCD, mở quyền; khách tự quét trên điện thoại của mình.

- `kyc/{uid}` thêm cờ `enrollOpen`. Rules: chỉ cán bộ tạo hồ sơ, bật/tắt cờ. Khách chỉ được cập nhật **khi cờ đang mở**, chỉ ghi các field khuôn mặt của chính mình, bắt buộc đóng cờ cùng lúc, không đổi được ảnh CCCD. Mỗi lần mở quyền cho đúng một lần quét.
- Audit mới: `FACE_ENROLLMENT_PERMISSION` (cán bộ, chỉ có cờ `open`), `SELF_ENROLL_FACE` (khách, chỉ có `modelVersion`, `enrolledAt`; không vector, không ảnh).
- Use case mới: `FaceEnrollmentPermissionUseCase` (cán bộ), `SelfEnrollFaceUseCase` (khách). `CreateCustomerUseCase` luôn tạo hồ sơ giữ chỗ **đã mở quyền**.
- Khách: `FaceEnrollStatusFragment` (4 trạng thái theo Figma: chưa được mở quyền, đang chờ quét, đã đăng ký, lỗi tải) và `FaceEnrollScanFragment` (chuyển từ màn quét của cán bộ). Mở từ dòng "Đăng ký khuôn mặt" ở màn Cá nhân (tạm, bước 3 sẽ chuyển vào Cài đặt xác thực giao dịch).
- Cán bộ: eKYC chỉ còn chụp CCCD, nút "Hoàn tất". Màn Sửa thông tin khách có khối **Khuôn mặt** (đã đăng ký chưa, quyền đang mở/đóng, nút mở/đóng quyền).
- Mục xử lý: 3.6.3, 3.6.4 (mở quyền, chưa có màn riêng cho 3 trạng thái ở màn Cài đặt), 3.13.1 một phần, 3.13.4 một phần, 3.13.5, 3.13.12.

### Bước 2: còn lại, chưa làm

- Màn quét khách (`fragment_face_enroll_scan.xml`) vẫn nền tím tối kiểu cũ, Figma Group 10 là nền sáng có danh sách 3 bước ("Phát hiện người thật / Quay đầu theo hướng dẫn / Lưu hồ sơ khuôn mặt"). Làm cùng bước 3 khi dựng lại Cài đặt.
- Thông báo cho khách khi cán bộ mở quyền (chưa có chuông thông báo, mục 3.2.1).
- eKYC vẫn ghi "Bước 2/2": Figma là 2/3, đợi bước 3/3 tự mở TK thanh toán ở bước 6.
- Khách cũ đã có `kyc` nhưng chưa có vector: cán bộ phải bấm "Mở quyền" ở Sửa thông tin khách (không migrate tự động).
- `users.kycStatus` vẫn ghi `ENROLLED` ngay khi tạo khách (code cũ). Nguồn sự thật cho "đã có khuôn mặt" là `kyc.embedding`; nên bỏ hẳn field này ở một đợt dọn riêng.

### Bước 3: đã làm gì

- **Dữ liệu địa chỉ**: `assets/vn_address.json` (60 KB, 34 tỉnh/thành, 3.321 phường/xã, nguồn provinces.open-api.vn v2, đã rút gọn tên theo Figma: "TP. Hồ Chí Minh", "P. Tân Hưng"). `VnAddressBook` đọc offline, tìm không dấu. Có test, gồm kiểm tra file asset thật.
- **Hồ sơ khách** (`ProfileFragment`): thẻ "Thông tin định danh" chỉ đọc (họ tên, CCCD đủ số theo Figma, ngày sinh, SĐT), thẻ "Thông tin liên hệ" với bút sửa email và địa chỉ mở popup, nhóm "Cài đặt An toàn – Bảo mật" (Đổi mật khẩu, Cài đặt xác thực giao dịch, Cài đặt đăng nhập). Sửa vẫn bắt buộc Smart OTP như cũ (`SelfEditViewModel`). Popup địa chỉ: Tỉnh/Thành phố, Phường/Xã (khóa đến khi chọn tỉnh), số nhà, ghép thành một chuỗi.
- **Cài đặt xác thực giao dịch**: công tắc FaceID chỉ bật được khi đã có khuôn mặt, chưa có thì sang màn "Bạn chưa đăng ký khuôn mặt" (mời đăng ký). Dòng Smart OTP.
- **Smart OTP**: trạng thái, Đổi mã PIN (nhập PIN cũ, rồi PIN mới hai lần), Quên PIN (kiểm tra có khuôn mặt, quét mặt khớp, rồi đặt PIN mới; chưa có khuôn mặt thì hướng dẫn đến quầy). Đặt lại PIN chỉ chạy được sau khi quét mặt khớp trong cùng phiên. PIN không được trùng ngày sinh (thêm vào `PinPolicy`).
- **Cài đặt đăng nhập**: sinh trắc học thiết bị (chuyển từ màn Cá nhân) và ghi nhớ số điện thoại.
- **Đổi mật khẩu**: quy tắc "Từ 8 đến 20 ký tự" (thêm `PasswordPolicy.MAX_LENGTH`). Thanh độ mạnh và nhãn "Mật khẩu khá mạnh" đã có sẵn.
- Mục xử lý: 3.5.1 đến 3.5.6, 3.6.1, 3.6.5 đến 3.6.8.

### Bước 3b: còn lại, chưa làm

- **FaceID chưa tác động đến giao dịch** (3.6.2): công tắc mới lưu lựa chọn (`SecurityPreferences.isFaceIdEnabled`). Để khuôn mặt thay Smart OTP cho giao dịch nhỏ cần thêm phương thức xác thực "chỉ mặt" ở domain (`AuthMethod`), sửa `TransferUseCase`, `PayUtilityUseCase`, `WithdrawUseCase`, `ProductActionViewModel` và `firestore.rules` (hiện bắt buộc OTP). Đây là thay đổi mô hình 2FA nên cần chốt trước khi làm.
- Màn quét mặt quên PIN dùng chung màn xác thực giao dịch, còn chữ "Hủy giao dịch" và tiêu đề của giao dịch; Figma ghi "Quên PIN Smart OTP / Khớp với khuôn mặt bạn đã đăng ký để đặt lại PIN".
- Picker Tỉnh/Phường chưa dùng ở màn Tạo khách hàng của cán bộ (bước 6).
- Ghi chú Figma không thống nhất: popup Figma ghi "Do ngân hàng quản lý" và "Số điện thoại (tên đăng nhập)", màn chính ghi "Thông tin định danh" và "Số điện thoại". Code theo màn chính.
- Đổi mã PIN: Figma không có màn nhập PIN cũ, code dùng hộp thoại nhập PIN hiện tại.

### Bước 3b: đã làm gì

Quy tắc mới (khớp `Role Khách.docx` và memory mô hình khuôn mặt): khi khách bật FaceID, **giao dịch nhỏ chỉ cần quét mặt khớp**, vẫn có nút "Dùng Smart OTP". Giao dịch lớn (trên 10 triệu/lần, trên 20 triệu/ngày hoặc thiết bị mới) **luôn** cần Smart OTP và khuôn mặt như cũ.

- **Domain**: `AuthMethod.FACE` (mới). `AuthDecision` (thuần Java, có test) gom quyết định xác thực cho mọi use case: lớn thì cần OTP và mặt (`OTP_FACE`), nhỏ thì OTP, OTP kèm mặt, hoặc chỉ mặt (`FACE`). Áp cho chuyển tiền, thanh toán tiện ích, rút tiền, trả nợ; nạp VNPay nhận `FACE` ở bước `authorize`.
- **Rules**: `authMethod` chấp nhận `FACE` nhưng chỉ khi `amount <= policy.biometricPerTxn`. Ngưỡng ngày và thiết bị mới Rules không kiểm được (giới hạn T12 đã ghi, app kiểm ở client như trước). Có test (FACE 2 triệu và đúng 10 triệu được chấp nhận, 12 triệu bị từ chối, đối chứng OTP_FACE 12 triệu được chấp nhận).
- **UI**: `AuthRequirement.faceId/startsWithFace()/faceSufficient()`. Màn xác nhận, thanh toán, rút tiền, nạp VNPay, trả nợ đi thẳng vào quét mặt khi FaceID bật. Khi khớp: nút "Xác nhận bằng khuôn mặt" (sang màn Smart OTP ở chế độ chỉ-mặt, tự xác nhận, không đòi nhập mã) hoặc "Dùng Smart OTP". Chưa có khuôn mặt dùng được thì giao dịch nhỏ rơi về Smart OTP, không bị kẹt. Lịch sử giao dịch hiện "Khuôn mặt (FaceID)".
- **Không áp FaceID**: tất toán tiết kiệm trước hạn (số tiền thường lớn, tiền về tài khoản chính khách, giữ Smart OTP), và sửa email/địa chỉ (đúng Figma: cần Smart OTP).

### Bước 3b: còn lại, chưa làm

- Chưa chạy thử trên máy: luồng "quét mặt rồi tự xác nhận" cần kiểm tay ở cả 5 luồng (chuyển tiền, thanh toán, rút, nạp VNPay, trả nợ).
- Nút "Dùng Smart OTP" dùng lại `btnCancel` của màn khuôn mặt; hiện hiển thị dạng nút phụ kiểu cũ, cần chỉnh theo Figma khi dựng lại màn quét.
- Test use case riêng cho FACE mới có ở chuyển tiền và `AuthDecision`; rút tiền, tiện ích, trả nợ chỉ được test gián tiếp qua `AuthDecision`.

### Bước 4: đã làm gì

Chuyển tiền tách thành hai màn theo Figma V3, bỏ thanh chip Cùng/Khác ngân hàng:

- **Chọn người nhận** (`TransferRecipientFragment`, điểm vào của luồng): thẻ ngân hàng thụ hưởng mặc định **MAV Bank** (mô tả "Ngân hàng MAV", mũi tên xuống mở danh sách ngân hàng, MAV nằm đầu danh sách), công tắc **Cùng chủ** (mặc định tắt; bật thì hiện sheet "Chọn tài khoản nhận" với các tài khoản thanh toán của chính khách), ô số tài khoản (tự tra tên người nhận), **Danh bạ thụ hưởng** (chữ cái đầu, tên, ngân hàng · số TK). Chọn từ danh bạ hoặc từ sheet thì **sang thẳng** màn thông tin; nhập số TK thì bấm Tiếp tục.
- **Lỗi nhập số TK chỉ hiện khi bấm Tiếp tục** (đúng 10 số với MAV, 8 đến 16 số với ngân hàng khác). Đã bỏ dòng nhắc cố định, "Miễn phí nội bộ", "Ngân hàng của bạn" và dòng "Phí từ ... tối đa ...".
- **Thông tin chuyển tiền** (`TransferInfoFragment`): thẻ tài khoản nguồn (đổi được khi có nhiều TK thanh toán), thẻ người nhận, số tiền có dấu chấm ngăn cách (5.000.000) kèm dòng **Bằng chữ** (`MoneyWords`, có test), nội dung có bộ đếm n/150, dòng "Chuyển nhanh 24/7 · Miễn phí" (khác ngân hàng thì hiện phí cụ thể sau khi nhập số tiền). Lỗi hạn mức/số dư báo ngay khi gõ.
- **Xác nhận giao dịch**: thông báo "Kiểm tra kỹ thông tin...", thẻ "Thông tin chuyển tiền" gồm Hình thức và Phí giao dịch, tổng tiền trừ nổi bật. Giữ khối giải thích cách xác thực (Smart OTP, mặt, FaceID).
- **Mã QR**: đã bỏ (bước 7d).
- Mục xử lý: 3.8.1 đến 3.8.7, 3.8.9.

### Bước 4: còn lại, chưa làm

- Màn "Chọn ngân hàng thụ hưởng" vẫn là một màn riêng (fragment) chứ chưa là bottom sheet như Figma, nhưng nội dung đã đúng (có MAV, tên đầy đủ, ô tìm kiếm).
- Chưa chạy thử trên máy: cần kiểm tay luồng Cùng chủ, danh bạ, đổi nguồn khi chọn trùng tài khoản nguồn (code tự đổi nguồn sang TK khác nếu có), QR.
- Hình thức luôn ghi "Chuyển nhanh 24/7" cho cả MAV và liên ngân hàng (theo Figma); chưa phân biệt "chuyển nội bộ".
- Một số chuỗi cũ của màn chuyển tiền (tab, gợi ý phí) không còn dùng, cần dọn bằng Remove Unused Resources.

### Bước 5: đã làm gì

- **Trang chủ** (`HomeFragment`): hero có **chuông thông báo** với chấm đỏ khi còn thông báo chưa đọc; hàng tài khoản thanh toán **không còn hiện số dư**, chỉ số tài khoản kèm mũi tên mở danh sách tài khoản; hai nút Nạp tiền / Chuyển tiền giữ nguyên. Lưới tiện ích thành **8 ô**, thêm ô **Bản đồ** (thay dòng Chi nhánh riêng). Bỏ khối "Tài khoản của tôi" và nút đăng xuất ở hero (đăng xuất nằm ở màn Cá nhân như Figma).
- **Danh sách tài khoản**: ba chip **Thanh toán / Tiết kiệm / Tiền vay** (mặc định Thanh toán), mỗi tài khoản một thẻ theo Figma: tên, nhãn loại, số tài khoản, số dư lớn, dòng phụ theo loại (số dư khả dụng; "Lãi 5,5%/năm · ≈ 458.333 ₫/tháng"; "Phải trả ... mỗi kỳ"). Hỗ trợ nhiều tài khoản thanh toán.
- **Màn Thông báo** (`NotificationsFragment`, mở từ chuông): danh sách mới nhất trước, icon và màu theo loại (tiền ra, tiền vào, nhắc nợ/bảo mật, lãi suất), chấm khi chưa đọc, bấm thì đánh dấu đã đọc và mở tài khoản liên quan. **Màn này tự thiết kế theo design system** vì Figma V3 chỉ có chuông; cần vẽ lại vào Figma sau.
- Mục xử lý: 3.2.1 đến 3.2.6, 3.3.1 đến 3.3.3.

### Bước 5: còn lại, chưa làm

- Chuông chỉ báo thông báo của khách; cán bộ chưa có chuông (Figma officer cũng chưa có).
- Chưa chạy thử trên máy: cần kiểm tra mũi tên ở Danh sách tài khoản, chuyển chip, mở thông báo từ chuông, ô Bản đồ.
- Thông báo chỉ mở màn đích khi `deepLink` là `account/<số>`; các loại khác (ví dụ nhắc nợ) hiện chỉ đánh dấu đã đọc.
- Còn một số chuỗi và layout cũ của Trang chủ không dùng (ẩn số dư, dòng chi nhánh, "Tài khoản của tôi"); dọn bằng Remove Unused Resources.

### Bước 6: đã làm gì

- **Hồ sơ của tôi** (`OfficerProfileFragment`): họ tên, mã nhân viên, chi nhánh, số điện thoại (chỉ đọc); email và địa chỉ sửa bằng popup (dùng chung `ContactEditSheets` với khách, địa chỉ chọn Tỉnh/Phường); Đổi mật khẩu; Đăng xuất. Sửa ghi audit `OFFICER_SELF_EDIT` cùng một batch với hồ sơ; Rules chỉ cho chủ tài khoản role OFFICER đổi đúng `email`, `address` (có test, gồm các ca khách mượn action, cán bộ sửa hồ sơ người khác, đổi role/tên). `users/{uid}` của cán bộ có thêm `employeeCode`, `branch` (đã cập nhật seed).
- **Trang chủ cán bộ**: dòng "Mã nhân viên: 00128 · CN Tân Hưng" lấy từ hồ sơ (ẩn khi chưa có mã), thêm hàng "Hồ sơ của tôi", mô tả "Thông tin, CCCD, tài khoản". Nền gradient và hero đã có sẵn từ trước.
- **Tạo khách 3 bước**: bước 1/3 (địa chỉ tách **Tỉnh/Thành phố**, **Phường/Xã** bắt buộc và số nhà tùy chọn, nút "Tiếp tục"), bước 2/3 chỉ chụp CCCD (nút "Hoàn tất"), bước **3/3 Tài khoản thanh toán mặc định** (thẻ Loại, Số TK tự sinh, Hạn mức, Trạng thái; nạp tiền mặt ban đầu tùy chọn). Hoàn tất mới lưu khách **và** tự mở tài khoản thanh toán; khách mở thêm tài khoản ở mục Mở tài khoản (trả lời câu hỏi "vì sao tách").
- **Màn kết quả**: Khách hàng, CIF, Tên đăng nhập, Mật khẩu tạm, CCCD "Đã xác minh", Tài khoản thanh toán, Khuôn mặt "Khách tự đăng ký"; nút chính "Mở thêm tài khoản", nút phụ "Về tổng quan". Đã bỏ dòng "Tài khoản đã sẵn sàng..." ở kết quả mở tài khoản.
- **Chọn khách hàng**: Mở tài khoản và Lập khoản vay mở màn tìm kiếm (tên, CIF, CCCD, SĐT) thay hộp thoại danh sách; chọn xong quay lại. Điều kiện chọn đổi thành khách **đang hoạt động** (trước đây đòi `kycStatus == ENROLLED`, nguyên nhân khả dĩ của lỗi "chọn khách không được"; đồng thời khách chưa quét mặt cũng đăng nhập được).
- **Lãi suất tiết kiệm**: hai câu ghi chú đổi đúng chữ Figma ("ℹ Chỉ áp dụng...", "⚠ Khách có sổ tiết kiệm sẽ nhận thông báo đổi lãi suất.").
- Mục xử lý: 3.12.1, 3.12.4, 3.12.5, 3.13.1 đến 3.13.9, 3.13.13, 3.13.14.

### Bước 6: còn lại, chưa làm

- **Nạp / rút tiền tại quầy (3.9.3)**: đã chốt ở bước 7, không làm. Hiện khách có Nạp tiền (VNPay) và Rút tiền (mô phỏng ATM); cán bộ chỉ nạp tiền ban đầu khi mở tài khoản (ghi `OFFICER`, không qua OTP).
- Figma Group 2, 3, 4 của section Cán bộ (quét mặt tại quầy, gửi yêu cầu cho khách) là bản cũ mâu thuẫn mô hình khách tự quét và bước 3/3: **bỏ qua**, nên xóa khỏi Figma.
- Hồ sơ cán bộ chưa có đổi ảnh đại diện (Figma có biểu tượng máy ảnh).
- Chưa có thống kê "Khách mới / TK mới mở / Khoản vay mới" ở trang chủ cán bộ (chỉ xuất hiện ở khung Figma có hộp thoại đăng xuất).
- Màn Tra cứu chưa có nhãn "Hoạt động / Chưa có khuôn mặt" và số điện thoại che giữa như Figma (cần đọc `kyc` từng khách).
- Chưa chạy thử trên máy: luồng 3 bước, chọn Tỉnh/Phường, mở tài khoản mặc định, màn Chọn khách.


### Bước 7: nạp / rút tiền sát nghiệp vụ ngân hàng (đã làm gì)

Quyết định của chủ dự án: **bỏ rút tiền mô phỏng ATM**; không làm màn nạp/rút tại quầy của cán bộ (xóa dòng "Nạp / rút tiền tại quầy" khỏi Figma cán bộ). Tiền vào qua chuyển khoản, tiền ra khỏi tiết kiệm chỉ về tài khoản thanh toán của chính khách.

- **(Đã gỡ 07/11/2026: trang Nhận tiền và nút Nạp tiền ở Chi tiết tài khoản; nạp tiền còn qua nút VNPay ở thanh nav và Chuyển tiền giữa tài khoản cùng chủ.)** Mô tả cũ: **Nạp tiền = màn Nhận tiền** (`ReceiveMoneyFragment`): tài khoản nhận, số tài khoản, sao chép, "Nạp từ tài khoản của tôi" (mở Chuyển tiền cùng chủ), "Nạp qua VNPay". Demo: tài khoản B chuyển vào số tài khoản của A, hoặc chuyển giữa hai tài khoản của một khách.
- **Rút một phần từ tiết kiệm về thanh toán** (`SavingDetailFragment` → sheet nhập số tiền → xác nhận → Smart OTP, thêm khuôn mặt khi trên 10 triệu theo `BiometricRule`): `SettleMaturedSavingUseCase.withdrawPartial`. Phần rút nhận gốc cộng lãi không kỳ hạn theo số ngày đã gửi (cùng công thức tất toán trước hạn), phần còn lại giữ nguyên lãi suất và kỳ hạn. Số rút phải lớn hơn 0 và nhỏ hơn gốc (rút hết dùng Tất toán). `txnId` theo từng lượt xác thực nên gửi lại không trừ gốc hai lần. Ghi giao dịch `INTEREST_CREDIT` (chi tiết "Rút một phần …") để dùng chung hạ tầng sổ cái, không thêm loại giao dịch.
- **Rules**: `interestOk` nhận thêm nhánh rút một phần (số nhận từ phần rút đến phần rút cộng lãi tối đa), thêm `isSavingPartial` (chỉ đổi `principal`/`lastTxnId`, gốc giảm nhưng vẫn dương, sổ còn mở). Fixture sổ cái có thêm kịch bản `savingPartialWithdrawal` và 7 ca bị từ chối (nhận lãi quá cao, gốc giảm sai, gốc tăng, gốc về 0 không đóng sổ, không đổi gốc, sổ người khác). 52 test rules qua.
- **Khuôn mặt, cán bộ hỗ trợ**: khi cán bộ mở quyền, khách nhận thông báo "Đăng ký khuôn mặt" (bấm mở thẳng `faceEnrollStatusFragment` qua `mavbank://face/enroll`); màn Sửa khách của cán bộ tự đọc lại trạng thái khuôn mặt mỗi 3 giây nên thấy ngay "Đã đăng ký" khi khách quét xong. Gợi ý demo: hai máy ảo cạnh nhau (cán bộ, khách).
- **Gỡ**: `feature/withdraw/*`, layout/strings rút tiền ATM, `withdraw_graph`, nút "Rút tiền" ở Chi tiết tài khoản và test `WithdrawViewModelTest`. Giữ `WithdrawUseCase` và rule `withdrawOk` vì test sổ cái/rules còn dùng (không có đường vào từ giao diện).
- Thêm thư viện `com.google.zxing:core:3.5.3` (Apache 2.0, chỉ mã hóa, không cần mạng).

Còn lại sau bước 7: chưa chạy thử trên máy/emulator; các mục ở phần 5 (tài liệu kiến trúc, class diagram, test 3 cỡ màn hình, dọn tài nguyên cũ, đổi tên `Mock*`, rà dp cố định).

### Bước 7b: đăng nhập lần đầu của khách (đã chốt: không dùng SMS)

Đề bài không yêu cầu SMS và không có dịch vụ SMS miễn phí, nên **không làm SMS** (đã làm thử bằng mã giả lập rồi gỡ). Luồng chốt cho khách lần đầu (mật khẩu tạm do ngân hàng/cán bộ cấp): Đăng nhập, Đổi mật khẩu (một màn: mật khẩu mới, nhập lại, Hoàn tất; không hỏi mật khẩu cũ), Thiết lập PIN Smart OTP, vào Trang chủ kèm thông báo "Thiết lập mã PIN thành công" tự tắt, không chờ khách bấm.

- `ChangePasswordUseCase.executeForced`: chỉ chạy khi tài khoản còn cờ "phải đổi"; từ chối mật khẩu yếu và mật khẩu trùng mật khẩu tạm (kiểm bằng xác thực thử); ghi audit CHANGE_PASSWORD. Có test (2 ca).
- Đổi mật khẩu bắt buộc coi là lần đăng nhập đầu trên thiết bị đầu tiên: mật khẩu tạm vừa nhập đã xác thực thiết bị nên bỏ bước vân tay thiết bị mới (`LoginResult.afterPasswordChanged`). Khi đăng nhập trên thiết bị lạ, repository đánh dấu thiết bị mới để bước tạo PIN ghi audit TRUST_DEVICE và thông báo cho khách.
- Đăng nhập lại trên thiết bị lạ sau khi khách đã hoàn tất lần đầu: chỉ tạo lại PIN Smart OTP (đã bỏ màn xác thực vân tay 09/11/2026).
- Dữ liệu mẫu: cả ba khách mẫu đều là mật khẩu tạm (`SeedDataExporter`), cần chạy `npm run seed` để áp lên Firebase.
- Chưa làm: ô CMND/CCCD điền sẵn như màn mẫu; chưa chạy trên máy/emulator.

### Bước 7c: nút Trang chủ

Nút "Nạp tiền" ở Trang chủ khách đổi thành "Tài khoản" (mở danh sách tài khoản; nạp tiền nằm ở chi tiết tài khoản). Phần VNPAY QR và quét QR của bước này đã bị bỏ ở bước 7d và 7e.

### Bước 7d: bỏ tính năng quét QR (đã chốt: đề không yêu cầu)

Đã gỡ toàn bộ quét QR: màn quét (`QrScanFragment`, camera QR, layout, chuỗi, nền), bộ đọc `VietQrParser` và `QrPayload`, màn chuyển tiền gộp dành riêng cho QR (`TransferFormFragment`, các hành động điều hướng, cờ `qrFlow`), thư viện ML Kit barcode. Các ghi chú ở mục 3.8.8, mục "Mã QR" của bước 4 và đoạn "Quét QR" của bước 7c ở trên không còn đúng. Nút giữa thanh nav nay là **Chuyển tiền** (mở màn chọn người nhận) thay vì quét QR. Giữ lại: màn **Nhận tiền** vẫn hiện mã VietQR (ZXing, chỉ mã hóa) để app ngân hàng khác quét và chuyển vào tài khoản; `VietQrBuilder` có test độc lập. Chưa chạy trên máy/emulator.

### Bước 7e: bỏ ảnh QR, VNPay giữ trong app, nút giữa thanh nav là VNPay

- **Bỏ luôn mã QR ở màn Nhận tiền** (đề không yêu cầu): xóa `VietQrBuilder`, `QrBankDirectory`, thư viện ZXing và test liên quan. Màn Nhận tiền còn tài khoản nhận, số tài khoản, sao chép, "Nạp từ tài khoản của tôi", "Nạp qua VNPay". Mô tả "Nhận tiền (VietQR)" ở bước 7 không còn đúng.
- **VNPay giữ trong app (không backend)**: app ký HMAC bằng khóa trong `local.properties`, WebView chặn địa chỉ trả kết quả, kiểm chữ ký rồi mới cộng tiền (một lần). Giới hạn ghi trong báo cáo: Hash Secret nằm trong APK (chỉ dùng khóa sandbox) và không có IPN vì không có máy chủ (zero cost; Cloud Functions cần gói Blaze). Kiến trúc dùng backend và IPN nêu là hướng phát triển. Đã bỏ ép hình thức VNPAY QR (chưa xác nhận được cách hoàn tất trong sandbox): URL có `vnp_BankCode=NCB` nên khách vào thẳng form thẻ, demo bằng thẻ test NCB của VNPay (`9704198526191432198`, `NGUYEN VAN A`, `07/15`, OTP `123456`); có test.
- **Nút tròn ở giữa thanh nav đổi thành "VNPay"**, mở thẳng màn nạp tiền qua VNPay (deep link `mavbank://utilities/vnpay`). Biểu tượng là logo VNPay do chủ dự án cung cấp: cắt phần biểu tượng (bỏ chữ), đặt ở `drawable-nodpi/logo_vnpay.webp`, nằm trong vòng tròn trắng (`bg_nav_fab`), không tô màu vì logo nhiều màu. Chuyển tiền vẫn mở từ nút "Chuyển tiền" ở Trang chủ và Chi tiết tài khoản.

### Bước 7f: sửa theo `Role office.docx` (role cán bộ, 06/11/2026)

Đã chốt với chủ dự án: làm nhóm sửa nhanh trước, vẽ Figma trang quản lý tài khoản rồi mới code. Unit test, lint và 56 test rules qua. Chưa chạy trên máy/emulator.

- **Sửa nhanh**: toast tím mờ toàn app (`MavToast`, style `MAV.Snackbar`); nút ẩn/hiện mã Smart OTP, mặc định ẩn (`OtpInputView`, màn tạo PIN lần đầu); Hero khách làm nổi "Tài khoản thanh toán"; bỏ nút back ở 3 tab gốc (Tài khoản, Tiện ích, Cá nhân); báo trùng SĐT/CCCD ngay ở bước 1 tạo khách; nút "Tiếp tục: lập hồ sơ vay" thành "Tiếp tục"; đơn vị "VND"; Sửa thông tin khách: lưu khi không đổi gì báo "Chưa có thông tin nào thay đổi" (trước đây đòi lý do), chọn địa chỉ bằng sheet Tỉnh/Phường, ghi chú eKYC thành khung, tách nút khóa.
- **Tổng quan cán bộ** dạng lưới 2×3 và thanh Hồ sơ (giữ hero ảnh thành phố).
- **Quản lý tài khoản của khách** (`ManageAccountUseCase`): khóa và mở khóa tài khoản thanh toán, đóng bất kỳ loại nào khi hết tiền hay nợ. Không đóng được tài khoản thanh toán cuối cùng (chỉ khóa) hay tài khoản đang trả nợ một khoản vay. Rules chỉ cho đóng khi số dư, gốc hoặc dư nợ bằng 0 và không mở lại tài khoản đã đóng. Audit LOCK_ACCOUNT, UNLOCK_ACCOUNT, CLOSE_ACCOUNT. Vào từ Tra cứu, Sửa thông tin khách, nút "Tài khoản của khách".
- **Nạp tiền mặt tại quầy** (`CashDepositUseCase`): không hạn mức, không cần Smart OTP của khách, mã giao dịch chống nạp hai lần, audit DEPOSIT. Chỉ nạp, không rút.
- **Đăng ký khuôn mặt tùy chọn sau khi tạo khách**: "Hỗ trợ quét tại quầy" (cần khách đồng ý, chỉ lưu vector, audit ENROLL_FACE_AT_COUNTER) hoặc "Khách tự đăng ký trên app" (mở quyền và gửi thông báo có sẵn, cán bộ không chờ).
- **Chưa làm / ngoài phạm vi**: cán bộ tất toán sổ tiết kiệm hộ khách (chạm sổ cái và Rules của tiền, nút "Đóng sổ" hiện chỉ giải thích phải tất toán trước); tất toán khoản vay; rút tiền mặt tại quầy.
- **Lỗi có sẵn đã sửa**: `LOCK_CUSTOMER` do cả cán bộ (khóa theo yêu cầu) lẫn khách (tự khóa vì sai PIN, `SmartOtpManager`) ghi, nhưng không nằm trong `OFFICER_ACTIONS` nên log của cán bộ mang actorRole CUSTOMER và bị Rules từ chối. `FirestoreMappers.auditDoc` nay coi người ghi khác đối tượng là cán bộ (có test).

### Bước 7g: sửa theo `Role Khách.docx` (role khách, 06/11/2026)

Đã chốt với chủ dự án: tổng số dư chỉ ở tab Thanh toán, không làm Sao kê GD và sao (tài khoản mặc định), đếm đăng nhập sai theo cách (a). Build, lint, unit test qua. Chưa chạy trên máy/emulator.

- **Trang Tài khoản, tab Thanh toán**: dòng "Tổng số dư tài khoản" (cộng tài khoản thanh toán chưa đóng); mỗi tài khoản một thẻ gradient (thẻ đầu tím đậm, các thẻ sau sáng) có sao chép số tài khoản, Lịch sử GD (mở Lịch sử đã lọc đúng tài khoản đó) và Chi tiết; tài khoản bị khóa hoặc đóng có nhãn trạng thái. Tab Tiết kiệm và Tiền vay giữ như cũ.
- **Chuyển tiền**: thẻ tài khoản nguồn bo lớn hơn, gradient mượt, số tài khoản giãn chữ, nút đổi tài khoản trong vòng kính.
- **Sửa nhanh**: bỏ dòng "Cần xác thực Smart OTP" ở sheet sửa email và địa chỉ (vẫn bắt Smart OTP khi lưu); bỏ bảng dev "Sai 0 / ngưỡng 5" ở màn nhập PIN; ảnh đại diện hiện ở Trang chủ khách và Tổng quan cán bộ, cán bộ đổi ảnh được (`AvatarController` dùng chung); chữ màn "Chưa có dữ liệu khuôn mặt" theo nội dung mới.
- **Gốc tiết kiệm sai (nghiệp vụ)**: sổ do cán bộ mở có `originalPrincipal = 0` nên màn Rút một phần, lãi mỗi tháng, bảng lãi và lãi rút trước hạn đều tính trên gốc 0. Nay sổ còn hiệu lực lấy gốc theo số dư thật; sổ mở mới ghi sẵn gốc ban đầu. Không đổi trường này trong ledger vì Rules không cho đổi khi nạp, rút, tất toán.
- **Đăng nhập sai (Sc-03)**: "Sai thông tin hoặc mật khẩu. Bạn còn N lần thử", sai 5 lần thì chặn 15 phút trên máy đó. Đếm trên thiết bị theo số điện thoại (SharedPreferences), vì chưa đăng nhập thì không ghi được Firestore. Giới hạn đã chấp nhận: xóa dữ liệu ứng dụng hoặc đổi máy thì đếm lại; khóa tài khoản trên máy chủ chỉ có cho Smart OTP.
- **Chưa làm**: câu hỏi 5 (gốc còn lại tối thiểu sau khi rút một phần) chưa chốt, giữ luật hiện tại; nút điều hướng sang đăng ký khuôn mặt ở màn chặn không thêm (sẽ mất nháp giao dịch).

- **Rút một phần tiết kiệm, gốc còn lại tối thiểu** (chốt 06/11/2026): hằng số `SavingInterestRule.MIN_SAVING_BALANCE` = 1.000.000 ₫. Gốc còn lại sau khi rút phải bằng 0 (dùng Tất toán) hoặc từ mức tối thiểu trở lên; ở giữa thì báo lỗi ngay dưới ô nhập và nút Tiếp tục bị chặn. Kiểm ở sheet, ở `ProductActionViewModel` và ở `SettleMaturedSavingUseCase` (`BELOW_MIN_REMAINING`). Firestore Rules chưa kiểm ngưỡng này (chỉ client), ghi vào báo cáo như giới hạn.
