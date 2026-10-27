# MAV Bank: Checklist test thủ công

Cập nhật: 27/10/2026. Làm theo thứ tự. Mỗi màn hình phải đạt trên **ba cỡ máy ảo**: Pixel 4a (nhỏ), Medium Phone, Pixel 8 Pro (lớn), chỉ chiều dọc. Ghi chú kết quả: OK, lỗi (kèm ảnh), hoặc chưa kiểm.

## Tài khoản demo trên Firebase (USE_FIREBASE=true)

Nạp bằng nút **"[Debug] Nạp dữ liệu mẫu lên Firebase"** ở cuối màn Đăng nhập (chỉ bản debug khi `USE_FIREBASE=true`). Mật khẩu chung của mọi tài khoản mẫu: `Mav@12345`. Đăng nhập Firebase chỉ bằng số điện thoại (khách) hoặc tên đăng nhập (cán bộ), KHÔNG dùng CCCD. Thiết bị mới xác thực bằng vân tay (không có mã OTP).

| Vai trò | Đăng nhập | Họ tên | Ghi chú |
|---|---|---|---|
| Cán bộ | `officer01` | Trần Minh Quân | Email Auth `officer01@mavbank.app` |
| Khách 1 | `0901234567` | Phạm Ngọc Anh | CIF 0012345. 3 tài khoản thanh toán: `3344345334` (4.055.000 ₫, hạn mức 50 triệu/lần, 100 triệu/ngày), `7788120944` (1.200.000 ₫), **`5588776611` (150.000.000 ₫, thử sinh trắc học)**; sổ tiết kiệm `5566001122` (50 triệu, 6 tháng, đáo hạn sau 6 ngày); khoản vay `9900112233` (850 triệu, giảm dần, 20 năm); 4 người nhận trong danh bạ; 5 thông báo |
| Khách 2 | `0933221100` | Trần Minh Khoa | CIF 0012301. Tài khoản thanh toán `1122334455` (8.500.000 ₫), người nhận nội bộ trong danh bạ của Khách 1 |
| Khách 3 | `0912345678` | Đỗ Thị Mai | CIF 0012346. Tài khoản thanh toán `6677889900` (0 ₫). **Cờ `mustChangePassword=true`**: lần đăng nhập đầu bắt buộc đổi mật khẩu. **Chưa có khuôn mặt** (`kyc` là bản giữ chỗ, không vector) |

**Khuôn mặt (Khối 12 pha B):** Khách 1 và Khách 2 có `kyc` với vector GIẢ LẬP cố định theo CIF (cùng model và số chiều với model đang chạy, KHÔNG phải mặt của ai nên không khớp mặt thật nào; repo không có ảnh test nào để sinh vector thật). Dùng để thử "sai mặt". **Cách demo "Khớp":** (1) đăng nhập `officer01`, Tra cứu khách, mở Khách 1 `0901234567`, "Đăng ký lại khuôn mặt", nhập lý do, quét MẶT NGƯỜI THỬ (người thử ngồi trước camera); (2) đăng xuất, đăng nhập Khách 1 (`0901234567` / `Mav@12345`), chuyển 12.000.000 ₫ (ví dụ sang tài khoản `1122334455`): quét lại đúng mặt người đó thì "Khuôn mặt đã khớp" rồi Smart OTP. Đổi người ngồi trước camera thì "Khuôn mặt chưa khớp". Ở chế độ mock (`USE_FIREBASE=false`) mọi khách bắt đầu CHƯA có khuôn mặt và hồ sơ mất khi tắt app.

Dữ liệu tham chiếu cũng được nạp: 9 ngân hàng, 6 chi nhánh/ATM, lãi suất 5 kỳ hạn (0, 1, 3, 6, 12 tháng; kỳ hạn 0 là không kỳ hạn), `policy/main`, danh bạ Napas mô phỏng (VCB, TCB, MB) trong `accountDirectory`.

**Khối 10 (dòng tiền trên Firestore):** chuyển tiền, thanh toán tiện ích, nạp VNPay, đáo hạn/tất toán, trả nợ, nạp ban đầu và giải ngân đều ghi lên Firestore qua `FirestoreTransferLedger`. Cần **dán `firestore.rules` v2** sau khi nạp dữ liệu mẫu. Muốn có lịch sử giao dịch mẫu và số dư gốc thì nạp lại dữ liệu mẫu khi Firestore đang ở **test mode** (Rules v2 chặn ghi số dư từ client). Thông báo `RATE_CHANGED` của cán bộ cũng đã ghi lên Firestore.

Dữ liệu mock (`USE_FIREBASE=false`): khách `0901234567` hoặc CCCD `079201001234`, mật khẩu `Mav@12345`; cán bộ `officer01` / `Mav@12345`; OTP quên mật khẩu `123456`; thiết bị mới xác thực bằng vân tay (không có mã OTP). **Smart OTP là PIN bạn tạo ở màn thiết lập** (nếu chưa tạo PIN thì mã thử `123456`). Mã VNPay giả lập `123456`.

## A. Kiểm tra chung trên mỗi cỡ máy (làm cho MỌI màn dưới đây)
- [ ] Không chữ bị cắt, không nút bị che bởi thanh điều hướng hệ thống hoặc bàn phím.
- [ ] Nội dung dài cuộn được; nút chính nằm cuối và vẫn bấm được khi bàn phím mở.
- [ ] Xoay ngang rồi xoay lại: màn hình giữ trạng thái, không văng, không mất dữ liệu đang nhập.
- [ ] Chữ tiếng Việt có dấu hiển thị đúng; số tiền dạng `1.234.567 ₫`.
- [ ] Phóng cỡ chữ hệ thống lên lớn nhất (Cài đặt, Hiển thị): bố cục vẫn dùng được.

## B. Đăng nhập và bảo mật (Section 01, 08)
- [ ] Đăng nhập sai mật khẩu: báo lỗi, không vào Home.
- [ ] Đăng nhập khách mẫu lần đầu: màn "Thiết bị mới" xác thực bằng VÂN TAY (không còn ô OTP), tạo PIN 6 số (PIN yếu như 111111, 123456 bị từ chối), vào Home.
- [ ] **Khách do cán bộ tạo (mục F):** đăng nhập bằng SĐT và mật khẩu tạm, bị chuyển ngay sang "Đổi mật khẩu lần đầu"; nút Back trên màn và Back hệ thống không thoát được; sau khi đổi mới sang màn "Xác thực thiết bị" (vân tay), tạo PIN Smart OTP rồi Home.
- [ ] Đổi mật khẩu: sai mật khẩu hiện tại báo lỗi; mật khẩu yếu báo thiếu điều kiện (các dòng tick/trống đúng); trùng mật khẩu cũ bị từ chối; nhập lại không khớp báo lỗi; thanh độ mạnh đổi màu theo độ mạnh; đổi xong đăng xuất và đăng nhập bằng mật khẩu mới được, mật khẩu cũ thì không.
- [ ] Màn Đổi mật khẩu, Smart OTP, Quản lý Smart OTP: chụp màn hình bị chặn (FLAG_SECURE).
- [ ] Quản lý Smart OTP: mã 6 số đổi mỗi 30 giây, đếm ngược khớp; Đổi PIN: PIN cũ sai báo lỗi, PIN mới khác 6 số báo lỗi, đổi xong chuyển tiền phải nhập PIN MỚI; Hủy kích hoạt: sai mật khẩu báo lỗi, đúng thì đăng xuất và lần đăng nhập sau phải tạo PIN mới.
- [ ] Công tắc sinh trắc học (Cá nhân): máy chưa đăng ký vân tay báo "chưa đăng ký sinh trắc học" và công tắc về tắt; máy có vân tay: bật hiện hộp thoại vân tay, hủy thì công tắc về tắt, đạt thì giữ bật sau khi thoát ra vào lại. Đăng xuất, ở Login bấm "Đăng nhập bằng sinh trắc học": vào thẳng Home khi đã bật; khi chưa bật báo hướng dẫn.
- [ ] Hạn mức giao dịch: đặt hạn mức hợp lệ, nhập đúng Smart OTP, quay lại thấy giá trị mới và thông báo; thử 0, dưới 1 triệu, vượt 500 triệu mỗi giao dịch, vượt 1 tỷ mỗi ngày, mỗi giao dịch lớn hơn mỗi ngày: đều báo lỗi đúng dòng; sai OTP 3 lần: không đổi gì. Đặt hạn mức mỗi giao dịch 2 triệu rồi chuyển 3 triệu: bị từ chối "vượt hạn mức".
- [ ] Thiết bị đã đăng nhập: "Thiết bị này" không có nút Đăng xuất; đăng xuất thiết bị khác có hộp xác nhận và biến mất khỏi danh sách.
- [ ] Thông tin cá nhân: CCCD che giữa, các ô là chữ chỉ đọc, có ghi chú đến quầy cho SĐT, họ tên, CCCD, ngày sinh; có nút "Chỉnh sửa email và địa chỉ" (xem Khối 13B).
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
- [ ] Nạp tiền VNPay: nhập số tiền, qua Smart OTP (PIN, hoặc `123456` ở mock; trên 10 triệu phải quét mặt trước), WebView mở trang giả lập, OTP `123456`, về app cộng tiền đúng; đóng trang giữa chừng thì không cộng; giao dịch có `authMethod` `OTP` hoặc `OTP_FACE`.
- [ ] Nạp tiền VNPay sandbox thật (cần `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET` và `USE_VNPAY_SANDBOX=true` trong `local.properties`): WebView mở `sandbox.vnpayment.vn`, chọn ngân hàng NCB, thẻ test **9704198526191432198**, tên **NGUYEN VAN A**, ngày phát hành **07/15**, OTP **123456**; về app cộng tiền đúng một lần, mở lại màn kết quả không cộng thêm. Bấm "Hủy thanh toán" ở trang VNPay (mã 24) báo bạn đã hủy, không cộng. Tắt mạng rồi nạp: app tự dùng trang giả lập (dự phòng). Tắt `USE_VNPAY_SANDBOX` hoặc thiếu khóa: cũng dùng trang giả lập.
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
- [ ] Có `ORS_API_KEY` thật và mạng bật: "Chỉ đường" đi bộ ra tuyến thật bám đường (có chỉ dẫn từng bước, không hiện "Đang dùng ước tính"). Rồi tắt mạng (chế độ máy bay) và bấm lại: vẫn ra đường thẳng kèm "Đang dùng ước tính", không văng.
- [ ] Xoay màn hình và quay lại từ app khác: bản đồ vẫn hiển thị đúng, không trắng.
- [ ] Trợ lý: câu chào theo tên; hỏi "số dư", "so du", "sd", "chi nhánh gần nhất", "lãi suất tiết kiệm", "chuyển tiền", "nạp điện thoại"; nút trong bong bóng mở đúng màn; câu không liên quan được trả lời lịch sự.

## H. Dòng tiền trên Firebase (Khối 10), chạy với USE_FIREBASE=true và Rules v2 đã dán
Các quy tắc của Rules đã được kiểm tự động bằng Emulator (`firebase/rules-test`); mục này kiểm đường đi qua Firestore SDK thật trên máy ảo, thứ mà JUnit và Emulator chưa chạm tới. Dùng tài khoản demo ở đầu file; tick `Mav@12345`; thiết bị mới xác thực bằng vân tay.
- [ ] Chuyển nội bộ 2.000.000 ₫ từ `3344345334` sang `1122334455`: Home đổi số dư ngay, màn Thành công có mã tham chiếu dạng `MAVyyyyMMdd` + 6 số, trong Firestore có `transactions/<txnId>` (accountIds, participantUids, fromBalanceAfter, toBalanceAfter), `refCodes`, `auditLogs/txn-<txnId>` và hai thông báo. Đăng nhập `0933221100`: số dư `1122334455` tăng đúng 2.000.000 ₫ và có thông báo nhận tiền.
- [ ] Chuyển liên ngân hàng 5.000.000 ₫ (VCB): chỉ trừ bên gửi, phí 1.100 ₫; từ 10 triệu (cần khuôn mặt/vân tay) phí 5.500 ₫.
- [ ] Chuyển vượt số dư, vượt hạn mức mỗi lần, vượt hạn mức ngày: màn Thất bại đúng lý do (Figma), số dư không đổi, lịch sử có dòng thất bại.
- [ ] **Hai thiết bị cùng chuyển:** mở app trên hai máy ảo cùng đăng nhập `0901234567`, tài khoản `7788120944` (1.200.000 ₫). Cả hai cùng chuyển 1.000.000 ₫ gần như đồng thời: đúng MỘT giao dịch thành công, máy kia thất bại "không đủ số dư", số dư cuối 200.000 ₫ (không âm).
- [ ] **Gửi lại:** bấm Xác nhận hai lần nhanh liên tiếp (hoặc tắt mạng rồi bật lại rồi thử lại): tiền chỉ bị trừ một lần, chỉ có một document `transactions` cho txnId đó.
- [ ] **Mất mạng:** bật chế độ máy bay rồi chuyển tiền: báo lỗi hệ thống, KHÔNG crash, số dư không đổi; có mạng lại thì chuyển bình thường.
- [ ] Hạn mức ngày: đặt hạn mức (Cá nhân, Hạn mức giao dịch) 2 triệu/lần, 3 triệu/ngày; chuyển 2 triệu hai lần: lần hai báo vượt hạn mức ngày; đổi ngày hệ thống sang hôm sau thì chuyển lại được.
- [ ] Thanh toán hóa đơn điện, nạp điện thoại, mua vé phim/máy bay/khách sạn: trừ tiền đúng, có đơn trong `orders`, lịch sử có dòng tương ứng; mua hết tồn thì báo hết hàng và không trừ tiền.
- [ ] Nạp VNPay giả lập (`123456`): số dư tăng đúng một lần dù mở lại màn kết quả; thử nạp trên 50 triệu bị chặn ở màn nhập.
- [ ] Sổ tiết kiệm `5566001122` (đáo hạn sau 6 ngày): đổi ngày hệ thống qua ngày đáo hạn, mở app: tiền gốc cộng lãi về `3344345334` một lần, sổ đóng. Tất toán trước hạn (cần PIN Smart OTP): lãi theo lãi suất không kỳ hạn.
- [ ] Khoản vay `9900112233`: trả kỳ 1 từ Chi tiết khoản vay: dư nợ giảm đúng phần gốc, kỳ 1 thành Đã trả, kỳ 2 là kỳ tới; trả lại kỳ 1 hoặc nhảy kỳ 3 bị từ chối.
- [ ] Cán bộ (`officer01`): tạo khách, mở tài khoản thanh toán với số dư ban đầu 5.000.000 ₫ (có giao dịch DEPOSIT "Nạp ban đầu" trong lịch sử khách), mở sổ tiết kiệm, lập khoản vay (giải ngân vào tài khoản trả nợ): mọi khoản tiền vào đi qua `transactions`.
- [ ] Lịch sử, Thống kê, Sao kê của `0901234567` hiển thị giao dịch mẫu và giao dịch mới; số dư đầu kỳ trong sao kê khớp.
- [ ] Rules thật: dùng Firestore console (Rules Playground) hoặc script thử ghi `accounts/3344345334.balance` trực tiếp bằng tài khoản khách: bị từ chối.

## I. Smart OTP thật, thiết bị và khóa tài khoản (Khối 11)
Cần máy có vân tay đã đăng ký (máy ảo: Settings, Security, Fingerprint, rồi `adb -e emu finger touch 1` khi hộp thoại vân tay hiện). Rules v3 phải được dán trước (mục H1 trong Security and Data Model).
- [ ] **Kích hoạt PIN:** khách mới tạo PIN hợp lệ vào Home; PIN `111111`, `123456`, `987654`, `901234` bị chặn kèm thông báo.
- [ ] **Sai PIN đến khóa:** chuyển tiền, nhập sai PIN: mỗi lần báo còn bao nhiêu lần; hết ngưỡng thì báo khóa tạm kèm thời gian; ở Firebase console `users/{uid}` thấy `failedAuthCount` tăng đúng 1 mỗi lần và `lockedUntil` được đặt.
- [ ] **Đợi hết khóa:** sau `lockMinutes` phút nhập PIN đúng thì chuyển tiền được, `failedAuthCount` về 0. (Đổi `otpMaxAttempts`/`lockMinutes` trong `policy/main` xuống 3 lần và 1 phút để thử nhanh.)
- [ ] **Khóa tài khoản:** sau 3 đợt khóa tạm liên tiếp màn báo tài khoản bị khóa; `users/{uid}.status = LOCKED`; có dòng audit `LOCK_CUSTOMER`; đăng xuất rồi đăng nhập lại báo "Tài khoản đã bị khóa vì nhập sai quá nhiều lần".
- [ ] **Officer mở khóa:** `officer01` vào Tra cứu khách thấy huy hiệu "Đã khóa" đỏ ở khách đó; vào Sửa thông tin khách thấy khối "Tài khoản đang bị khóa" và nút "Mở khóa tài khoản"; để trống lý do thì báo lỗi, có lý do thì mở được; huy hiệu thành "Hoạt động"; có audit `UNLOCK_CUSTOMER` và khách nhận thông báo bảo mật; khách đăng nhập và chuyển tiền được lại.
- [ ] **Mở bằng vân tay:** Quản lý Smart OTP: bật mở khóa bằng vân tay (hộp thoại vân tay), rồi chuyển tiền: nút vân tay ở góc dưới trái bàn phím PIN chạy BiometricPrompt và qua được; thêm một vân tay mới trong Settings rồi thử lại: báo vân tay đã đổi, phải dùng PIN và bật lại.
- [ ] **Mã TOTP:** Quản lý Smart OTP phải mở khóa (PIN hoặc vân tay) mới hiện mã; rời màn rồi vào lại phải mở khóa lại.
- [ ] **Giao dịch lớn không còn lối vân tay** (đã bỏ ở Khối 12 pha B vòng 2): chuyển trên 10 triệu phải quét mặt; xem mục "Khối 12 pha B".
- [ ] **Thiết bị mới:** gỡ app rồi cài lại (DeviceId đổi) hoặc dùng máy khác, đăng nhập: bắt buộc vân tay, tạo PIN MỚI (PIN cũ không dùng được); ở Firebase `users/{uid}/devices` có document mới `trusted=true`; khách có thông báo "Đăng nhập thiết bị mới" và có audit `TRUST_DEVICE`.
- [ ] **Màn Thiết bị:** hiện đúng mẫu máy thật, "Thiết bị này" ở đầu, không có địa điểm giả; đăng xuất thiết bị khác biến mất khỏi danh sách và document bị xóa; thiết bị bị xóa đăng nhập lại phải vân tay và tạo PIN.
- [ ] **Đổi SĐT:** Officer sửa SĐT của khách: mọi `devices/*.trusted` thành `false`, khách có thông báo bảo mật; lần đăng nhập sau (vẫn dùng SĐT cũ, xem BACKLOG #66) phải vân tay và tạo PIN lại.
- [ ] **Đăng nhập sinh trắc:** Cá nhân bật công tắc (hộp thoại vân tay), tắt hẳn app (vuốt khỏi gần đây), mở lại: tự hiện hộp thoại vân tay; vân tay đạt thì vào Home; HỦY hộp thoại thì về Login và lần sau phải nhập mật khẩu. Tắt công tắc, đăng xuất: nút sinh trắc ở Login báo hướng dẫn, mở lại app không còn tự đăng nhập.
- [ ] **Tự khóa nền:** đang ở Home, bấm Home hệ thống, đợi hơn 2 phút, mở lại app: nội dung bị ẩn, hộp thoại yêu cầu PIN/vân tay; sai PIN báo còn mấy lần; đúng thì về đúng màn đang xem; "Đăng xuất" về Login. Quay lại sau dưới 2 phút thì không bị khóa. Với `officer01` (không có Smart OTP): quay lại sau hơn 2 phút bị đăng xuất.
- [ ] **FLAG_SECURE:** chụp màn hình ở màn Thiết bị mới, tạo PIN, nhập Smart OTP, Quản lý Smart OTP, hộp thoại khóa nền: bị chặn (ảnh đen hoặc báo không chụp được).
- [ ] **Rules v3 (Rules Playground hoặc script):** khách tự đặt `failedAuthCount` từ 0 lên 5, tự đặt `status` về `ACTIVE` khi đang `LOCKED`, ghi device với field lạ: đều bị từ chối.
- [ ] **Khóa PIN Smart OTP (log MAV_LOCK, build debug):** `adb logcat -s MAV_LOCK`; chuyển tiền tới bước Smart OTP, nhập sai liên tiếp. Mỗi lần có một dòng `[verify] màn=... kq=SAI trước=N sau=N+1 ngưỡng=5 nguồn=... ghiFirestore=...` và một dòng `[firestore.write] THÀNH CÔNG` hoặc `LỖI ...`. Dòng chẩn đoán dưới ô PIN: "Sai N / ngưỡng M (nguồn), lượt này tối đa 3 lần, khóa đến HH:mm". Chạm ngưỡng thì bàn phím không nhận số nữa (kể cả PIN đúng) cho tới khi hết khóa. Nếu thấy `[firestore.write] LỖI ... PERMISSION_DENIED`: Rules v3 chưa được triển khai lên dự án Firebase (bộ đếm vẫn khóa theo máy, nhưng cán bộ không thấy bộ đếm trên server).
- [ ] **Khóa PIN (Khối 11, v3.1), một ngưỡng:** policy `otpMaxAttempts` = 5. Chuyển tiền tới bước Smart OTP, nhập sai: mỗi lần báo "Còn N lần" (4, 3, 2, 1); lần thứ 5 giao dịch bị hủy (màn Thất bại). Chuyển tiền lại và vào bước OTP: màn hiện đếm ngược, bàn phím không nhận số, PIN đúng cũng không vào được. Hết 15 phút: tự mở, PIN đúng vào được.
- [ ] **Khóa sống qua tắt app:** đang khóa, vuốt tắt hẳn app rồi mở lại, đăng nhập: vẫn khóa còn đúng thời gian. Bật chế độ máy bay trước khi sai 5 lần rồi tắt app, tắt máy bay, mở lại: vẫn khóa; sau đăng nhập `adb logcat -s MAV_LOCK` có `[firestore.write] THÀNH CÔNG failedAuthCount=1..5` (phát lại từng bước) và Firebase console users/{uid} có `failedAuthCount` 5 và `lockedUntil`.
- [ ] **Server không mở khóa được:** trong console đặt tay `failedAuthCount` = 0 và `lockedUntil` = null cho khách đang khóa: app vẫn khóa (log `KHÔNG được hạ bộ đếm cục bộ`). Đặt thêm `unlockedAt` bằng tay trong console KHÔNG có tác dụng bảo mật (console bỏ qua Rules), chỉ Officer qua app mới đúng đường.
- [ ] **Officer mở khóa:** Officer vào Tra cứu khách, Sửa thông tin, Mở khóa (có lý do): users/{uid} có `status` ACTIVE, `failedAuthCount` 0, `lockedUntil` null và `unlockedAt` mới. Trên máy khách (đã có mạng, đăng nhập lại hoặc nhập PIN lần kế tiếp) bộ đếm về 0 và nhập PIN được; sau đó sai tiếp thì đếm lại từ 1 (mốc `unlockedAt` cũ không xóa lần nữa).
- [ ] **Rules v3.1 (Emulator):** `cd firebase/rules-test ; npm test` (cần JDK 21, ví dụ `jbr` của Android Studio) xanh, gồm 4 ca `v3.1`: chuỗi ghi thật của app, doc thiếu field, ghi nhảy số bị từ chối, `unlockedAt` chỉ Officer ghi và phải bằng thời điểm server.
- [ ] **Phạm vi khóa PIN:** bộ đếm sai/khóa CHỈ áp dụng cho PIN Smart OTP 6 số và CHỈ test ở 3 nơi: (1) Chuyển tiền (bước Smart OTP, cũng là tiện ích, sản phẩm, hạn mức), (2) Quản lý Smart OTP, (3) hộp thoại khóa nền. Màn "Xác thực thiết bị" chỉ có nút "Xác thực bằng vân tay" và "Không phải tôi, hủy đăng nhập", không có ô nhập mã nên không đếm sai.

## J. Cuối cùng
- [ ] Đăng xuất từ Cá nhân: về Login, nút Back không quay lại Home.
- [ ] `.\gradlew.bat testDebugUnitTest` và `.\gradlew.bat lintDebug` xanh trước khi nộp.
- [ ] `local.properties` không nằm trong commit (`git ls-files | findstr local.properties` chỉ ra `local.properties.example`).

### Khối 12 pha B: quét mặt thật khi chuyển tiền và Officer đăng ký lại khuôn mặt
Chạy với `USE_FIREBASE=true`, đã nạp dữ liệu mẫu và dán `firestore.rules` mới. Máy thật (camera trước), ánh sáng đủ, thử trên 3 cỡ màn hình. Model đã đặt vào `assets/face/`.
- [ ] **Chuẩn bị "Khớp":** đăng nhập `officer01`, Tra cứu khách, mở Khách 1 (`0901234567`), bấm "Đăng ký lại khuôn mặt": màn hiện "Đã đăng ký <ngày>" (từ vector giả lập); để trống lý do bấm "Bắt đầu quét khuôn mặt" báo lỗi; nhập lý do, quét theo hướng dẫn (nhìn thẳng, hai thử thách ngẫu nhiên, giữ yên để chụp 3 khung): quay lại màn Sửa thông tin khách với thông báo thành công. Console Firestore: `kyc/{uid}` có `embedding` 128 số, `faceJpegBase64`, `modelVersion`, `enrolledBy`, `enrolledAt`; `auditLogs` có `RE_ENROLL_FACE` với `before` và `after` chỉ có `modelVersion`, `enrolledAt` (và `reason` ở `after`), KHÔNG có vector hay ảnh.
- [ ] **Chuyển 5 triệu (không quét mặt):** Khách 1 chuyển 5.000.000 ₫, tổng trong ngày còn dưới 20 triệu, máy không "thiết bị mới": đi thẳng Xác nhận, Smart OTP, Thành công; `transactions.authMethod` là `OTP`.
- [ ] **Chuyển 12 triệu (phải quét mặt):** Khách 1 chuyển 12.000.000 ₫: Xác nhận chuyển sang màn khuôn mặt với camera trong khung tròn; hàng "Nhìn thẳng camera" rồi HAI thử thách ngẫu nhiên (lặp lại vài lần để thấy các thử thách khác nhau), sau đó chụp khi thẳng mặt. Mặt đúng: ring xanh, "Khuôn mặt đã khớp", "Tiếp tục" sang Smart OTP; sau OTP thành công `transactions.authMethod` là `OTP_FACE`. Không có ảnh khuôn mặt nào được ghi ra Firestore hay bộ nhớ máy lúc verify.
- [ ] **Tạo khách mới có quét mặt (bước 3):** `officer01` bấm Tạo khách hàng, nhập thông tin (ngày sinh gõ "10102000" tự thành 10/10/2000), chụp CCCD THẬT hai mặt bằng camera sau (Khối 13A), màn "Đăng ký khuôn mặt" bật camera: khách làm theo hướng dẫn rồi tự lưu; màn Thành công có hàng "Khuôn mặt: Đã đăng ký"; `kyc/{uid}` có `embedding` 128 số, `faceJpegBase64`, `modelVersion`, `enrolledBy`, `enrolledAt`; audit `ENROLL_KYC` có `face: ENROLLED`. Khách mới đăng nhập (mật khẩu tạm, đổi mật khẩu, xác thực thiết bị bằng vân tay, tạo PIN) rồi chuyển 12 triệu phải quét mặt và KHỚP.
- [ ] **Tạo khách bấm "Bỏ qua, đăng ký sau":** khách được tạo, màn Thành công hàng "Khuôn mặt: Chưa đăng ký, cần đăng ký tại quầy trước khi chuyển số tiền lớn"; khách đó chuyển 12 triệu bị chặn bằng màn "Chưa có dữ liệu khuôn mặt" (mục dưới); cán bộ đăng ký lại khuôn mặt thì chuyển được. "Hủy" ở bước 3 bỏ nháp, về Tổng quan, không tạo khách.
- [ ] **Tổng ngày vượt 20 triệu:** chuyển 9 triệu hai lần liên tiếp: lần thứ hai (tổng 18 triệu) không quét; lần thứ ba 3 triệu (tổng 21 triệu) bắt buộc quét mặt.
- [ ] **Sai mặt 3 lần:** quét bằng mặt người khác (hoặc đăng nhập Khách 2 `0933221100`, vector giả lập): lần 1 "Khuôn mặt chưa khớp", hàng "Còn 2 lần thử", "Thử lại" làm lại liveness với thử thách mới; lần 2 "Còn 1 lần thử"; lần 3: giao dịch bị hủy, màn Thất bại "Khuôn mặt không khớp quá 3 lần", tiền không đổi; `auditLogs` có `FACE_VERIFY_FAILED` (khách ghi, `after` chỉ có `txnId` và `attempts`); `transactions` có dòng FAILED lý do `FACE_VERIFY_FAILED`. "Hủy giao dịch" ở lần 1 hoặc 2 chỉ quay về, không ghi gì. Giao dịch mới thì bộ đếm là 3 lần mới; bộ đếm này không liên quan Smart OTP.
- [ ] **Chưa đăng ký:** Khách 3 (`0912345678`, đã đổi mật khẩu lần đầu, có tiền do cán bộ nạp) chuyển 12.000.000 ₫: màn "Chưa có dữ liệu khuôn mặt" nêu ngưỡng 10.000.000 ₫, KHÔNG bật camera, "Đã hiểu" quay về; chuyển 5 triệu vẫn bình thường.
- [ ] **Không chụp được (không tính là một lần sai):** che camera hoặc có 2 người trong khung: màn "Chưa chụp được khuôn mặt" với lý do đúng, "Thử lại" không làm giảm số lần thử; từ chối quyền camera thì quay lại màn trước.
- [ ] **Không còn vân tay thay khuôn mặt:** màn quét mặt KHÔNG có nút "Dùng vân tay thay thế"; giao dịch lớn chỉ đi được bằng quét mặt rồi Smart OTP. Vân tay vẫn dùng để mở khóa Smart OTP (Cá nhân) và xác thực thiết bị mới ở Login.
- [ ] **Rules (`npm test` trong `firebase/rules-test`, JDK 21 trở lên):** 42 ca xanh, gồm: khách không ghi được `kyc`, không đọc `kyc` của khách khác, `kyc` sai kiểu bị từ chối, `RE_ENROLL_FACE` chỉ cán bộ và không chứa vector, `FACE_VERIFY_FAILED` chỉ khách.
- [ ] FLAG_SECURE: chụp màn hình bị chặn ở màn quét mặt (cả khách lẫn cán bộ).

### Kế hoạch đo ngưỡng eKYC (`faceMatchThreshold`)
Mục đích: có số liệu thật cho report và chọn ngưỡng cosine. Cần model đã đặt vào `assets/face/` (xem `docs/THIRD_PARTY.md`). Mở eKYC Lab ở bản debug (Cá nhân → eKYC Lab).

**Ai làm:** cả 3 thành viên, mỗi người dùng máy của mình; mỗi người là "người A" của chính mình, và người của một thành viên khác làm "người B" khi chụp cặp khác người.

**Chọn chuẩn hóa ảnh trước (làm một lần, khoảng 15 cặp CÙNG và 15 cặp KHÁC cho mỗi kiểu):** nút "Chuẩn hóa ảnh" ở eKYC Lab đổi giữa `pixel / 255` (mặc định theo model), `(pixel − 127,5) / 128` và `(pixel − 127,5) / 127,5`. Đổi kiểu sẽ hủy cặp đang chụp dở. Cột `norm` trong CSV ghi kiểu đã dùng (`255`, `128`, `127`). Chọn kiểu có khoảng cách lớn nhất giữa cosine thấp nhất của CÙNG và cao nhất của KHÁC, rồi dùng kiểu đó cho toàn bộ phép đo bên dưới (đổi kiểu thì phải đo lại).

**Số mẫu tối thiểu (mỗi người):** 30 cặp CÙNG người và 30 cặp KHÁC người, tổng khoảng 180 cặp cả nhóm. Cặp CÙNG: chụp hai ảnh của cùng một người trong cùng điều kiện, rồi đổi điều kiện. Cặp KHÁC: ảnh thứ nhất của người này, ảnh thứ hai của người kia.

**Điều kiện cần phủ (ghi vào ô ghi chú, mỗi nhóm ít nhất 5 cặp CÙNG và 5 cặp KHÁC):**
- [ ] Ánh sáng: phòng sáng, phòng tối vừa, ngược sáng cửa sổ.
- [ ] Góc: nhìn thẳng, lệch trái/phải khoảng 15°, ngẩng/cúi nhẹ.
- [ ] Đeo kính / không đeo kính; có/không khẩu trang (nếu muốn biết giới hạn).
- [ ] Ảnh in (giấy) đưa trước camera: ghi chú `in`. Dùng để xem điểm của ảnh giả mạo.
- [ ] Ảnh trên màn hình điện thoại khác: ghi chú `man hinh`. Cũng là ảnh giả mạo, kỳ vọng điểm thấp hoặc liveness chặn.
- [ ] Camera trước và camera sau (nút Đổi camera) nếu eKYC dùng cả hai.

**Cách đo:** bấm Chụp ảnh thứ nhất, Chụp ảnh thứ hai, xem cosine, rồi bấm **Cùng người** hoặc **Khác người** (nhãn do người đo quyết định, đừng dựa vào điểm). Gõ điều kiện vào ô ghi chú trước khi bấm nhãn. Chụp xong bấm **Xuất CSV**, lấy file ra máy tính:
`adb exec-out run-as com.example.mobilebanking cat cache/<tên file>.csv > <tên file>.csv` (tên file hiện trên màn hình). Gộp các CSV của cả nhóm vào một bảng tính.

**Cách đọc kết quả để chọn ngưỡng:**
1. Tách hai nhóm theo cột `label`. Tính với CÙNG: thấp nhất, trung bình, phân vị 5%; với KHÁC: cao nhất, trung bình, phân vị 95%.
2. Nếu phân vị 5% của CÙNG lớn hơn phân vị 95% của KHÁC thì hai nhóm tách được: chọn ngưỡng ở giữa hai giá trị đó, nghiêng về phía cao hơn một chút (ngân hàng ưu tiên không chấp nhận nhầm).
3. Nếu chồng lấn: với mỗi ngưỡng từ 0.30 đến 0.90 bước 0.02, đếm chấp nhận nhầm (KHÁC mà điểm ≥ ngưỡng) và từ chối nhầm (CÙNG mà điểm < ngưỡng). Chọn ngưỡng có chấp nhận nhầm bằng 0 trên mẫu ảnh in/màn hình và từ chối nhầm thấp nhất, rồi ghi tỉ lệ từ chối nhầm vào report.
4. Số `Ở ngưỡng X: từ chối nhầm / chấp nhận nhầm` dưới bảng trên màn hình chỉ tính ở ngưỡng đang cấu hình; dùng để kiểm tra nhanh, số liệu cho report lấy từ CSV gộp.
5. Đặt ngưỡng đã chọn vào `policy/main.faceMatchThreshold` (Firestore) hoặc `DEFAULT_MATCH_THRESHOLD`, đo lại 20 cặp để xác nhận, và ghi vào report: số mẫu, điều kiện, ngưỡng, tỉ lệ chấp nhận nhầm/từ chối nhầm, thời gian suy luận trung bình trên từng máy.

### Khối 13A: lấp lỗ nhỏ theo RUBRIC_AUDIT
Chạy với `USE_FIREBASE=true`, đã nạp dữ liệu mẫu MỚI (chạy lại seeder để có khoản vay 2 tuần) và dán `firestore.rules` mới. Làm trên 3 cỡ màn hình.
- [ ] **Khóa khách:** `officer01`, Tra cứu khách, mở Khách 1, nút "Khóa tài khoản" (viền và chữ màu cảnh báo) hiện; để trống lý do báo lỗi; nhập lý do rồi Khóa: Toast thành công, nút Khóa ẩn, khối "Tài khoản đang bị khóa" hiện; `auditLogs` có `LOCK_CUSTOMER` (before ACTIVE, after LOCKED kèm lý do); Khách 1 nhận thông báo bảo mật.
- [ ] **Khách bị khóa không giao dịch được:** trên máy khác đã đăng nhập sẵn Khách 1 rồi bị khóa: chuyển tiền tới bước Smart OTP báo tài khoản đã bị khóa (không đếm sai); thoát và đăng nhập lại báo "Tài khoản đã bị khóa...". Mở khóa bằng nút "Mở khóa tài khoản" thì đăng nhập và chuyển tiền lại được.
- [ ] **Nạp VNPay qua 2FA:** Khách 1 nạp 500.000 ₫: Tiếp tục sang Smart OTP (không qua cổng ngay), nhập đúng thì mới mở WebView cổng; nhập sai quá số lần cho phép hoặc Back thì không mở cổng và không cộng tiền. Nạp 12.000.000 ₫ phải quét mặt trước Smart OTP; `transactions.authMethod` lần lượt `OTP` và `OTP_FACE`.
- [ ] **Lãi theo tháng:** mở sổ tiết kiệm 6 tháng của Khách 1: thẻ "Lãi theo tháng" có 6 dòng, lãi tích lũy dòng cuối bằng "Lãi dự kiến"; tháng đã qua chữ đậm, tháng chưa tới chữ mờ.
- [ ] **Nhãn kỳ trả:** Chi tiết khoản vay 850 triệu hiện "Mỗi tháng" cạnh số tiền kỳ tới; khoản "Vay tiêu dùng (mỗi 2 tuần)" hiện "Mỗi 2 tuần", lịch có các kỳ cách nhau 14 ngày.
- [ ] **Chatbot:** "xem giao dịch trong tháng này" trả tổng hợp tháng và nút "Xem giao dịch trong tháng" mở Lịch sử đã chọn sẵn chip "Tháng này"; "giao dịch gần đây" mở Lịch sử không lọc; "hạn mức hôm nay" (và chip) hiện hạn mức còn lại, nút "Đổi hạn mức" mở màn Hạn mức; "lãi suất tiết kiệm" có nút mở sổ tiết kiệm; "khoản vay" với một khoản vay mở thẳng Chi tiết khoản vay (Khách 1 có hai khoản nên mở danh sách tài khoản).
- [ ] **Chụp CCCD thật:** `officer01` Tạo khách hàng, bước 2 xin quyền camera, khung hiện xem trước camera sau; chụp mặt trước rồi mặt sau (ô chuyển sang "Đã chụp"), tự sang bước khuôn mặt; quay lại bước CCCD, chạm ô "Mặt trước" để chụp lại; hoàn tất tạo khách (kể cả "Bỏ qua, đăng ký sau"): `kyc/{uid}` có `idFrontBase64` và `idBackBase64`; "Đăng ký lại khuôn mặt" sau đó KHÔNG làm mất hai ảnh; audit `ENROLL_KYC` có `idPhotos` là `STORED` và không chứa ảnh.
- [ ] **Từ chối quyền camera ở bước CCCD:** có thông báo, không sập; cấp quyền lại thì chụp được.
- [ ] **Thiết bị mới thật:** Khách 1 đăng nhập máy A, từ máy B xóa máy A trong "Thiết bị đã đăng nhập": giao dịch tiếp theo trên máy A bắt buộc quét mặt dù số tiền nhỏ (cần chạy lại luồng đăng nhập để cache tin cậy được nạp).
- [ ] **ORS shortest:** cần `ORS_API_KEY` thật và mạng. Màn Chỉ đường tới chi nhánh vẫn ra tuyến thật (không rơi về đường thẳng "ước tính"); Bản đồ chọn sẵn chi nhánh có đường đi bộ ngắn nhất trong 3 chi nhánh gần nhất (có thể khác chi nhánh gần nhất theo đường chim bay); tắt mạng thì chọn lại theo đường chim bay; chatbot "chi nhánh gần nhất" nói "đi bộ khoảng ..." khi có mạng, "cách khoảng ..." khi không.
- [ ] **Rules (`npm test` trong `firebase/rules-test`, JDK 21 trở lên):** 42 ca xanh, thêm ca ảnh CCCD (chỉ cán bộ ghi, tối đa 350.000 ký tự mỗi ảnh, kiểu chuỗi, tên trường lạ bị từ chối) và ca cán bộ khóa/mở khóa khách.

### Khối 13B: khách tự sửa thông tin và Rút tiền
Chạy với `USE_FIREBASE=true`, đã nạp dữ liệu mẫu và dán `firestore.rules` v3.2 (mới) vào console rồi Publish. Chế độ mock (`USE_FIREBASE=false`) chạy được hết, riêng các kiểm tra "Console Firestore" và Rules thì không áp dụng. Làm trên 3 cỡ màn hình (Pixel 4a, Medium Phone, Pixel 8 Pro). Đăng nhập Khách 1 `0901234567` / `Mav@12345`.

**Khách tự sửa email và địa chỉ (Cá nhân, Thông tin cá nhân, "Chỉnh sửa email và địa chỉ")**
- [ ] **Đúng:** form điền sẵn email và địa chỉ hiện tại, thẻ khách có chữ cái đầu, tên, CIF; không có ô số điện thoại, họ tên, CCCD, ngày sinh; ghi chú "do ngân hàng quản lý" hiện. Đổi email thành `moi@mail.com` và địa chỉ mới, bấm "Xác nhận bằng Smart OTP", nhập đúng PIN: về Thông tin cá nhân đã hiện giá trị MỚI kèm thông báo "Đã cập nhật email và địa chỉ"; SĐT, CCCD, ngày sinh không đổi. Màn Thông báo có "Thông tin cá nhân đã thay đổi". Console Firestore: `users/{uid}` chỉ `email`, `address` đổi; `auditLogs` có `CUSTOMER_SELF_EDIT` (actor và target là uid khách, `before` và `after` chỉ có `email` và `address`, id dạng `selfedit-<uid>-<64 ký tự hex HOA>`).
- [ ] **Sai dữ liệu:** email trống, `abc`, `a@b`: báo lỗi dưới ô email và KHÔNG sang Smart OTP; địa chỉ trống hoặc dài hơn 200 ký tự: báo lỗi dưới ô địa chỉ; giữ nguyên cả hai giá trị rồi bấm: báo "Bạn chưa thay đổi email hoặc địa chỉ". Khoảng trắng đầu cuối và khoảng trắng đôi trong địa chỉ được gọn lại.
- [ ] **Sai OTP:** nhập sai PIN: báo còn N lần như chuyển tiền, hồ sơ không đổi; sai tới ngưỡng khóa: về lại form với thông báo "Chưa xác nhận được Smart OTP", hồ sơ KHÔNG đổi, KHÔNG có audit, KHÔNG có thông báo. Đang xử lý thì Back bị chặn. Vào Smart OTP rồi Back về form: dữ liệu đã gõ còn nguyên.
- [ ] **Thử sửa trường bị cấm:** trên app không có đường nào sửa SĐT, họ tên, CCCD, ngày sinh. Kiểm Rules bằng `npm test` (4 ca "Khối 13B tự sửa": phone, fullName, nationalId, dateOfBirth, role, status, cif, kycStatus đều bị từ chối, kể cả lén kèm trong lần sửa email/địa chỉ hợp lệ) hoặc Rules Playground trên console (Simulate `update` `users/{uid}` với `phone`, đăng nhập bằng uid khách: phải bị từ chối).
- [ ] **Không audit thì không sửa được:** Rules Playground, `update` `users/{uid}` chỉ có `email`, `address` không kèm `auditLogs`: bị từ chối.
- [ ] **Giới hạn đã biết (BACKLOG 105):** đổi A sang B, về lại A, rồi A sang B lần thứ hai thì lần cuối app báo "Không cập nhật được thông tin", hồ sơ không đổi (cùng cặp trước/sau tạo trùng id audit). Đổi sang giá trị khác thì bình thường.
- [ ] **Cán bộ vẫn sửa được:** `officer01` sửa email/địa chỉ/SĐT của Khách 1 như cũ (audit `EDIT_CUSTOMER`); Khách 1 đăng nhập lại thấy giá trị cán bộ nhập.

**Rút tiền (Chi tiết tài khoản, ô "Rút tiền")**
- [ ] **Lối vào:** Tài khoản, mở tài khoản thanh toán `3344345334`: hàng lối tắt là Chuyển tiền, Nhận tiền, Sao kê, **Rút tiền** (không còn ô "Hạn mức"). Màn Hạn mức vẫn mở được từ Cá nhân, "Hạn mức giao dịch". Rút tiền mở sẵn đúng tài khoản đang xem.
- [ ] **Giao diện:** khối "Hình thức: Rút tiền mặt, ATM hoặc quầy MAV Bank (mô phỏng)", ô "Từ tài khoản" (có mũi tên khi khách có từ 2 tài khoản thanh toán; chọn được), số tiền lớn, "Hạn mức còn lại hôm nay", ba chip 500.000, 1.000.000, 5.000.000 (chạm là điền số), ô ghi chú tối đa 120 ký tự, nút Tiếp tục bị khóa khi số tiền trống hoặc không hợp lệ. Danh sách chọn tài khoản KHÔNG có sổ tiết kiệm và khoản vay.
- [ ] **Rút 500.000 (chỉ OTP):** chạm chip 500.000, ghi chú "Rút chi tiêu", Tiếp tục: sang thẳng Smart OTP ("Xác nhận rút 500.000 ₫ từ ..."), nhập đúng: màn "Rút tiền thành công" có số tiền xanh, giờ giao dịch, Mã giao dịch (MAV...), Hình thức "Rút tiền mặt", Từ tài khoản, Số dư còn lại = số dư cũ − 500.000. Thông báo "Rút tiền thành công" có. Lịch sử: dòng "Rút tiền mặt · Rút chi tiêu" −500.000 ₫ thành công. Console: `transactions` loại `WITHDRAW`, `authMethod` `OTP`, `fee` 0, `fromBalanceAfter` khớp; `accounts` có `dailyUsed` tăng 500.000.
- [ ] **Rút 12 triệu (có quét mặt):** dùng tài khoản `5588776611` (150 triệu). Gõ 12.000.000: hiện dòng "Số tiền này cần quét khuôn mặt trước khi xác nhận Smart OTP"; Tiếp tục: quét mặt (như chuyển 12 triệu, Khối 12), khớp rồi Smart OTP, thành công; `transactions.authMethod` là `OTP_FACE`. Sai mặt 3 lần: màn "Rút tiền thất bại" với "Khuôn mặt không khớp quá 3 lần", tiền không đổi, có audit `FACE_VERIFY_FAILED`. Rút đúng 10.000.000 thì KHÔNG quét mặt.
- [ ] **Tổng ngày vượt 20 triệu:** rút 9 triệu hai lần liên tiếp (lần hai không quét), rồi rút 3 triệu (tổng 21 triệu) bắt buộc quét mặt.
- [ ] **Vượt số dư:** trên `3344345334` gõ số lớn hơn số dư khả dụng: dòng đỏ "Số dư không đủ. Khả dụng ...", nút Tiếp tục khóa. (Nếu số dư đổi sau lúc nhập, giao dịch bị từ chối ở bước ghi: màn Thất bại "Số dư không đủ", có mã tham chiếu, tiền không đổi.)
- [ ] **Vượt hạn mức:** Cá nhân, Hạn mức giao dịch, đặt mỗi giao dịch 2.000.000 rồi vào Rút tiền gõ 3.000.000: "Vượt hạn mức mỗi giao dịch (2.000.000 ₫)", Tiếp tục khóa. Đặt hạn mức ngày 3.000.000, rút 2.000.000 thành công rồi rút 2.000.000 nữa: "Vượt hạn mức ngày. Còn lại hôm nay: 1.000.000 ₫". Hạn mức ngày đã dùng cũng tính cho chuyển tiền (rút tiền và chuyển tiền cộng dồn chung).
- [ ] **Tài khoản bị khóa:** tài khoản ở trạng thái đóng băng (FROZEN): form báo "Tài khoản đang bị khóa, không thể rút tiền"; kiểm bằng `WithdrawUseCaseTest.lockedAccount_isRejected` (chưa có lối thao tác khóa từng tài khoản trên giao diện cán bộ). Khách bị cán bộ khóa (mục 13A) thì Smart OTP báo tài khoản đã bị khóa, không rút được.
- [ ] **Tiết kiệm và khoản vay không rút được:** không có trong danh sách chọn tài khoản; ở use case bị chặn `ACCOUNT_NOT_WITHDRAWABLE` ("Chỉ tài khoản thanh toán mới rút được tiền"), kiểm bằng `WithdrawUseCaseTest.savingAccount_cannotBeWithdrawn`.
- [ ] **Sai OTP:** sai quá số lần: màn "Rút tiền thất bại" lý do OTP, tiền không đổi, có dòng FAILED trong Lịch sử. Thử lại (nút "Thử lại" về form, bấm Tiếp tục) là giao dịch mới; mất mạng giữa chừng rồi Thử lại không rút hai lần (cùng `txnId`).
- [ ] **Điều hướng:** màn thành công: Back hệ thống về trang chủ (không quay lại OTP); "Về trang chủ" về Home; "Xem lịch sử giao dịch" mở Lịch sử, Back từ Lịch sử về màn Chi tiết tài khoản (không về màn thành công). Xoay ngang rồi xoay lại ở form: số tiền và ghi chú còn nguyên.
- [ ] **Rules (`npm test` trong `firebase/rules-test`, JDK 21 trở lên):** 47 ca xanh, thêm "khách tự rút tiền mặt" (3 nghiệp vụ hợp lệ từ sổ cái Java; chặn vượt số dư, trừ thiếu, vượt hạn mức mỗi giao dịch và ngày, không tính vào hạn mức ngày, khai `authMethod` OFFICER, không có giao dịch kèm, rút hộ người khác, đổi loại giao dịch) và 4 ca "Khối 13B tự sửa".
- [ ] **Unit test:** `.\gradlew.bat testDebugUnitTest` xanh (gồm `WithdrawUseCaseTest` 17 ca, `WithdrawViewModelTest` 13 ca, `SelfEditProfileUseCaseTest` 7 ca, `RulesFixtureTest` so khớp fixture 19 kịch bản).
