# MAV Bank: Checklist test thủ công

Cập nhật: 27/10/2026. Làm theo thứ tự. Mỗi màn hình phải đạt trên **ba cỡ máy ảo**: Pixel 4a (nhỏ), Medium Phone, Pixel 8 Pro (lớn), chỉ chiều dọc. Ghi chú kết quả: OK, lỗi (kèm ảnh), hoặc chưa kiểm.

## Tài khoản demo trên Firebase (Firebase)

Nạp bằng script `firebase/seed` (`npm run seed`, xem `firebase/seed/README.md`), không có nút nạp trong app. Mật khẩu chung của mọi tài khoản mẫu: `Mav@12345`. Đăng nhập Firebase chỉ bằng số điện thoại (khách) hoặc tên đăng nhập (cán bộ), KHÔNG dùng CCCD. Thiết bị mới xác thực bằng vân tay (không có mã OTP).

| Vai trò | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | Email Auth `officer01@mavbank.app` |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | CIF 0012345. 3 tài khoản thanh toán: `3344345334` (4.055.000 ₫, hạn mức 50 triệu/lần, 100 triệu/ngày), `7788120944` (1.200.000 ₫), **`5588776611` (150.000.000 ₫, thử sinh trắc học)**; sổ tiết kiệm `5566001122` (50 triệu, 6 tháng, đáo hạn sau 6 ngày); khoản vay `9900112233` (850 triệu, giảm dần, 20 năm); 4 người nhận trong danh bạ; 5 thông báo |
| Khách 2 | `0933221100` | Trần Minh Khoa | CIF 0012301. Tài khoản thanh toán `1122334455` (8.500.000 ₫), người nhận nội bộ trong danh bạ của Khách 1 |
| Khách 3 | `0912345678` | Đỗ Thị Mai | CIF 0012346. Tài khoản thanh toán `6677889900` (0 ₫). **Cờ `mustChangePassword=true`**: lần đăng nhập đầu bắt buộc đổi mật khẩu. **Chưa có khuôn mặt** (`kyc` là bản giữ chỗ, không vector) |
