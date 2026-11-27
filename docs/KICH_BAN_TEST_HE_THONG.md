# Kịch bản test hệ thống MAV Bank (bám đề bài và rubric)

Phạm vi: chỉ test ứng dụng chạy thật, bỏ qua báo cáo và diagram.
Cách dùng: chạy tuần tự từ mục 0. Mỗi ca ghi **Đạt / Lỗi**, chụp màn hình khi lỗi. Cột "Điểm" cho biết ca thuộc mục nào của rubric.

> Dữ liệu mẫu (số tài khoản, mã hóa đơn, mật khẩu) lấy theo dữ liệu mẫu đã nạp trên Firebase (`firebase/seed`) và các nhà cung cấp mock trong `data/mock`.

## 0. Chuẩn bị

**Thiết bị:** 3 emulator Pixel 4a (nhỏ), Medium Phone, Pixel 8 Pro (lớn) và ít nhất 1 máy thật có vân tay hoặc khuôn mặt. Chỉ phone dọc.
**Chế độ:** `USE_FIREBASE=true` (dữ liệu thật trên Firestore) cho toàn bộ ca có chữ "DB"; chạy thêm một lượt mock cho nhanh.
**Tài khoản test:** mật khẩu chung của mọi tài khoản mẫu là `Mav@12345`. Đăng nhập khách bằng **số điện thoại** (không dùng CCCD), cán bộ bằng **tên đăng nhập**. Mọi khách mẫu đang ở trạng thái mật khẩu tạm (`mustChangePassword=true`): lần đăng nhập đầu bị buộc đổi mật khẩu, rồi tạo PIN Smart OTP. Sau khi đổi, `Mav@12345` không còn dùng được cho khách đó cho tới khi nạp lại dữ liệu mẫu (`node seed.mjs` trong `firebase/seed`).

| Vai | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | Email Auth `officer01@mavbank.app`; tạo khách, mở tài khoản, nạp tiền mặt, lập khoản vay, sửa lãi suất, mở khóa |
| Khách 1 (A) | `0901234567` | Phạm Ngọc Anh | CIF 0012345; đủ cả 3 loại tài khoản, nhiều tài khoản mỗi loại, có khuôn mặt giả lập |
| Khách 2 (B) | `0933221100` | Mai Thu Minh | CIF 0012301; dùng làm người nhận cùng ngân hàng; có khuôn mặt giả lập |
| Khách 3 (C) | `0912345678` | Huỳnh Thị Kiều Vy | CIF 0012346; chưa có khuôn mặt (dùng cho KY-05) |
| Khách D | tự tạo ở PF-07 | tự nhập | Mật khẩu tạm do app sinh ra; kiểm đổi mật khẩu bắt buộc |

**Các loại tài khoản trong dữ liệu mẫu** (số tài khoản 10 chữ số, ngân hàng MAV):

| Chủ | Số tài khoản | Loại | Tên | Số dư / số tiền | Ghi chú |
|---|---|---|---|---|---|
| Khách 1 | `3344345334` | Thanh toán | Thanh toán chính | 4.055.000 ₫ | hạn mức 50 triệu/lần, 100 triệu/ngày; có lịch sử giao dịch mẫu |
| Khách 1 | `7788120944` | Thanh toán | Thanh toán phụ | 1.200.000 ₫ | hạn mức mặc định 500 triệu/lần, 1 tỷ/ngày |
| Khách 1 | `5588776611` | Thanh toán | Thanh toán dự phòng | 150.000.000 ₫ | dùng thử giao dịch lớn, sinh trắc học |
| Khách 1 | `5566001122` | Tiết kiệm | Tiết kiệm 6 tháng | gốc 50.000.000 ₫ | lãi 5,2%/năm, 6 tháng, gửi 15/05/2026, đáo hạn 15/11/2026, trả về `3344345334` |
| Khách 1 | `9900112233` | Khoản vay | Vay thế chấp | dư nợ 850.000.000 ₫ | 8,5%/năm, 20 năm, giảm dần, **trả mỗi tháng**, kỳ đầu 07/12/2026: 9.562.500 ₫, trả từ `3344345334` |
| Khách 1 | `9900445566` | Khoản vay | Vay tiêu dùng (mỗi 2 tuần) | dư nợ 120.000.000 ₫ | 9%/năm, 2 năm, niên kim, **trả mỗi 2 tuần**, kỳ tới 19/11/2026: 2.525.593 ₫ |
| Khách 2 | `1122334455` | Thanh toán | Thanh toán chính | 10.000.000 ₫ | |
| Khách 2 | `2200110011` | Tiết kiệm | Tiết kiệm 6 tháng | gốc 10.000.000 ₫ | cùng điều kiện sổ của Khách 1 |
| Khách 2 | `2200220022` | Khoản vay | Vay thế chấp | dư nợ 170.000.000 ₫ | 8,5%/năm, 20 năm, giảm dần, trả mỗi tháng, trả từ `1122334455` |
| Khách 3 | `6677889900` | Thanh toán | Thanh toán | 10.000.000 ₫ | |
| Khách 3 | `3300110011` | Tiết kiệm | Tiết kiệm 6 tháng | gốc 10.000.000 ₫ | cùng điều kiện sổ của Khách 1 |
| Khách 3 | `3300220022` | Khoản vay | Vay thế chấp | dư nợ 170.000.000 ₫ | 8,5%/năm, 20 năm, giảm dần, trả mỗi tháng, trả từ `6677889900` |

Lưu ý: ngày trong dữ liệu mẫu là ngày cố định lúc nạp. Sổ tiết kiệm 6 tháng đáo hạn 15/11/2026, nên từ 16/11/2026 chúng đã quá hạn (dùng để test đáo hạn và tất toán, không phải lãi "còn 6 ngày"). Muốn sổ chưa đáo hạn thì để cán bộ mở sổ mới (PF-10).

**Tài khoản liên ngân hàng mô phỏng** (danh bạ Napas, dùng để chuyển sang ngân hàng khác; chỉ trừ bên gửi):

| Ngân hàng | Số tài khoản | Chủ tài khoản |
|---|---|---|
| Vietcombank (VCB) | `998877665544` | Lê Thu Hà |
| Vietcombank (VCB) | `007100123456` | Trần Thị Bình |
| Techcombank (TCB) | `01234567890` | Nguyễn Văn Nam |
| MB Bank (MB) | `556677889900` | Phạm Khánh Linh |

**Mã hóa đơn điện, nước** (Tiện ích, Thanh toán hóa đơn; nhập mã, có thể viết thường hoặc có khoảng trắng, app tự chuẩn hóa):

| Dịch vụ | Mã khách hàng | Chủ hộ | Kỳ cước | Hạn thanh toán | Số tiền |
|---|---|---|---|---|---|
| Điện (EVN) | `PE0123456789` | Phạm Ngọc Anh | 09/2026 | 20/10/2026 | 842.000 ₫ |
| Điện (EVN) | `PE0987654321` | Mai Thu Minh | 09/2026 | 20/10/2026 | 1.260.500 ₫ |
| Điện (EVN) | `PE0555000111` | Huỳnh Thị Kiều Vy | 09/2026 | 20/10/2026 | 478.300 ₫ |
| Nước (SAWACO) | `WA0123456789` | Phạm Ngọc Anh | 09/2026 | 25/10/2026 | 215.000 ₫ |
| Nước (SAWACO) | `WA0777888999` | Võ Quốc Bảo | 09/2026 | 25/10/2026 | 138.600 ₫ |

Quy tắc mã: 8 đến 14 ký tự chữ hoa và số. Mã điện chỉ dùng ở mục Điện, mã nước chỉ ở mục Nước (nhập nhầm loại báo "không tìm thấy"). Mỗi mã chỉ thanh toán được **một lần**, trả rồi tra lại báo "đã thanh toán". Trạng thái đã trả được giữ trong bộ nhớ app, nên tắt hẳn app rồi mở lại thì các mã dùng được lại. Mã để thử lỗi: `PE0000000000` (không tồn tại), `PE12` (sai định dạng, ít hơn 8 ký tự).

**Mã đơn hàng thương mại điện tử** (Tiện ích, Thanh toán đơn hàng; chọn đúng sàn rồi nhập mã đơn, sai sàn báo "không tìm thấy"):

| Sàn | Mã đơn | Người bán | Số tiền |
|---|---|---|---|
| Shopee | `SPX2610278841` | ABC Store | 590.000 ₫ |
| Shopee | `SPX2610270002` | Fashion House | 349.000 ₫ |
| Lazada | `LZD8800123456` | Gia Dụng Xanh | 1.250.000 ₫ |
| Lazada | `LZD8800654321` | Tech Zone | 2.490.000 ₫ |
| Tiki | `TKI7700112233` | Nhà Sách Phương Nam | 215.000 ₫ |
| Tiki | `TKI7700445566` | Tiki Trading | 830.000 ₫ |

Quy tắc mã: tối thiểu 8 ký tự. Mỗi mã đơn chỉ thanh toán một lần (như hóa đơn). Mã để thử lỗi: `SPX0000000000` (không tồn tại), `SPX2610278841` chọn sàn Lazada (sai sàn).

**Ghi nhận trước test:** số dư 3 tài khoản của Khách A, tổng giao dịch trong ngày, trạng thái `policy`, `interestRates`.

---

## 1. User profiles (1 điểm)

| ID | Bước | Kết quả mong đợi | Điểm |
|---|---|---|---|
| PF-01 | Mở app, đăng nhập Khách A | Vào Trang chủ khách: hero, tài khoản, tiện ích, nav 5 mục | Profiles |
| PF-02 | Đăng nhập Cán bộ | Vào Tổng quan cán bộ (5 nghiệp vụ), **không** có nav khách | Profiles |
| PF-03 | Khách A: tìm mọi lối vào khu cán bộ (nav, link chatbot) | Không có lối vào | Profiles |
| PF-04 | Cán bộ: Tạo khách hàng mới, nhập thiếu họ tên | Báo lỗi dưới ô, không cho tiếp tục | Profiles |
| PF-05 | Nhập CCCD sai độ dài, SĐT sai định dạng, ngày sinh tương lai | Mỗi lỗi báo đúng ô | Profiles |
| PF-06 | Nhập SĐT hoặc CCCD đã tồn tại | Báo trùng, không tạo | Profiles |
| PF-07 | Tạo khách hợp lệ, chụp CCCD 2 mặt, quét khuôn mặt, Hoàn tất | Màn "Đã tạo khách hàng" có CIF, tên đăng nhập, mật khẩu tạm, eKYC hoàn tất | Profiles, Security |
| PF-08 | DB: kiểm Firestore sau PF-07 | Có `users`, `kyc` (vector, ảnh), `auditLogs` (tạo khách), không có mật khẩu rõ | DB |
| PF-09 | Đăng xuất cán bộ (nút hero, hộp xác nhận) | Về Đăng nhập; Hủy thì ở lại | Profiles |
| PF-10 | Cán bộ: Mở tài khoản (thanh toán, rồi tiết kiệm có kỳ hạn) cho Khách D | Tài khoản có số 10 chữ số duy nhất, hiện ở Khách D | Profiles, Account |
| PF-11 | Cán bộ: Tạo khoản vay thế chấp (giảm dần, rồi niên kim) | Tạo thành công, số tiền kỳ tới đúng công thức (mục 3) | Profiles, Account |
| PF-12 | Cán bộ: Tra cứu khách theo SĐT, CCCD, CIF, tên một phần | Tìm thấy đúng; không thấy thì thông báo trống | Profiles |
| PF-13 | Cán bộ: Sửa SĐT, email, địa chỉ của khách theo yêu cầu, có lý do | Lưu được, khách thấy dữ liệu mới; họ tên, CCCD, ngày sinh bị khóa | Profiles |
| PF-14 | DB: kiểm `auditLogs` sau PF-13 | Ghi người sửa, trường đổi, lý do, thời gian | DB |
| PF-15 | Khách: Cá nhân, xem thông tin (họ tên, CCCD, ngày sinh chỉ đọc) | Hiển thị đúng | Profiles |
| PF-16 | Khách: sửa email và địa chỉ, Lưu | Hỏi Smart OTP, thành công thì dữ liệu mới hiện và có audit | Profiles, Security |
| PF-17 | Khách: sửa SĐT | Ô SĐT chỉ đọc hoặc bị từ chối (SĐT là tên đăng nhập) | Profiles |
| PF-18 | Khách: sửa email sai định dạng, địa chỉ rỗng | Báo lỗi, không lưu | Profiles |
| PF-19 | Khách: đổi ảnh đại diện (chụp, thư viện, xóa) | Ảnh mới hiện ở Cá nhân, Trang chủ; xóa thì về ảnh mặc định tím | Profiles |
| PF-20 | Khách không tự đăng ký được | Đăng nhập chỉ có SĐT, mật khẩu; không có link đăng ký | Profiles |
| PF-21 | DB Rules: khách ghi `role` hoặc sửa số dư, sửa hồ sơ người khác | Bị từ chối (chạy `npm test` trong `firebase/rules-test`) | DB, Profiles |

## 2. Security (1 điểm)

### 2.1 Đăng nhập và mật khẩu
| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| SC-01 | Đăng nhập đúng | Vào app, lần sau màn "đã nhớ" hiện ảnh, tên, SĐT che bớt `090 **** 567` | Security |
| SC-02 | Sai mật khẩu 1 lần | Báo "sai thông tin", không lộ SĐT có tồn tại | Security |
| SC-03 | Sai liên tiếp đến ngưỡng khóa | Tài khoản bị khóa tạm, báo thời gian; đúng mật khẩu vẫn không vào | Security |
| SC-04 | Bỏ trống mật khẩu | Lỗi "không được để trống" | Security |
| SC-05 | "Đổi tài khoản" ở màn đã nhớ | Về dạng nhập SĐT, ảnh và tên cũ biến mất | Security |
| SC-06 | Khách D lần đầu, mật khẩu tạm | **Bắt buộc** đổi mật khẩu, không vào được Home, không có nút Back | Security |
| SC-07 | Đổi mật khẩu: lần lượt nhập mật khẩu thiếu chữ hoa, thiếu thường, thiếu số, thiếu ký tự đặc biệt, ngắn hơn 8, trùng mật khẩu cũ | Danh sách điều kiện tick đúng, nút bị chặn khi chưa đạt, thanh độ mạnh đổi | Security |
| SC-08 | Mật khẩu mới hợp lệ, nhập lại không khớp | Báo không khớp | Security |
| SC-09 | Đổi thành công, đăng xuất, đăng nhập mật khẩu cũ rồi mới | Cũ bị từ chối, mới vào được | Security |
| SC-10 | Đăng xuất (Trang chủ, hộp xác nhận) | Mất phiên; nút Back không quay vào Home | Security |
| SC-11 | Ra nền quá hạn khóa (AppLock) rồi quay lại | Hỏi mở khóa (PIN Smart OTP); sai thì đăng xuất | Security |
| SC-12 | Chụp màn hình ở Chuyển tiền, OTP, Quét mặt | Bị chặn hoặc đen (`FLAG_SECURE`) | Security |

### 2.2 eKYC khuôn mặt
| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| KY-01 | Cán bộ quét khuôn mặt khách khi tạo (đủ sáng, nhìn thẳng) | Lưu hồ sơ khuôn mặt, ảnh lưu cùng hồ sơ | Security |
| KY-02 | Từ chối quyền camera | Báo cần quyền, có cách mở cài đặt, không crash | Security |
| KY-03 | Quét thiếu sáng, che mặt, 2 người trong khung | Không đăng ký được, hướng dẫn rõ | Security |
| KY-04 | Chụp CCCD mờ, thiếu một mặt | Không cho Hoàn tất eKYC | Security |
| KY-05 | Khách chưa có dữ liệu mặt thực hiện giao dịch vượt ngưỡng | Báo "chưa có dữ liệu khuôn mặt, đến quầy"; giao dịch dưới ngưỡng vẫn chạy | Security |
| KY-06 | Giao dịch vượt ngưỡng, đúng chủ: liveness (người thật, thử thách ngẫu nhiên), khớp | Màn "Khuôn mặt đã khớp", sang OTP | Security |
| KY-07 | Người khác quét mặt | "Chưa khớp, còn 2 lần thử" | Security |
| KY-08 | Sai 3 lần | Giao dịch bị hủy (FACE_VERIFY_FAILED), tiền không trừ, có bản ghi thất bại | Security |
| KY-09 | Dùng ảnh in hoặc ảnh màn hình khác để quét | Liveness từ chối | Security |

### 2.3 Smart OTP (2FA) và quy tắc sinh trắc
| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| OT-01 | Lần đầu vào app: thiết lập PIN Smart OTP 6 số | PIN yếu (111111, 123456) bị cảnh báo; nhập lại phải khớp | Security |
| OT-02 | Mọi giao dịch trừ tiền (chuyển tiền, thanh toán tiện ích, nạp qua cổng) | **Luôn** hỏi OTP trước khi ghi giao dịch | Security, Transaction |
| OT-03 | Nhập đúng PIN | Giao dịch thành công, PIN hiện dấu chấm khi nhập | Security |
| OT-04 | Nhập sai | Dòng đỏ "Sai mã, còn N lần thử", ô viền đỏ | Security |
| OT-05 | Sai quá số lần | Khóa Smart OTP tạm, giao dịch hủy; cán bộ mở khóa nếu có chức năng | Security |
| OT-06 | Bấm Back ở màn OTP | Hủy giao dịch, tiền không trừ | Security |
| OT-07 | Vân tay mở Smart OTP (đã bật ở Cá nhân) | Mở được; hủy vân tay thì nhập PIN | Security |
| OT-08 | DB: kiểm bản ghi giao dịch | Ghi `authMethod` đúng (OTP, OTP_FACE) | DB |

**Bảng sinh trắc (chạy trên Khách A, ghi tổng đã chuyển trong ngày trước khi test):**
| ID | Số tiền | Điều kiện | Kỳ vọng |
|---|---|---|---|
| BI-01 | 10.000.000 | thiết bị quen | Chỉ OTP |
| BI-02 | 10.000.001 | | Khuôn mặt rồi OTP |
| BI-03 | 9.000.000 hai lần liên tiếp | tổng ngày 18 triệu | Chỉ OTP |
| BI-04 | 3.000.000 (tổng ngày thành 21 triệu) | | Khuôn mặt (vượt 20 triệu) |
| BI-05 | 100.000 sau BI-04 | cùng ngày | Vẫn cần khuôn mặt |
| BI-06 | 100.000 hôm sau | | Chỉ OTP |
| BI-07 | Mọi số tiền | đăng nhập thiết bị mới | Khuôn mặt |
| BI-08 | Rút 11.000.000 | | Banner "cần quét mặt", rồi OTP |
| BI-09 | Thanh toán hóa đơn trên 10 triệu | | Khuôn mặt rồi OTP |

## 3. Account management (0.5 điểm)

| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| AC-01 | Danh sách tài khoản | Đủ 3 loại: thanh toán, tiết kiệm, khoản vay; số dư khớp Firestore | Account |
| AC-02 | Chi tiết thanh toán | Số dư khả dụng, nút Nạp và Rút, lịch sử giao dịch | Account |
| AC-03 | Chi tiết tiết kiệm | Tiền gửi, lãi suất %/năm, kỳ hạn, ngày gửi, đáo hạn, lãi mỗi tháng | Account |
| AC-04 | Bảng lãi theo tháng | Lãi tháng = tiền gửi × lãi suất × ngày/365 (kiểm với 2 tháng); dòng cuối khớp lãi trọn kỳ hạn | Account |
| AC-05 | Cán bộ đổi lãi suất 12 tháng (ví dụ 5,5% thành 6%), Lưu | Sổ mới mở dùng 6%; **sổ đang gửi giữ lãi cũ** | Account |
| AC-06 | Đổi lãi suất sai (âm, trên 100, rỗng) | Báo lỗi | Account |
| AC-07 | DB: `interestRates`, `auditLogs` sau AC-05 | Đã cập nhật, có audit | DB |
| AC-08 | Khoản vay giảm dần, 500 triệu, 9%/năm, 10 năm, trả tháng | Kỳ 1 khoảng 7,92 triệu (gốc 4,17 + lãi 3,75) | Account |
| AC-09 | Khoản vay niên kim cùng điều kiện | Khoảng 6,33 triệu mỗi tháng, lịch trả đủ 120 kỳ, dư nợ cuối bằng 0 | Account |
| AC-10 | Khoản vay trả mỗi 2 tuần (Khách 1, `9900445566`) | Nhãn "Mỗi 2 tuần", số kỳ ×26, lãi chia 26 | Account |
| AC-11 | Chip "Mỗi tháng / Mỗi 2 tuần" | Hiển thị số tiền từng cách | Account |
| AC-12 | Lịch sử: chip Tất cả, Tiền vào, Tiền ra | Lọc đúng, nhóm theo ngày, bấm dòng xem chi tiết có mã tham chiếu | Account |
| AC-13 | Biểu đồ thu chi 6 tháng và 2 thẻ tổng | Khớp tổng giao dịch tháng này (tự cộng tay để đối chiếu); chuyển giữa tài khoản của chính mình không tính | Account |
| AC-14 | Khách mới chưa có giao dịch | Trạng thái rỗng, biểu đồ không lỗi | Account |
| AC-15 | **Nạp tiền** qua VNPay (mục 5) | Số dư tăng đúng | Account, Transaction |
| AC-16 | Sổ tiết kiệm chưa đáo hạn, **Rút một phần** 2.000.000 (gốc còn lại từ 1.000.000) | Qua Smart OTP; tài khoản thanh toán tăng gốc rút cộng lãi không kỳ hạn, gốc sổ giảm đúng, lãi suất và kỳ hạn sổ giữ nguyên | Account |
| AC-17 | Rút một phần: nhập 0, vượt gốc, để lại gốc dưới 1.000.000 | Nút Tiếp tục bị khóa, báo lý do dưới ô số tiền, số dư không đổi | Account |
| AC-18 | **Tất toán trước hạn** một sổ tiết kiệm | Chỉ cần Smart OTP (không quét mặt dù trên 10 triệu); nhận gốc cộng lãi không kỳ hạn về tài khoản thanh toán, sổ chuyển sang đã đóng | Account |
| AC-19 | Khách: Tài khoản, chip Tiết kiệm, **Mở sổ tiết kiệm**, nhập 20.000.000, chọn 6 tháng | Hiện lãi suất, ngày đáo hạn, lãi dự kiến; Tiếp tục thì qua Smart OTP (thêm khuôn mặt vì trên 10 triệu) | Account, Security |
| AC-20 | Hoàn tất AC-19 | Tài khoản thanh toán giảm đúng 20.000.000; sổ mới hiện ở nhóm Tiết kiệm với gốc 20.000.000, lãi chốt lúc gửi; lịch sử có dòng "Mở sổ tiết kiệm" | Account, DB |
| AC-21 | Mở sổ dưới 1.000.000, vượt số dư, chưa chọn kỳ hạn | Nút Tiếp tục bị khóa, báo lỗi dưới ô số tiền | Account |
| AC-22 | Đổi lãi suất 6 tháng (cán bộ) rồi khách mở sổ 6 tháng | Sổ mới dùng lãi suất mới; sổ cũ giữ lãi cũ | Account |

## 4. Transaction management (1 điểm)

### 4.1 Chuyển tiền
| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| TR-01 | Cùng ngân hàng: nhập số tài khoản Khách B | Tự hiện tên chủ tài khoản, ô ngân hàng khóa MAV Bank, phí 0 | Transaction |
| TR-02 | Chuyển 500.000 cùng ngân hàng, OTP | Thành công, mã giao dịch duy nhất, A trừ đúng, B cộng đúng | Transaction |
| TR-03 | DB: kiểm `transactions` | Một giao dịch, trạng thái SUCCESS, `fromBalanceAfter`, `toBalanceAfter`, có `refCodes` | DB |
| TR-04 | Ngân hàng khác: chọn ngân hàng (bảng có logo), số tài khoản mô phỏng | Tra tên giả lập; phí 0 (miễn phí) | Transaction |
| TR-05 | Chuyển liên ngân hàng 1.000.000 | Chỉ trừ bên gửi (số dư A giảm 1.007.700), không cộng ai trong hệ thống | Transaction |
| TR-06 | Số tài khoản không tồn tại | "Không tìm thấy tài khoản", không cho tiếp tục | Transaction |
| TR-07 | Số tài khoản 9 hoặc 11 số, có chữ | Báo sai định dạng | Transaction |
| TR-08 | Chuyển cho chính tài khoản nguồn | Bị chặn | Transaction |
| TR-09 | Số tiền 0, âm, rỗng, có chữ | Chặn | Transaction |
| TR-10 | Vượt số dư | Báo "không đủ số dư", không tạo giao dịch thành công | Transaction |
| TR-11 | Chuyển đúng bằng toàn bộ số dư khả dụng (không có phí) | Cho phép, số dư còn 0, không trừ thêm | Transaction |
| TR-12 | Vượt 500 triệu mỗi lần (liên ngân hàng) | Chặn | Transaction |
| TR-13 | Vượt 1 tỷ trong ngày (chuyển nhiều lần) | Giao dịch vượt bị chặn, báo hạn mức ngày | Transaction |
| TR-14 | Bấm Xác nhận hai lần nhanh | Chỉ một giao dịch (idempotent) | Transaction |
| TR-15 | Tắt mạng sau khi bấm OTP | Báo lỗi rõ; kiểm sau khi có mạng: số dư nhất quán, không trừ hai lần | Transaction |
| TR-16 | Đóng app giữa lúc xử lý | Mở lại: giao dịch hoặc xong hoặc chưa ghi, không treo PENDING mãi | Transaction |
| TR-17 | Hai thiết bị cùng chuyển từ một tài khoản đồng thời | Tổng trừ đúng, số dư không âm | Transaction, DB |
| TR-18 | Màn Thất bại (ví dụ lỗi hệ thống giả lập) | Có mã tham chiếu, nút Thử lại, tiền không trừ | Transaction |
| TR-19 | Lịch sử và chi tiết giao dịch | Mã, thời gian, trạng thái, người nhận đúng | Transaction |

### 4.2 Tích hợp VNPay (cổng thanh toán)
| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| VN-01 | Nạp tiền 500.000, Tiếp tục tới VNPay | Mở trang VNPay sandbox (hoặc trang mock nếu chưa có khóa) | Transaction |
| VN-02 | Nhập thẻ thử đúng, OTP đúng | Về app, màn Thành công, số dư +500.000 | Transaction |
| VN-03 | Hủy ở trang VNPay | Về Nạp tiền, **không** cộng tiền | Transaction |
| VN-04 | OTP sai | Báo lỗi, không cộng | Transaction |
| VN-05 | Đóng trang giữa chừng, hết thời gian | Không cộng, trạng thái rõ | Transaction |
| VN-06 | Nạp dưới mức tối thiểu hoặc số tiền rỗng | Chặn trước khi mở cổng | Transaction |
| VN-07 | Sửa chữ ký hoặc số tiền trong kết quả trả về (nếu test được) | App từ chối (kiểm chữ ký, số tiền, mã website) | Transaction |
| VN-08 | Nạp vượt ngưỡng sinh trắc | Khuôn mặt và OTP trước khi mở cổng | Security |
| VN-09 | DB: giao dịch nạp | Ghi `authMethod` đúng, tham chiếu VNPay | DB |
| VN-10 | Không có mạng khi nạp | Báo lỗi, không treo | Transaction |

## 5. Utilities (0.5 điểm)

| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| UT-01 | Tiện ích: thẻ hóa đơn sắp đến hạn và lưới 4 ô | Bấm đúng màn; nếu không có hóa đơn thì thẻ ẩn | Utilities |
| UT-02 | Tiền điện mã `PE0123456789` (Phạm Ngọc Anh, 842.000 ₫); thử thêm `PE0987654321` (1.260.500 ₫) và `PE0555000111` (478.300 ₫) | Hiện chủ hộ, kỳ cước 09/2026, hạn, số tiền đúng bảng; thanh toán qua OTP; trừ đúng | Utilities |
| UT-03 | Tiền nước mã `WA0123456789` (215.000 ₫); thử thêm `WA0777888999` (Võ Quốc Bảo, 138.600 ₫) | Tương tự | Utilities |
| UT-04 | Mã không có (`PE0000000000`), mã điện nhập ở mục Nước, mã sai định dạng (`PE12`) | "Không tìm thấy hóa đơn" hoặc báo sai định dạng | Utilities |
| UT-05 | Thanh toán lại hóa đơn đã trả | Báo đã thanh toán | Utilities |
| UT-06 | Số dư không đủ trả hóa đơn | Báo thiếu, không trừ | Utilities |
| UT-07 | Nạp điện thoại: SĐT, nhà mạng, mệnh giá | Thành công, trừ đúng; SĐT sai thì chặn | Utilities |
| UT-08 | Vé máy bay một chiều | Chọn chuyến, xác nhận, OTP, thành công, có mã vé | Utilities |
| UT-09 | Vé máy bay khứ hồi | Chọn hai chặng, tổng = tổng hai chuyến; ngày về trước ngày đi bị chặn | Utilities |
| UT-10 | Vé phim: chọn rạp, ngày, suất, ghế | Ghế đã bán không chọn được; tổng = giá × số ghế; mã vé | Utilities |
| UT-11 | Tab Sắp chiếu | Chỉ xem, không có nút đặt | Utilities |
| UT-12 | Khách sạn: tìm kiếm, chọn, thanh toán | Mã đặt phòng | Utilities |
| UT-13 | Đơn hàng sàn TMĐT: chọn Shopee, nhập `SPX2610278841`; làm tương tự Lazada (`LZD8800123456`) và Tiki (`TKI7700112233`) | Tự tra, hiện sàn, người bán, số tiền đúng bảng; Thanh toán qua OTP; mã sai hoặc chọn nhầm sàn thì báo "không tìm thấy" | Utilities |
| UT-14 | Mọi thanh toán tiện ích | Có bản ghi `transactions` loại thanh toán, hiện ở Lịch sử | DB, Utilities |
| UT-15 | Thanh toán tiện ích trên 10 triệu | Khuôn mặt rồi OTP | Security |

## 6. Navigation (0.5 điểm)

| ID | Bước | Kết quả | Điểm |
|---|---|---|---|
| NV-01 | Vào Chi nhánh, cho phép vị trí | Chấm xanh đúng vị trí người dùng | Navigation |
| NV-02 | Danh sách chi nhánh | Sắp theo khoảng cách tăng dần, hiện giờ mở cửa, đúng khoảng cách (so Google Maps) | Navigation |
| NV-03 | Chỉ đường đi bộ tới chi nhánh gần nhất | Vẽ tuyến theo đường thật, hiện quãng đường và thời gian | Navigation |
| NV-04 | Chi nhánh "gần nhất" khi đường đi bộ khác đường chim bay | Chọn theo đường đi bộ ngắn nhất (Google Routes API) | Navigation |
| NV-05 | Từ chối quyền vị trí | Rơi về vị trí mặc định, có thông báo, không crash | Navigation |
| NV-06 | Tắt GPS, tắt mạng | Tuyến dự phòng đường thẳng hoặc báo rõ | Navigation |
| NV-07 | Bản đồ trên máy thật | Tile hiển thị (emulator từng lỗi màn đen) | Navigation |
| NV-08 | Nút Back, quay lại từ tuyến | Về danh sách, không tạo tuyến trùng | Navigation |

## 7. Chatbot (0.5 điểm)

| ID | Câu hỏi | Kỳ vọng |
|---|---|---|
| CB-01 | "xin chào" | Chào, gợi ý chức năng |
| CB-02 | "số dư của tôi" | Số dư thật của khách |
| CB-03 | "tháng này tôi tiêu bao nhiêu" | Tổng thật + link **Giao dịch trong tháng** mở Lịch sử đã lọc tháng |
| CB-04 | "giao dịch gần đây" | 3 đến 5 giao dịch + link Lịch sử |
| CB-05 | "nạp điện thoại" | Link mở Nạp điện thoại |
| CB-06 | "trả tiền điện" | Link mở Thanh toán hóa đơn |
| CB-07 | "chuyển tiền" | Link mở Chuyển tiền |
| CB-08 | "chi nhánh gần nhất" | Tên chi nhánh gần nhất + link mở bản đồ |
| CB-09 | "lãi suất tiết kiệm" | Bảng lãi hiện hành (khớp lãi cán bộ vừa đổi) + link sổ tiết kiệm |
| CB-10 | "khoản vay của tôi" | Số tiền kỳ tới + link Khoản vay |
| CB-11 | Không dấu, viết tắt, sai chính tả ("so du", "chuyen tien") | Vẫn hiểu |
| CB-12 | Câu ngoài phạm vi ("thời tiết hôm nay") | Trả lời lịch sự không hiểu + gợi ý chip |
| CB-13 | Chuỗi rất dài, ký tự đặc biệt, chỉ khoảng trắng | Không crash |
| CB-14 | Bấm từng nút link trong bong bóng | Điều hướng đúng đích và quay lại được |
| CB-15 | Chip gợi ý ở chân màn | Gửi đúng câu |
| CB-16 | Hỏi dữ liệu khi khách chưa có tài khoản nào | Trả lời phù hợp, không lỗi |
| CB-17 | "mua vé máy bay", "đặt vé phim", "đặt phòng khách sạn", "trả đơn Shopee" | Trả lời đúng và link mở đúng màn Tiện ích tương ứng |
| CB-18 | Câu lạ không có từ khóa ("tháng rồi mình xài hết bao nhiêu"), khi có `GEMINI_API_KEY` | Lớp Gemini phân loại đúng ý định, app trả số liệu thật; không có key hoặc mất mạng thì rơi về câu gợi ý, không crash |
| CB-19 | Câu có số tài khoản hoặc số tiền gửi lên Gemini | Trên mạng chỉ thấy dấu `#` thay chữ số (kiểm bằng log hoặc proxy) |

## 8. UI (1 điểm) và chất lượng giao diện

| ID | Kiểm | Kỳ vọng |
|---|---|---|
| UI-01 | Chạy cả 46 màn trên **3 cỡ máy** | Không cắt chữ, không chồng, không cuộn ngang |
| UI-02 | Cỡ chữ hệ thống 130% và 150% | Layout vẫn dùng được, nội dung dài cuộn được |
| UI-03 | Bàn phím hiện ở Đăng nhập, Chuyển tiền, Đổi mật khẩu | Ô đang nhập không bị che, có cuộn |
| UI-04 | Nhất quán: nền gradient, header, thẻ bo, nav tím 5 mục ngang hàng, nút giữa VNPay | Giống Figma V3 |
| UI-05 | Trạng thái: đang tải, rỗng, lỗi mạng ở từng danh sách | Có hiển thị, không trắng màn |
| UI-06 | Tiếng Việt, định dạng tiền `1.000.000 ₫`, ngày `dd/MM/yyyy` | Nhất quán toàn app |
| UI-07 | Chữ trên ảnh hero, Splash, banner | Đọc rõ (độ tương phản) |
| UI-08 | Nút Back hệ thống và Back trong app | Hành vi đúng ở mọi màn; màn tab gốc thoát app |
| UI-09 | Xoay máy, đa nhiệm, tắt tiến trình rồi mở lại | Không mất trạng thái quan trọng, không crash |
| UI-10 | Chạm vùng nút nhỏ (icon Back, đăng xuất, mắt) | Vùng chạm đủ lớn, có phản hồi |
| UI-11 | Phông Plus Jakarta Sans, không màu cứng lệch token | Đúng Design System |
| UI-12 | Thời gian mở từng màn | Không giật; ảnh lớn không làm chậm Home |

## 9. Database và lưu trữ (1 điểm)

| ID | Kiểm | Kỳ vọng |
|---|---|---|
| DB-01 | Mọi thao tác tiền sinh bản ghi `transactions` | Đủ trường, số dư sau giao dịch khớp `accounts` |
| DB-02 | Cộng tổng `transactions` theo tài khoản | Khớp số dư hiện tại (đối soát) |
| DB-03 | Giao dịch ghi bằng transaction nguyên tử | Chuyển tiền hỏng giữa chừng không để lệch số dư hai bên |
| DB-04 | `refCodes` | Mã tham chiếu duy nhất, ghi trùng bị từ chối |
| DB-05 | Số tài khoản 10 chữ số duy nhất | Không tạo trùng |
| DB-06 | Rules: khách đọc tài khoản và giao dịch của người khác | Bị từ chối |
| DB-07 | Rules: khách tạo giao dịch ghi số dư tùy ý, đổi `status`, đổi `role` | Bị từ chối |
| DB-08 | Rules: cán bộ ghi `kyc`, sửa lãi suất; khách thì không | Đúng quyền |
| DB-09 | `npm test` trong `firebase/rules-test` | Toàn bộ ca qua |
| DB-10 | Cài lại app trên máy khác, đăng nhập cùng tài khoản | Dữ liệu đầy đủ (không mất khi xóa app) |
| DB-11 | Tắt mạng rồi thao tác | Báo lỗi rõ, không ghi nửa chừng |

## 10. Phi chức năng và phát hành

| ID | Kiểm | Kỳ vọng |
|---|---|---|
| NF-01 | Cài APK release đã ký lên máy thật | Cài và chạy, đủ chức năng, khóa API không nằm trong mã nguồn đã commit |
| NF-02 | `local.properties` không bị commit | `git ls-files` không có; khóa VNPay, ORS chỉ ở máy |
| NF-03 | Ghi rõ app minh họa học tập, thanh toán sandbox | Có ở Splash hoặc Giới thiệu |
| NF-04 | Hiệu năng: cold start dưới 3 giây trên máy thật, không ANR | Đạt |
| NF-05 | Quyền: chỉ xin camera, vị trí khi cần, giải thích lý do | Đúng |
| NF-06 | Lỗi bất ngờ (hết bộ nhớ, mất phiên giữa luồng) | Về Đăng nhập an toàn, không lộ dữ liệu |

---

## 11. Kịch bản demo một mạch (khoảng 15 phút, chạm mọi điểm rubric)

1. **Splash, Đăng nhập** (Profiles, Security): đăng nhập Khách A, nêu màn "đã nhớ".
2. **Cán bộ tạo khách mới**: eKYC CCCD và khuôn mặt, in ra CIF và mật khẩu tạm; mở tài khoản thanh toán, tiết kiệm (Profiles, Account, Security).
3. **Cán bộ sửa dữ liệu khách theo yêu cầu** và **chỉnh lãi suất tiết kiệm** (Profiles, Account); đăng xuất.
4. **Khách D đăng nhập lần đầu**: bắt buộc đổi mật khẩu theo policy, thiết lập Smart OTP (Security).
5. **Trang chủ, danh sách tài khoản**: 3 loại; tiết kiệm có lãi theo tháng; khoản vay hiện tiền trả mỗi tháng và mỗi 2 tuần (Account).
6. **Nạp tiền qua VNPay sandbox**, thấy số dư tăng (Transaction, Account).
7. **Chuyển tiền cùng ngân hàng** dưới 10 triệu: chỉ OTP (Transaction, Security).
8. **Chuyển tiền liên ngân hàng trên 10 triệu**: quét khuôn mặt (liveness), rồi OTP; xem phí (miễn phí) và mã giao dịch (Transaction, Security).
9. **Rút một phần hoặc tất toán sổ tiết kiệm** về tài khoản thanh toán, rồi **Lịch sử** có biểu đồ thu chi (Account).
10. **Nhận tiền**: số tài khoản để người khác chuyển vào, hoặc nạp từ tài khoản khác của mình (Transaction).
11. **Tiện ích**: trả tiền điện, nạp điện thoại, vé phim chọn ghế, vé máy bay khứ hồi, đơn hàng Shopee (Utilities).
12. **Chi nhánh gần nhất và đường đi bộ** (Navigation).
13. **Chatbot**: "tháng này tôi tiêu bao nhiêu" bấm link, "nạp điện thoại", "lãi suất tiết kiệm" (Chatbot).
14. **Mở Firestore Console**: chỉ ra `transactions`, `auditLogs`, `kyc` vừa sinh (Database).
15. **Đăng xuất**, chạy `npm test` hoặc cho xem một ca bị Rules từ chối (Database, Security).

## 12. Tiêu chí "trọn điểm" theo rubric

| Mục rubric | Điều kiện đạt mức 3 (rõ ràng, đủ, ổn định) |
|---|---|
| User profiles (1) | PF-01 đến PF-21 đạt, đặc biệt cán bộ tạo, sửa, khách xem và sửa email, địa chỉ |
| Security (1) | SC, KY, OT và bảng BI đạt hết; không có đường tắt vượt 2FA |
| Account (0.5) | AC-01 đến AC-22 đạt, nạp tiền và rút từ tiết kiệm về tài khoản thanh toán chạy, lãi theo tháng, kỳ trả mỗi tháng và 2 tuần |
| Transaction (1) | TR, VN đạt; cùng ngân hàng, khác ngân hàng, VNPay, xác thực trước ghi, không lệch số dư |
| Utilities (0.5) | UT-01 đến UT-15 đạt, đủ 7 dịch vụ |
| Navigation (0.5) | NV-01 đến NV-08 đạt, có tuyến đi bộ ngắn nhất |
| Chatbot (0.5) | CB-01 đến CB-19 đạt, link đúng chức năng |
| UI (1) | UI-01 đến UI-12 đạt trên 3 cỡ máy |
| Database (1) | DB-01 đến DB-12 đạt, dữ liệu nằm trên Firestore, Rules và test qua |

Gợi ý chạy: làm theo thứ tự 0, 11 (demo một mạch) để phát hiện lỗi lớn trước, rồi mới đi chi tiết 1 đến 10. Mỗi lần sửa lỗi xong chạy lại demo một mạch để tránh hồi quy.
