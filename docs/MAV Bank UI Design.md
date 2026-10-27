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
## Màn hình đã làm trong app (cập nhật 19/10/2026)
- Section 01 Auth: Splash, Login (kèm đăng nhập sinh trắc học), Quên mật khẩu, Xác thực thiết bị mới, Thiết lập Smart OTP; thêm màn Đổi mật khẩu bắt buộc (dùng lại màn Đổi mật khẩu) cho khách dùng mật khẩu tạm.
- Section 02: Home, Danh sách tài khoản, Chi tiết tài khoản, Thông báo, Cá nhân; thêm hộp "Nhận tiền" và hộp "Mở tài khoản tại quầy" (Figma chưa vẽ).
- Section 03 Chuyển tiền: đủ 9 màn. Section 04 Cán bộ: đủ 7 màn, thêm Tra cứu khách hàng.
- Section 05 Tiện ích: đủ 9 màn. Section 06: Chi nhánh gần nhất, Chỉ đường đi bộ, Trợ lý AI.
- Section 07: Thống kê, Chi tiết tiết kiệm, Chi tiết khoản vay, Lịch sử giao dịch, Xuất sao kê, Sao kê sẵn sàng; thêm hộp Chi tiết giao dịch và màn Kết quả trả nợ hoặc tất toán.
- Section 08: Thông tin cá nhân, Đổi mật khẩu, Hạn mức giao dịch, Thiết bị đã đăng nhập, Quản lý Smart OTP, Thêm người nhận; thêm Danh bạ người nhận (xem và xóa).

## Quyết định phát sinh khi làm app (so với Figma)
- Back ở Bản đồ: thêm nút Back (Figma chưa có). Bản đồ: bỏ icon sliders, chip Chi nhánh và ATM đều bật sẵn.
- Thống kê: số thu chi tính từ giao dịch mẫu, không khớp 18.548.990 ₫ và 9.230.000 ₫ trong Figma (Figma tự mâu thuẫn với danh sách lịch sử).
- Sao kê sẵn sàng: nút "Lưu vào máy" thay bằng "Mở" (xem PDF rồi lưu từ ứng dụng đọc PDF); chỉ có PDF.
- Đổi mật khẩu: điều kiện "Khác 3 mật khẩu gần nhất" thành "Khác mật khẩu hiện tại" (chưa có lịch sử mật khẩu); thêm thanh độ mạnh và điều kiện chữ số.
- Hạn mức giao dịch: Figma chỉ có một ô hạn mức ngày và ngưỡng 10 triệu; app thêm ô hạn mức mỗi giao dịch, chọn tài khoản, và ràng buộc theo policy (tối thiểu 1 triệu, tối đa 500 triệu mỗi giao dịch và 1 tỷ mỗi ngày). Thẻ "Mỗi giao dịch 10.000.000" của Figma là ngưỡng xác thực khuôn mặt (chỉ đọc).
- Quản lý Smart OTP: mã TOTP 6 số tự làm mới 30 giây là mã mock; thêm nút "Hủy kích hoạt" (nhập lại mật khẩu).
- Thông tin cá nhân: đúng Figma (Section 08) kèm nút "Chỉnh sửa email và địa chỉ" mở màn "Sửa thông tin cá nhân" (Section 09, Khối 13B). Khách chỉ sửa email và địa chỉ, xác nhận bằng Smart OTP, ghi audit `CUSTOMER_SELF_EDIT` (`SelfEditProfileUseCase`); SĐT, họ tên, CCCD, ngày sinh vẫn do cán bộ. `UpdateProfileUseCase` phục vụ màn "Sửa thông tin khách" của cán bộ, ghi audit `EDIT_CUSTOMER`.
- Rút tiền (Section 09, Khối 13B): ô "Rút tiền" thay ô "Hạn mức" ở Chi tiết tài khoản (màn Hạn mức mở từ Cá nhân); màn Rút tiền, Rút tiền thành công, và màn Rút tiền thất bại (ngoài Figma, cùng khung màn Chuyển tiền thất bại).
- Tất toán tiết kiệm trước hạn chỉ cần Smart OTP (không khuôn mặt), xem Product Definition mục 5.
- Khách mới nhận mật khẩu tạm bị buộc đổi mật khẩu ngay sau đăng nhập đầu tiên: không có nút Back, không vào được Home khi chưa đổi.

### Khối 13A: chỗ lệch Figma (UI chưa có trong Figma, dùng đúng component và token hiện có)
- Sửa thông tin khách: thêm nút **Khóa tài khoản** (`MAV.Button.Outline.Large`, chữ và viền `mav_state_warning`) chỉ hiện khi khách đang hoạt động; bấm hiện hộp thoại nhập lý do (bắt buộc), giống hộp "Mở khóa tài khoản" đã có. Khi khách đang bị khóa thì ẩn nút này và hiện khối Mở khóa như cũ.
- Nạp tiền VNPay: KHÔNG có màn mới. Sau "Tiếp tục" đi qua đúng hai màn xác thực dùng chung của chuyển tiền (Khuôn mặt nếu vượt ngưỡng, rồi Smart OTP) trước khi mở cổng. Xác thực thất bại thì hiện lại bảng kết quả của màn cổng với câu "Xác thực không thành công nên chưa mở cổng thanh toán".
- Chi tiết tiết kiệm: thêm thẻ **Lãi theo tháng** (bảng 3 cột: Tháng, Lãi trong tháng, Lãi tích lũy) dưới thẻ thông tin; tháng đã qua dùng chữ `mav_text_primary`, tháng chưa tới dùng `mav_text_secondary`.
- Chi tiết khoản vay: thêm nhãn nhỏ **Mỗi tháng** / **Mỗi 2 tuần** (`MAV.TextAppearance.CaptionDefault`) ngay cạnh số tiền phải trả mỗi kỳ.
- Trợ lý: thêm chip gợi ý **Hạn mức hôm nay** và các nút link mới (Lịch sử giao dịch, Giao dịch trong tháng, Sổ tiết kiệm, Khoản vay, Đổi hạn mức) cùng kiểu nút link đã có.
- Chụp CCCD: khung ảnh nay là xem trước camera thật (bỏ biểu tượng và dòng "Ảnh mô phỏng"), nhãn hướng dẫn chuyển xuống dưới khung; chạm vào ô Mặt trước/Mặt sau đã chụp để chụp lại (hướng dẫn nằm trong dòng gợi ý).

## Prototype
- 133 liên kết: login, chuyển tiền (Face 2.5s, Smart OTP 2s tự chuyển), tiện ích, luồng cán bộ, bản đồ, sao kê, liên ngân hàng.
- Flow starting points: Splash (Khách hàng), Officer Home, Fail, Map. Màn Map chưa có nút back, dùng Restart.
## Chưa làm
- Màn lỗi mạng và trạng thái rỗng riêng, dark mode, hoàn tất eKYC cho khách chờ, QR nhận tiền (xem docs/BACKLOG.md).
- Section 04 (Figma 115:1432, 115:1487, 115:1536): Tra cứu khách hàng làm lại theo Figma (nhãn "CIF, CCCD hoặc số điện thoại", dòng "Tìm thấy N khách hàng", thẻ khách có SĐT che giữa, huy hiệu Hoạt động / Chờ eKYC, ghi chú cuối); bấm một khách mở Sửa thông tin khách thay vì mở tài khoản (mở tài khoản đi từ Tổng quan). Sửa thông tin khách: chỉ SĐT, email, địa chỉ, lý do bắt buộc. Lãi suất tiết kiệm: 5 kỳ hạn (Không kỳ hạn, 1, 3, 6, 12 tháng), lưu một lần. Lệch Figma: huy hiệu "Đã khóa" đã có từ Khối 11; nút "Mở khóa" của Officer ở màn Sửa thông tin khách là bổ sung ngoài Figma; Tổng quan: tile "Lãi suất tiết kiệm" ở hàng thứ ba, rộng hết hàng, icon percent (đã khớp Figma 19:566); dòng "Không kỳ hạn" là lãi suất tất toán trước hạn (interestRates kỳ hạn 0), Mở tài khoản không liệt kê kỳ hạn này; hai màn không có trạng thái thành công hay lỗi trong Figma nên dùng Toast và lỗi dưới ô.
