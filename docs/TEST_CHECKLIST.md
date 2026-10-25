# MAV Bank: Checklist test thủ công

Cập nhật: 19/10/2026. Làm theo thứ tự. Mỗi màn hình phải đạt trên **ba cỡ máy ảo**: Pixel 4a (nhỏ), Medium Phone, Pixel 8 Pro (lớn), chỉ chiều dọc. Ghi chú kết quả: OK, lỗi (kèm ảnh), hoặc chưa kiểm.

## Tài khoản demo trên Firebase (USE_FIREBASE=true)

Nạp bằng nút **"[Debug] Nạp dữ liệu mẫu lên Firebase"** ở cuối màn Đăng nhập (chỉ bản debug khi `USE_FIREBASE=true`). Mật khẩu chung của mọi tài khoản mẫu: `Mav@12345`. Đăng nhập Firebase chỉ bằng số điện thoại (khách) hoặc tên đăng nhập (cán bộ), KHÔNG dùng CCCD. OTP thiết bị mới vẫn là `123456` (mô phỏng).

| Vai trò | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | Email Auth `officer01@mavbank.app` |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | CIF 0012345. 3 tài khoản thanh toán: `3344345334` (4.055.000 ₫, hạn mức 50 triệu/lần, 100 triệu/ngày), `7788120944` (1.200.000 ₫), **`5588776611` (150.000.000 ₫, thử sinh trắc học)**; sổ tiết kiệm `5566001122` (50 triệu, 6 tháng, đáo hạn sau 6 ngày); khoản vay `9900112233` (850 triệu, giảm dần, 20 năm); 4 người nhận trong danh bạ; 5 thông báo |
| Khách 2 | `0933221100` | Trần Minh Khoa | CIF 0012301. Tài khoản thanh toán `1122334455` (8.500.000 ₫), người nhận nội bộ trong danh bạ của Khách 1 |
| Khách 3 | `0912345678` | Đỗ Thị Mai | CIF 0012346. Tài khoản thanh toán `6677889900` (0 ₫). **Cờ `mustChangePassword=true`**: lần đăng nhập đầu bắt buộc đổi mật khẩu |

Dữ liệu tham chiếu cũng được nạp: 9 ngân hàng, 6 chi nhánh/ATM, lãi suất 5 kỳ hạn (0, 1, 3, 6, 12 tháng; kỳ hạn 0 là không kỳ hạn), `policy/main`, danh bạ Napas mô phỏng (VCB, TCB, MB) trong `accountDirectory`.

**Giới hạn của Khối 9 (chờ khối giao dịch):** chuyển tiền, thanh toán tiện ích, nạp tiền, đáo hạn/tất toán, trả nợ, đổi hạn mức của khách, lịch sử giao dịch, thống kê và thông báo `RATE_CHANGED` vẫn chạy trên sổ cái mock trong bộ nhớ nên CHƯA khớp với tài khoản Firestore (chuyển tiền sẽ báo tài khoản không tồn tại). Nạp tiền ban đầu khi cán bộ mở tài khoản và giải ngân khoản vay cũng chưa ghi lên Firestore. Muốn chạy lại các luồng đó dùng `USE_FIREBASE=false`.

Dữ liệu mock (`USE_FIREBASE=false`): khách `0901234567` hoặc CCCD `079201001234`, mật khẩu `Mav@12345`; cán bộ `officer01` / `Mav@12345`; OTP thiết bị mới và OTP quên mật khẩu `123456`. **Smart OTP là PIN bạn tạo ở màn thiết lập** (nếu chưa tạo PIN thì mã thử `123456`). Mã VNPay giả lập `123456`.

## A. Kiểm tra chung trên mỗi cỡ máy (làm cho MỌI màn dưới đây)
- [ ] Không chữ bị cắt, không nút bị che bởi thanh điều hướng hệ thống hoặc bàn phím.
- [ ] Nội dung dài cuộn được; nút chính nằm cuối và vẫn bấm được khi bàn phím mở.
- [ ] Xoay ngang rồi xoay lại: màn hình giữ trạng thái, không văng, không mất dữ liệu đang nhập.
- [ ] Chữ tiếng Việt có dấu hiển thị đúng; số tiền dạng `1.234.567 ₫`.
- [ ] Phóng cỡ chữ hệ thống lên lớn nhất (Cài đặt, Hiển thị): bố cục vẫn dùng được.

## B. Đăng nhập và bảo mật (Section 01, 08)
- [ ] Đăng nhập sai mật khẩu: báo lỗi, không vào Home.
- [ ] Đăng nhập khách mẫu lần đầu: OTP thiết bị mới `123456`, tạo PIN 6 số, vào Home.
- [ ] **Khách do cán bộ tạo (mục F):** đăng nhập bằng SĐT và mật khẩu tạm, bị chuyển ngay sang "Đổi mật khẩu lần đầu"; nút Back trên màn và Back hệ thống không thoát được; sau khi đổi mới sang OTP thiết bị mới, Smart OTP rồi Home.
- [ ] Đổi mật khẩu: sai mật khẩu hiện tại báo lỗi; mật khẩu yếu báo thiếu điều kiện (các dòng tick/trống đúng); trùng mật khẩu cũ bị từ chối; nhập lại không khớp báo lỗi; thanh độ mạnh đổi màu theo độ mạnh; đổi xong đăng xuất và đăng nhập bằng mật khẩu mới được, mật khẩu cũ thì không.
- [ ] Màn Đổi mật khẩu, Smart OTP, Quản lý Smart OTP: chụp màn hình bị chặn (FLAG_SECURE).
- [ ] Quản lý Smart OTP: mã 6 số đổi mỗi 30 giây, đếm ngược khớp; Đổi PIN: PIN cũ sai báo lỗi, PIN mới khác 6 số báo lỗi, đổi xong chuyển tiền phải nhập PIN MỚI; Hủy kích hoạt: sai mật khẩu báo lỗi, đúng thì đăng xuất và lần đăng nhập sau phải tạo PIN mới.
- [ ] Công tắc sinh trắc học (Cá nhân): máy chưa đăng ký vân tay báo "chưa đăng ký sinh trắc học" và công tắc về tắt; máy có vân tay: bật hiện hộp thoại vân tay, hủy thì công tắc về tắt, đạt thì giữ bật sau khi thoát ra vào lại. Đăng xuất, ở Login bấm "Đăng nhập bằng sinh trắc học": vào thẳng Home khi đã bật; khi chưa bật báo hướng dẫn.
- [ ] Hạn mức giao dịch: đặt hạn mức hợp lệ, nhập đúng Smart OTP, quay lại thấy giá trị mới và thông báo; thử 0, dưới 1 triệu, vượt 500 triệu mỗi giao dịch, vượt 1 tỷ mỗi ngày, mỗi giao dịch lớn hơn mỗi ngày: đều báo lỗi đúng dòng; sai OTP 3 lần: không đổi gì. Đặt hạn mức mỗi giao dịch 2 triệu rồi chuyển 3 triệu: bị từ chối "vượt hạn mức".
- [ ] Thiết bị đã đăng nhập: "Thiết bị này" không có nút Đăng xuất; đăng xuất thiết bị khác có hộp xác nhận và biến mất khỏi danh sách.
- [ ] Thông tin cá nhân: CCCD che giữa, mọi ô chỉ đọc, có ghi chú đến quầy.
- [ ] Danh bạ người nhận: thêm người nhận mới (tên chủ tài khoản tự hiện, sai số báo không tìm thấy, trùng ngân hàng và số thì báo trùng); người vừa thêm xuất hiện ở "Chọn người nhận" khi chuyển tiền; xóa có xác nhận.

## C. Chuyển tiền (Section 03)
- [ ] Chuyển nội bộ số nhỏ (dưới 10 triệu): chỉ cần Smart OTP, số dư hai bên đúng, có mã tham chiếu.
- [ ] Chuyển liên ngân hàng: chỉ trừ tiền bên gửi, có phí theo bảng.
- [ ] Trên 10 triệu một lần, hoặc tổng trong ngày trên 20 triệu, hoặc "Giả lập thiết bị mới" (Cá nhân, bản debug): bắt buộc xác thực khuôn mặt trước Smart OTP.
- [ ] Số dư không đủ, vượt hạn mức: màn Thất bại có lý do đúng; bấm Thử lại không trừ tiền hai lần.
- [ ] "Giả lập lỗi chuyển tiền": giao dịch thất bại, tiền không đổi.
- [ ] Chuyển tới số tài khoản lạ: "Không tìm thấy tài khoản".

## D. Tiện ích (Section 05)
- [ ] Hóa đơn điện (`PE0123456789`) và nước (`WA0123456789`): tra cứu, thanh toán; trả lần hai báo đã thanh toán.
- [ ] Nạp điện thoại, vé máy bay, vé phim (ghế liên tiếp), khách sạn, mua sắm: có xác nhận đơn, Smart OTP, màn thành công có mã vé hoặc mã đơn.
- [ ] Nạp tiền VNPay: nhập số tiền, WebView mở trang giả lập, OTP `123456`, về app cộng tiền đúng; đóng trang giữa chừng thì không cộng.
- [ ] Hết hàng, mất mạng giả lập: báo lỗi, không trừ tiền.

## E. Tài khoản, thống kê, tiết kiệm, khoản vay, lịch sử, sao kê (Section 02, 07)
- [ ] Danh sách tài khoản: chạm tiết kiệm mở Chi tiết tiết kiệm, chạm khoản vay mở Chi tiết khoản vay; dấu cộng báo "mở tại quầy".
- [ ] Thống kê: ba chip kỳ đổi số liệu; biểu đồ tròn và chú giải khớp tổng 100%; biểu đồ cột 6 tháng; kỳ không có chi tiêu hiện "chưa có chi tiêu".
- [ ] Tiết kiệm: lãi ước tính, đáo hạn và tiến độ; tất toán trước hạn: hộp xác nhận hiện lãi không kỳ hạn, chỉ cần Smart OTP (kể cả sổ trên 10 triệu), tiền về tài khoản thanh toán.
- [ ] Khoản vay: lịch trả nợ, "Xem tất cả"; "Trả nợ kỳ này" qua Smart OTP, kỳ chuyển Đã trả, dư nợ giảm; thiếu tiền báo lỗi và kỳ không đổi.
- [ ] Lịch sử: lọc loại, lọc thời gian, tìm kiếm; nhóm theo ngày; bấm một dòng xem chi tiết có mã tham chiếu.
- [ ] Xuất sao kê: chip nhanh và nhập ngày tay; ngày sai định dạng, bắt đầu sau kết thúc, kết thúc trong tương lai đều báo lỗi; tạo xong sang "Sao kê sẵn sàng". **Mở** bằng ứng dụng đọc PDF: tiếng Việt có dấu đúng, số dư đầu và cuối khớp tổng thu chi, có dòng "Sao kê minh họa, không có giá trị pháp lý". **Chia sẻ** qua ứng dụng khác nhận được tệp.
- [ ] Số dư Home, Chi tiết tài khoản, Thống kê, sao kê khớp nhau sau mỗi giao dịch.

## F. Cán bộ (Section 04)
- [ ] Đăng nhập `officer01`: vào khu vực cán bộ; khách hàng không vào được khu vực này.
- [ ] Tạo khách hàng mới (thông tin, CCCD, khuôn mặt); màn Thành công hiện mật khẩu tạm và câu "khách sẽ phải đổi mật khẩu ở lần đăng nhập đầu" (đúng với mục B).
- [ ] Mở tài khoản (thanh toán, tiết kiệm) có nạp ban đầu; lập khoản vay có xem trước lịch trả nợ và giải ngân.
- [ ] Tra cứu khách hàng: tìm theo tên không dấu, SĐT, CCCD, CIF; dòng "Tìm thấy N khách hàng" đổi theo kết quả; thẻ hiện CIF, SĐT che giữa, huy hiệu Hoạt động hoặc Chờ eKYC; chọn một khách mở màn Sửa thông tin khách.
- [ ] Sửa thông tin khách: thẻ khách có dấu tick; chỉ có ô SĐT, email, địa chỉ, lý do (không có họ tên, CCCD, ngày sinh); để trống lý do báo lỗi; SĐT sai hoặc trùng khách khác báo lỗi; không đổi gì báo "Chưa có thông tin nào thay đổi"; lưu đúng thì quay lại Tra cứu và SĐT mới hiện đúng; khách đăng nhập được bằng SĐT mới, SĐT cũ thì không; audit log có dòng EDIT_CUSTOMER kèm lý do.
- [ ] Lãi suất tiết kiệm (Tổng quan, lối "Lãi suất tiết kiệm"): 5 dòng Không kỳ hạn, 1, 3, 6, 12 tháng; nhập "5,5" hoặc "5.5" đều nhận; để trống, 0 hoặc trên 20 báo lỗi và không lưu gì; không đổi gì báo "Chưa có lãi suất nào thay đổi"; lưu xong màn Mở tài khoản tiết kiệm hiện lãi mới còn sổ đang gửi giữ lãi cũ; khách có sổ tiết kiệm (`0901234567`) thấy thông báo "Lãi suất tiết kiệm thay đổi"; Mở tài khoản không liệt kê Không kỳ hạn; đổi dòng Không kỳ hạn thì số tiền lãi ở hộp xác nhận tất toán trước hạn của sổ tiết kiệm đổi theo.
- [ ] Audit log có dòng cho thao tác vừa làm (Tổng quan thay đổi số liệu).

## G. Bản đồ và Trợ lý (Section 06)
- [ ] Bản đồ lần đầu: hộp xin quyền vị trí; từ chối thì dùng vị trí gần Đại học Tôn Đức Thắng và báo; cho phép thì chấm xanh theo vị trí.
- [ ] Vị trí ngoài vùng (emulator ở Mỹ): dùng vị trí mặc định và báo.
- [ ] Marker chi nhánh, lọc Chi nhánh/ATM/Đang mở cửa, tìm theo tên; chạm marker chọn điểm, thẻ hiện địa chỉ, giờ mở cửa, khoảng cách, Hotline 1900 6868.
- [ ] "Gọi" mở bàn phím gọi với số điện thoại (không tự gọi). "Chỉ đường": đường chấm tím, thời gian và khoảng cách; không có `ORS_API_KEY` thì hiện "Đang dùng ước tính".
- [ ] Xoay màn hình và quay lại từ app khác: bản đồ vẫn hiển thị đúng, không trắng.
- [ ] Trợ lý: câu chào theo tên; hỏi "số dư", "so du", "sd", "chi nhánh gần nhất", "lãi suất tiết kiệm", "chuyển tiền", "nạp điện thoại"; nút trong bong bóng mở đúng màn; câu không liên quan được trả lời lịch sự.

## H. Cuối cùng
- [ ] Đăng xuất từ Cá nhân: về Login, nút Back không quay lại Home.
- [ ] `.\gradlew.bat testDebugUnitTest` và `.\gradlew.bat lintDebug` xanh trước khi nộp.
- [ ] `local.properties` không nằm trong commit (`git ls-files | findstr local.properties` chỉ ra `local.properties.example`).
