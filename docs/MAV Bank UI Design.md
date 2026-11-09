# MAV Bank: UI Design (Figma V3)

File: https://www.figma.com/design/JHXA8omuGZISghmzykQA1J/MAV-Bank-UI (chỉ còn Section 00 Design System và 7 Section V3, 46 màn; V2 đã xóa ngày 28/10/2026).
Frame chuẩn: 360 x 800. Ngôn ngữ UI: tiếng Việt. Font: Plus Jakarta Sans. Theme Theme.MAVBank (chỉ light).

## Design System (Section 00)
- Variables: màu primitive (prim_*, chỉ dùng trong colors.xml), màu semantic mav_<nhóm>_<tên>, Spacing mav_space_*, Radius mav_radius_*, có ANDROID code syntax.
- Text style MAV.TextAppearance.*, Effect: Shadow/Card, Shadow/Float, Shadow/Brand-Glow.
- Icon stroke 24px, màu mav_icon_default.
- Component: Button (Primary/Dark/Outline/Soft, Large/Small), Input, Chip, Account Card, Stat Card, Bottom Nav, Icon Tile (7 loại tiện ích), Transaction Row, Page Header, Section Header, Status Bar.
- Nền màn hình dùng gradient tím nhạt sang trắng (bg_screen_gradient). Nút hành động chính của form nằm trong footer cố định (bg_footer_sheet), không cuộn theo nội dung.

## Điều hướng
- Single Activity, thanh nav 5 mục ngang hàng: Trang chủ, Tài khoản, VNPay (nút tròn tím ở giữa, mở nạp tiền qua VNPay), Tiện ích, Cá nhân.
- Chuyển tiền vào từ hero của Home (nút "Chuyển tiền") và từ Chi tiết tài khoản.
- Nút Đăng xuất (vòng tròn kính mờ, góc phải hero) có ở Home khách và Tổng quan cán bộ, bấm hiện hộp xác nhận. Tab Cá nhân vẫn có nút Đăng xuất riêng.

## Màn hình theo nhóm (V3)
| Nhóm | Màn hình |
|---|---|
| Auth | Splash, Đăng nhập (kèm sinh trắc học), Quên mật khẩu, Xác thực thiết bị mới, Thiết lập Smart OTP (PIN 6 ô), Đổi mật khẩu |
| Trang chủ và tài khoản | Home, Danh sách tài khoản, Chi tiết tài khoản, Thông báo |
| Cá nhân | Thông tin cá nhân (gộp một màn, có ảnh đại diện và đổi ảnh bằng bottom sheet), thẻ bảo mật (bật/tắt sinh trắc học), Đổi mật khẩu |
| Giao dịch | Chuyển tiền (tab Cùng ngân hàng, Liên ngân hàng; không có danh bạ), Nạp tiền (VNPay), Rút tiền, Xác thực khuôn mặt, Smart OTP, Thành công, Thất bại |
| Nhận tiền | Tài khoản nhận và số tài khoản, sao chép số tài khoản, nạp từ tài khoản khác của mình, nạp qua VNPay sandbox |
| Tiện ích | Danh sách, Hóa đơn (điện, nước), Nạp điện thoại, Vé phim (chọn ghế), Khách sạn, Vé máy bay (một chiều, khứ hồi), Đơn hàng, Xác nhận thanh toán |
| Bản đồ và Trợ lý | Chi nhánh gần nhất, Đường đi bộ, Trợ lý MAV (chatbot) |
| Thống kê, tiết kiệm, vay | Thống kê, Chi tiết tiết kiệm, Chi tiết khoản vay, Lịch sử giao dịch, Xuất sao kê, Sao kê sẵn sàng |
| Cán bộ | Tổng quan, Tạo khách hàng, eKYC khách hàng, Tạo khách hàng thành công, Tra cứu khách hàng, Sửa thông tin khách, Mở tài khoản, Tạo khoản vay thế chấp, Lãi suất tiết kiệm |

## Đã bỏ khỏi UI (không có trong Figma V3)
Hạn mức giao dịch (màn và chip chatbot), Thiết bị đã đăng nhập, Danh bạ người nhận, Quản lý Smart OTP, màn thử eKYC (EkycLab), ô tìm kiếm / chip lọc / nút Gọi / danh sách bước rẽ ở Bản đồ, lịch trả nợ của cán bộ, "Đăng ký lại khuôn mặt" ở Sửa thông tin khách, cổng mua sắm theo kho (thay bằng đơn hàng có sẵn của khách).

## Quyết định thiết kế
- Quy tắc sinh trắc học: > 10 triệu/lần, > 20 triệu/ngày hoặc thiết bị mới. Giữ PIN Smart OTP, chỉ đổi giao diện sang 6 ô che bằng dấu chấm, không hết hạn, không gửi lại.
- Khách hàng không tự đăng ký, tài khoản do cán bộ tạo ở quầy (mật khẩu tạm, đổi ở lần đầu).
- Chuyển liên ngân hàng (kiểu Napas) là mô phỏng, chỉ trừ tiền bên gửi. Cùng ngân hàng: thẻ MAV Bank khóa, phí 0.
- Nạp tiền dùng VNPay sandbox thật; khi chưa có khóa thì dùng trang cổng mock có bước OTP. Khóa để trong local.properties.
- Rút tiền không có "Hình thức nhận tiền".
- Mật khẩu: theo PasswordPolicy của app (Figma Đổi mật khẩu cần khớp, đang chờ chỉnh).
- Bản đồ dùng Google Maps SDK + Routes API (chỉ đường đi bộ, đường chấm xanh như Google Maps). Nút Chỉ đường đi bộ mở màn đường đi với thẻ quãng đường, thời gian, giờ mở cửa.
- eKYC cán bộ: Tạo khách hàng, "Tiếp tục: eKYC" mở màn eKYC khách hàng (hai ô CCCD, quét khuôn mặt, quay lại màn eKYC). "Hoàn tất eKYC" mới tạo khách và cần đủ CCCD lẫn khuôn mặt. Không còn lối bỏ qua khuôn mặt.
- Chi tiết tài khoản dùng Account Card kiểu Dark cho mọi loại tài khoản; Glass chỉ ở Home và danh sách.
- Sao kê xuất PDF cục bộ bằng PdfDocument, chia sẻ qua FileProvider.

## Chỗ app lệch hoặc bổ sung so với Figma (đã hoặc cần người dùng duyệt)
- Sửa thông tin khách: vẫn có nút Khóa/Mở khóa tài khoản (Figma không vẽ).
- Tổng quan cán bộ: hero dùng lại ảnh của Home, dòng chi nhánh dùng chuỗi "Chi nhánh Q.7" (chưa có dữ liệu thật).
- Tra cứu khách và Tạo khách thành công mới đổi nền, chưa có banner như Figma.
- Chụp CCCD: khung ảnh là xem trước camera thật, chạm ô đã chụp để chụp lại.
- Thống kê: số thu chi tính từ giao dịch mẫu, không khớp số trong Figma.

## Chưa làm
- Màn lỗi mạng và trạng thái rỗng riêng, dark mode (xem docs/BACKLOG.md).
- Kiểm tra từng màn trên 3 cỡ máy: Pixel 4a, Medium Phone, Pixel 8 Pro.
