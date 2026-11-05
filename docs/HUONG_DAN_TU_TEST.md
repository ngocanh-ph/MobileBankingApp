# Hướng dẫn tự test MAV Bank (theo yêu cầu đề và các màn hình người dùng)

Mục tiêu: tự kiểm tra **mọi chức năng người dùng nhìn thấy** và bám đề bài. Không test sâu backend (Firestore rules, sổ cái, script seed). Các ca backend đã có trong `docs/KICH_BAN_TEST_HE_THONG.md` và `firebase/rules-test`.

Cách ghi kết quả: mỗi dòng ghi **Đạt**, **Lỗi** (kèm ảnh chụp màn hình) hoặc **Chưa kiểm**.

---

## 0. Chuẩn bị

- **Máy:** emulator Pixel 4a (nhỏ), Medium Phone, Pixel 8 Pro (lớn). Chỉ kiểm chiều dọc.
- **Tài khoản mẫu** (mật khẩu chung `Mav@12345`, chi tiết xem `docs/TEST_CHECKLIST.md`):
  - Khách 1: `0901234567` (có 3 tài khoản thanh toán, 1 sổ tiết kiệm, 1 khoản vay).
  - Khách 2: `0933221100`.
  - Khách 3: `0912345678` (bắt buộc đổi mật khẩu lần đầu, chưa có khuôn mặt).
  - Cán bộ: `officer01`.
- **Hai máy ảo cùng lúc** để test luồng khách và cán bộ (xem mục 9).

---

## 1. Đăng nhập và bảo mật (yêu cầu: bảo mật, hồ sơ người dùng)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 1.1 | Đăng nhập sai mật khẩu | Báo lỗi, không vào Trang chủ |
| 1.2 | Đăng nhập lại trên máy mới sau khi khách đã hoàn tất lần đầu (xóa dữ liệu app) | Màn "Xác thực thiết bị" bằng vân tay, rồi tạo PIN 6 số, rồi vào Trang chủ |
| 1.3 | Tạo PIN yếu (111111, 123456) | Bị từ chối |
| 1.4 | Đăng nhập khách lần đầu (Khách 1, 2, 3 và khách mới do cán bộ tạo đều là mật khẩu tạm) | Vào thẳng màn "Đổi mật khẩu lần đầu", **không có ô mật khẩu cũ**, không có bước SMS hay vân tay. Màn có: Mật khẩu mới (tick các điều kiện, thanh độ mạnh), Nhập lại mật khẩu, nút "Hoàn tất". Mật khẩu yếu, nhập lại không khớp, trùng mật khẩu tạm đều báo lỗi đúng ô. Nút Back không thoát được. Hoàn tất thì sang thiết lập PIN; tạo PIN xong **tự vào Trang chủ và hiện thông báo "Thiết lập mã PIN thành công" tự tắt**, không có nút nào phải bấm |
| 1.5 | Đổi mật khẩu | Sai mật khẩu cũ báo lỗi; mật khẩu yếu báo thiếu điều kiện; thanh độ mạnh đổi màu |
| 1.6 | Đăng nhập bằng sinh trắc học (công tắc trong Cá nhân) | Máy chưa có vân tay: báo chưa đăng ký; đã bật thì vào thẳng Trang chủ |
| 1.7 | Màn mật khẩu, Smart OTP | Không chụp được màn hình (FLAG_SECURE) |
| 1.8 | Quản lý Smart OTP | Mã 6 số đổi mỗi 30 giây; đổi PIN: sai PIN cũ báo lỗi |
| 1.9 | Hạn mức giao dịch | Đặt hợp lệ, xác nhận Smart OTP thì lưu. Đặt 0, dưới 1 triệu, vượt trần báo lỗi đúng dòng |
| 1.10 | Thiết bị đã đăng nhập | "Thiết bị này" không có nút đăng xuất; thiết bị khác có hộp xác nhận |
| 1.11 | Đăng xuất | Hộp xác nhận; Hủy thì ở lại |

## 2. Khuôn mặt và FaceID (yêu cầu: sinh trắc theo ngưỡng)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 2.1 | Khách bật FaceID trong Cá nhân | Cần có khuôn mặt đã đăng ký; chưa có thì hướng dẫn đến quầy |
| 2.2 | Chuyển 5 triệu khi đã bật FaceID | Xác nhận bằng khuôn mặt (có thể chuyển sang Smart OTP) |
| 2.3 | Chuyển 12 triệu (trên 10 triệu/lần) | Bắt buộc quét khuôn mặt |
| 2.4 | Quét khớp / không khớp | "Khớp" đi tiếp; "Không khớp, còn N lần thử" đúng số lần |
| 2.5 | Thiết bị mới | Yêu cầu Smart OTP + khuôn mặt |
| 2.6 | Khách 3 (chưa có mặt) chuyển số tiền lớn | Báo cần đăng ký khuôn mặt, không cho tiếp tục |

Gợi ý: nếu không có camera thật, dùng camera ảo của emulator. Khuôn mặt mẫu của Khách 1 và 2 là vector giả, nên "khớp" thật cần đăng ký mặt người thử trước (xem `TEST_CHECKLIST.md`, mục Khuôn mặt).

## 3. Trang chủ khách (yêu cầu: giao diện theo Figma)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 3.1 | Mở Trang chủ | Lời chào theo giờ, tên khách, mã số tài khoản chính, số dư **ẩn** |
| 3.2 | Bấm chuông | Mở danh sách thông báo; chấm đỏ mất khi đã đọc |
| 3.3 | Bấm mũi tên cạnh số tài khoản | Mở danh sách tài khoản |
| 3.4 | Lưới tiện ích | Có đủ 8 ô, gồm ô Bản đồ |
| 3.5 | Nút Hỗ trợ 24/7 | Mở chatbot |
| 3.6 | Nav dưới | Đủ 5 mục, không có lối vào khu cán bộ |

## 4. Danh sách và chi tiết tài khoản (yêu cầu: quản lý tài khoản)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 4.1 | Mở Tài khoản | 3 nhóm: Thanh toán, Tiết kiệm, Tiền vay |
| 4.2 | Thẻ thanh toán | Hiện số dư khả dụng |
| 4.3 | Thẻ tiết kiệm | Hiện lãi suất và lãi tháng ước tính |
| 4.4 | Thẻ vay | Hiện số tiền phải trả mỗi tháng |
| 4.5 | Khách có từ 2 tài khoản thanh toán | Danh sách hiện đủ cả hai |
| 4.6 | Bấm một tài khoản thanh toán | Chi tiết có Nạp tiền, nút lịch sử; **không còn nút Rút tiền** |
| 4.7 | Lịch sử giao dịch | Có lọc, thống kê; giao dịch vừa làm hiện ở đây |

## 5. Chuyển tiền (yêu cầu: giao dịch)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 5.1 | Chuyển tiền, chọn người nhận từ danh bạ | Sang thẳng màn thông tin |
| 5.2 | Nhập số tài khoản 10 số | Có nút Tiếp tục; sai định dạng báo lỗi |
| 5.3 | Bật "Cùng chủ" | Chỉ chọn được tài khoản của chính khách |
| 5.4 | Nhập số tiền 5.000.000 | Ô tự thêm dấu chấm; có dòng "Bằng chữ" đúng |
| 5.5 | Nội dung chuyển khoản | Đếm ký tự đúng |
| 5.6 | Xác nhận | Hiện đủ: tài khoản nguồn, người nhận, số tiền, hình thức, phí, nội dung, tổng tiền; có lời nhắc không hoàn tiền |
| 5.7 | Thành công | Màn kết quả có mã tham chiếu, thời gian, số dư sau giao dịch |
| 5.8 | Chuyển liên ngân hàng (chọn ngân hàng khác MAV) | Tính phí; tiền chỉ trừ bên gửi (mô phỏng) |
| 5.9 | Vượt hạn mức mỗi giao dịch (đặt 2 triệu, chuyển 3 triệu) | Báo vượt hạn mức |
| 5.10 | Số dư không đủ | Báo lỗi, không trừ tiền |

## 6. Nạp tiền (yêu cầu: giao dịch)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 6.1 | Trang chủ: bấm nút "Tài khoản"; chọn một tài khoản thanh toán; bấm "Nạp tiền" | Nút Trang chủ mở danh sách tài khoản. Nạp tiền ở chi tiết tài khoản mở màn "Nhận tiền" với mã VietQR và số tài khoản |
| 6.2 | Quét mã QR bằng app ngân hàng khác (hoặc app quét bất kỳ, xem chuỗi) | Mã đọc được, có số tài khoản đúng |
| 6.3 | Bấm "Sao chép số tài khoản" | Có thông báo đã sao chép; dán ra chỗ khác thấy đúng số |
| 6.4 | Khách có 2 tài khoản thanh toán: đổi tài khoản nhận | QR và số đổi theo |
| 6.5 | Bấm "Nạp từ tài khoản của tôi" | Mở Chuyển tiền, người nhận là tài khoản đang xem, chọn tài khoản nguồn khác |
| 6.6 | Bấm "Nạp qua VNPAY-QR" | Mở VNPay sandbox **thẳng trang "Quét mã qua App Ngân hàng/Ví điện tử"** (VNPAY QR), không còn chọn thẻ hay ngân hàng; thanh toán xong về app và số dư tăng đúng số tiền |
| 6.7 | Quét QR (nút giữa thanh nav) bằng mã VietQR hợp lệ (camera hoặc "Chọn QR từ ảnh") | Mở Chuyển tiền với tài khoản, số tiền, nội dung điền sẵn |
| 6.8 | Quét mã không phải VietQR | Báo đúng lý do: "không phải VietQR", "bị lỗi hoặc quét chưa rõ", "không có tài khoản ngân hàng (ví dụ mã thương nhân VNPAY-QR)", hoặc "Không tìm thấy mã QR trong ảnh" |
| 6.9 | Trên emulator quét bằng camera ảo | Camera ảo mờ, thường không đọc được. Dùng "Chọn QR từ ảnh" (đưa ảnh QR vào thư viện của máy ảo) để test chắc chắn |

## 7. Tiết kiệm (yêu cầu: sản phẩm tiết kiệm)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 7.1 | Mở sổ tiết kiệm | Có lãi suất, kỳ hạn, ngày gửi, ngày đáo hạn, bảng lãi từng tháng |
| 7.2 | Rút một phần | Nhập số tiền; số lớn hơn gốc hoặc bằng 0 báo lỗi; xác nhận hiện lãi dự kiến |
| 7.3 | Xác thực rút một phần | Smart OTP; trên 10 triệu thì thêm khuôn mặt |
| 7.4 | Kết quả rút một phần | Thành công; gốc còn lại đúng; tiền về tài khoản thanh toán |
| 7.5 | Tất toán trước hạn | Hiện số tiền nhận (gốc + lãi không kỳ hạn); xác nhận OTP; sổ chuyển sang đã đóng |
| 7.6 | Sổ đã tất toán | Không còn nút rút hay tất toán |

## 8. Khoản vay (yêu cầu: sản phẩm vay)

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 8.1 | Mở khoản vay | Có dư nợ, kỳ tới, số tiền kỳ tới, lịch trả nợ |
| 8.2 | Trả kỳ này | Xác thực; thành công thì kỳ được đánh dấu đã trả; dư nợ giảm |
| 8.3 | Khoản vay có kỳ 2 tuần | Lịch hiện đúng chu kỳ |

## 9. Tiện ích, bản đồ, chatbot

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 9.1 | Thanh toán tiền điện (mã `PE0123456789`) | Hiện hóa đơn, xác nhận, kết quả |
| 9.2 | Thanh toán tiền nước (mã `WA0123456789`) | Như trên |
| 9.3 | Nạp điện thoại, đặt vé phim, khách sạn, mua hàng | Mỗi luồng đi hết, có kết quả |
| 9.4 | Bản đồ chi nhánh | Hiện bản đồ và danh sách chi nhánh; cho phép tìm đường (cần mạng) |
| 9.5 | Chatbot | Hỏi các ý định có sẵn (số dư, chuyển tiền, mở tài khoản...) được trả lời; có link mở đúng màn |

## 10. Thông tin cá nhân

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 10.1 | Mở Cá nhân | Họ tên, CCCD (che giữa), ngày sinh, SĐT **chỉ đọc** |
| 10.2 | Bấm bút ở Email | Mở popup sửa email; xác nhận Smart OTP mới lưu |
| 10.3 | Bấm bút ở Địa chỉ | Chọn Tỉnh/Thành, Phường/Xã, số nhà; lưu được |
| 10.4 | Cài đặt bảo mật | Có Đổi mật khẩu, Cài đặt xác thực giao dịch, Cài đặt đăng nhập |

## 11. Khu cán bộ (yêu cầu: vai trò cán bộ)

Đăng nhập `officer01`.

| # | Thao tác | Kết quả đúng |
|---|---|---|
| 11.1 | Trang chủ cán bộ | Có 5 nghiệp vụ; hiện mã nhân viên và chi nhánh |
| 11.2 | Tạo khách 3 bước | Bước 1 địa chỉ Tỉnh/Phường bắt buộc; bước 2 chụp CCCD; bước 3 tự tạo tài khoản thanh toán |
| 11.3 | Tạo khách thiếu họ tên, CCCD sai độ dài, SĐT trùng | Báo lỗi đúng ô |
| 11.4 | Màn kết quả tạo khách | Có CIF, tên đăng nhập, mật khẩu tạm, số tài khoản |
| 11.5 | Tra cứu khách theo SĐT, CCCD, CIF, tên một phần | Tìm đúng; không có thì báo trống |
| 11.6 | Mở tài khoản mới cho khách | Có số 10 chữ số, hiện ở khách |
| 11.7 | Lập khoản vay | Số tiền kỳ tới đúng công thức |
| 11.8 | Đổi lãi suất tiết kiệm | Khách có sổ nhận thông báo đổi lãi |
| 11.9 | Mở quyền đăng ký khuôn mặt cho khách (xem mục 12) | Trạng thái đổi ngay |
| 11.10 | Khóa và mở khóa khách | Khóa cần nhập lý do; khách bị khóa không đăng nhập được |
| 11.11 | Hồ sơ của tôi | Sửa email và địa chỉ bằng popup; không sửa được mã nhân viên |

## 12. Luồng khách tự đăng ký khuôn mặt (2 máy ảo)

1. Máy A: cán bộ đăng nhập, Tra cứu, mở khách Khách 3 (`0912345678`), bấm **Mở quyền đăng ký khuôn mặt**.
2. Máy B: khách đăng nhập. Kiểm tra **có thông báo "Đăng ký khuôn mặt"** trong chuông.
3. Máy B: bấm thông báo, mở đúng màn đăng ký khuôn mặt, quét mặt.
4. Máy A (không cần làm gì): trong vòng vài giây, trạng thái khuôn mặt đổi sang "Đã đăng ký".
5. Máy B: quyền đã tự đóng; mở lại màn đăng ký thì báo chưa được mở.

---

## 13. Kiểm tra trên mỗi cỡ màn hình

Làm cho mọi màn ở trên, trên cả ba máy ảo:
- [ ] Không chữ bị cắt; nút chính không bị che bởi thanh hệ thống hoặc bàn phím.
- [ ] Nội dung dài cuộn được.
- [ ] Xoay ngang rồi xoay lại: không văng, không mất dữ liệu đang nhập.
- [ ] Số tiền dạng `1.234.567 ₫`; chữ tiếng Việt có dấu đúng.
- [ ] Đặt cỡ chữ hệ thống lớn nhất: vẫn dùng được.

## 14. Không cần test trong bản này

- Firestore rules, sổ cái, giao dịch trên Firestore, script seed (đã có test riêng).
- Các ca chỉ có ý nghĩa cho kỹ thuật (crash log, performance đo bằng công cụ).
