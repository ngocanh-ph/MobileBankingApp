# MAV Bank: UI Design (Figma)

File: https://www.figma.com/design/JHXA8omuGZISghmzykQA1J/MAV-Bank-UI (account edu, một page "MAV Bank UI", chia bằng Section)
Frame chuẩn: 360 x 800. Ngôn ngữ UI: tiếng Việt. Font: Plus Jakarta Sans.

## Design System (Section 00)
- Variables: Primitives (33 màu), Color (37 semantic), Spacing (8), Radius (7), có ANDROID code syntax.
- Text styles (12), Effect styles: Shadow/Card, Shadow/Float, Shadow/Brand-Glow.
- 44 icon (stroke 24px, bind color/icon/default).
- Components: Button (Primary/Dark/Outline/Soft x Large/Small x Default/Disabled), Input (Default/Focused/Error/Disabled), Chip (hug width), Account Card (Glass/Dark), Stat Card, Bottom Nav (nhãn dưới icon, FAB Chuyển tiền ở giữa), Icon Tile (7 loại tiện ích), Transaction Row, Page Header, Section Header, Status Bar.
- Logo/MAV: component 96x96 dùng ảnh logo-MAV.png. Đang dùng ở Splash (96px) và Login (56px). Icon ngân hàng ở pin bản đồ giữ nguyên.
- Hạn chế còn lại: PNG logo có viền răng cưa do tách nền, nên thay bằng SVG hoặc PNG trong suốt khi có.
## Màn hình (~50)
| Section | Màn hình |
|---|---|
| 01 Auth (5) | Splash, Login, Quên mật khẩu, Xác thực thiết bị mới (OTP), Thiết lập Smart OTP (PIN) |
| 02 Trang chủ & Tài khoản (5) | Home, Danh sách tài khoản, Chi tiết tài khoản, Thông báo, Cá nhân (Settings) |
| 03 Chuyển tiền (9) | Chọn người nhận (danh bạ, hiện tên ngân hàng), Chuyển đến tài khoản mới, Chọn ngân hàng, Nhập số tiền, Xác nhận, Xác thực khuôn mặt (liveness), Smart OTP, Thành công, Thất bại |
| 04 Cán bộ (7) | Tổng quan, Tạo khách hàng, eKYC chụp CCCD, eKYC khuôn mặt, Mở tài khoản, Tạo khoản vay thế chấp, Tạo thành công |
| 05 Tiện ích (9) | Danh sách, Tiền điện (hóa đơn), Nạp điện thoại, Vé máy bay, Vé phim, Khách sạn, Mua sắm, Xác nhận đơn hàng, Nạp tiền VNPay (sandbox) |
| 06 Bản đồ & Trợ lý AI (3) | Chi nhánh gần nhất (có Hotline 1900 6868 và nút Gọi), Chỉ đường đi bộ, Chatbot |
| 07 Thống kê, Tiết kiệm & Vay (6) | Thống kê, Chi tiết tiết kiệm, Chi tiết khoản vay, Lịch sử giao dịch, Xuất sao kê, Sao kê sẵn sàng |
| 08 Cài đặt & Bảo mật (6) | Thông tin cá nhân, Đổi mật khẩu, Hạn mức giao dịch, Thiết bị đã đăng nhập, Quản lý Smart OTP, Thêm người nhận |

## Quyết định thiết kế
- Một page, Section để nhóm (gói Starter giới hạn 3 page).
- Không có màn chọn ngôn ngữ riêng, Settings theo mẫu ngân hàng thật.
- FAB giữa thanh nav = Chuyển tiền.
- Quy tắc sinh trắc học: > 10 triệu/lần, > 20 triệu/ngày hoặc thiết bị mới.
- Khách hàng không tự đăng ký, tài khoản do cán bộ tạo ở quầy (mật khẩu tạm, đổi ở lần đầu).
- Bản đồ vẽ tay kiểu OSM để minh họa, bản thật dùng osmdroid + OpenRouteService.
- Nút Gọi ở bản đồ dùng ACTION_DIAL (mở bàn phím gọi, không cần permission, người dùng tự bấm gọi).
- Chuyển liên ngân hàng (kiểu Napas) là mô phỏng: danh sách ngân hàng, tra tên người nhận từ tài khoản mock, số lạ trả "Không tìm thấy tài khoản", chỉ trừ tiền bên gửi, phí theo bảng trong config.
- Sao kê: chọn kỳ và định dạng, xuất PDF cục bộ bằng PdfDocument, chia sẻ qua FileProvider (ưu tiên thấp). Dữ liệu dùng fromBalanceAfter/toBalanceAfter lưu trong transactions.
- Chi tiết tài khoản (Section 02) dùng Account Card kiểu Dark cho mọi loại tài khoản (Checking, Saving, Mortgage), theo frame Figma. Glass chỉ dùng ở Home và thẻ trong danh sách; mô tả component Account Card ("Glass cho Checking, Dark cho Saving/Mortgage") áp dụng cho Home, không áp dụng cho màn Chi tiết (quyết định 14/10/2026).
## Prototype
- 133 liên kết: login, chuyển tiền (Face 2.5s, Smart OTP 2s tự chuyển), tiện ích, luồng cán bộ, bản đồ, sao kê, liên ngân hàng.
- Flow starting points: Splash (Khách hàng), Officer Home, Fail, Map. Màn Map chưa có nút back, dùng Restart.
## Chưa làm
- Officer tra cứu khách hàng, màn lỗi mạng/empty state, dark mode, nút back cho Map.