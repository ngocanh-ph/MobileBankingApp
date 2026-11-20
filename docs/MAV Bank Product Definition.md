# MAV Bank: Product Definition (v1, chốt 09/10/2026)

## 1. Vision
Ứng dụng ngân hàng số bán lẻ cho cá nhân (Android), vận hành như app banking thực tế. Nguyên tắc: tiền đúng tuyệt đối (VND, kiểu Long), an toàn trước tiện lợi, mọi thao tác tiền và thao tác Officer đều có log, một transaction pipeline duy nhất cho mọi dòng tiền.

## 2. Role
- Customer: chuyển tiền, rút tiền mặt từ tài khoản thanh toán (mô phỏng ATM hoặc quầy), trả hóa đơn, tự mở sổ tiết kiệm có kỳ hạn từ tài khoản thanh toán (online: Smart OTP, thêm khuôn mặt khi vượt ngưỡng sinh trắc; Officer vẫn mở sổ ở quầy), xem tiết kiệm và khoản vay, xem thông tin cá nhân và tự sửa đúng hai trường **email và địa chỉ** của mình (xác nhận Smart OTP, không cần quét mặt, ghi audit `CUSTOMER_SELF_EDIT` và gửi thông báo). Số điện thoại, họ tên, CCCD, ngày sinh vẫn do Officer sửa ở quầy.
- Officer: tạo account cho khách, hỗ trợ eKYC, sửa dữ liệu khách theo yêu cầu (số điện thoại, email, địa chỉ... có audit log `EDIT_CUSTOMER`; họ tên, CCCD, ngày sinh gắn với eKYC nên khóa), chỉnh lãi suất.
  Chỉ 2 role theo đề. Thao tác nhạy cảm của Officer ghi audit log.
## 3. Phạm vi
Trong phạm vi: Profiles, Security (eKYC, OTP), Account (checking, saving, mortgage), Transaction, Utilities, Navigation, Chatbot.
Ngoài phạm vi (ghi rõ trong report): thẻ vật lý, đa tiền tệ, chuyển tiền quốc tế, tích hợp ngân hàng thật, xử lý nợ xấu, thuế.

## 4. Utilities: 7 dịch vụ, 3 pattern, provider mock
| Pattern | Luồng | Dịch vụ |
|---|---|---|
| Bill payment | Nhập mã (KH hoặc đơn hàng), tra cứu, xác nhận, thanh toán | Điện, Nước, Đơn hàng sàn TMĐT (Shopee, Lazada, Tiki) |
| Top-up | Chọn nhà mạng và mệnh giá, xác nhận, thanh toán | Nạp điện thoại |
| Catalog checkout | Tìm, chọn, xác nhận, thanh toán, nhận vé hoặc đơn | Vé máy bay, vé phim, khách sạn |
Provider là mock theo interface chuẩn (dữ liệu giả, thanh toán trừ tiền thật trong hệ thống). Thay bằng API thật chỉ cần đổi lớp cài đặt.

## 5. Business rules
### Bắt buộc (QĐ 2345/QĐ-NHNN, hiệu lực 1/7/2024; đối chiếu lại văn bản gốc khi viết report)
- Chuyển tiền trên 10 triệu một giao dịch: xác thực sinh trắc học.
- Tổng giao dịch trong ngày vượt 20 triệu: sinh trắc học; sau mốc này mọi giao dịch tiếp theo trong ngày đều cần sinh trắc học.
- Giao dịch lần đầu trên mobile banking hoặc trên thiết bị khác lần trước: sinh trắc học.
- Dưới ngưỡng trên: OTP.
- Phạm vi của BiometricRule: chỉ áp cho chuyển tiền sang tài khoản khác, thanh toán (hóa đơn, nạp điện thoại, mua hàng, trả nợ) và rút tiền mặt, vì tiền rời khỏi tài khoản của khách. Rút tiền (Khối 13B) dùng đúng ngưỡng của chuyển tiền: trên `policy.biometricPerTxn` một lần, vượt `biometricDaily` trong ngày hoặc thiết bị mới thì quét mặt rồi Smart OTP; ngược lại chỉ Smart OTP. Rút tiền tính vào hạn mức mỗi giao dịch và hạn mức ngày của tài khoản như chuyển khoản, không có phí, và chỉ tài khoản thanh toán (checking) rút được (tiết kiệm và khoản vay thì không). Rút tại quầy do cán bộ làm (`authMethod` `OFFICER`) vẫn không tính vào hạn mức của khách. Tất toán tiết kiệm trước hạn chỉ chuyển tiền từ sổ về tài khoản thanh toán của CHÍNH khách nên chỉ cần Smart OTP, không bắt khuôn mặt dù trên 10 triệu (lý do: không có người nhận khác, không có rủi ro chuyển tiền cho kẻ gian; vẫn cần OTP để chống người cầm máy tự ý tất toán và mất lãi).
### Chính sách MAV Bank (config trong database, Officer chỉnh được)
- Liên ngân hàng kiểu Napas 24/7, tối đa 500 triệu một giao dịch.
- Hạn mức mặc định 500 triệu một giao dịch, 1 tỷ một ngày; Customer tự đặt hạn mức thấp hơn.
- Bảng phí là config.
- Xác thực giao dịch bằng Smart OTP gắn thiết bị (chi tiết ở Architecture).
- Sai OTP hoặc PIN nhiều lần thì khóa tạm, Officer mở khóa.
- Trạng thái giao dịch: PENDING, SUCCESS, FAILED, REVERSED, có mã tham chiếu duy nhất.
- Tiền tệ chỉ VND, kiểu Long. Số tài khoản 10 chữ số, duy nhất.
## 6. Mortgage
Làm cả 2 phương pháp, Officer chọn khi tạo khoản vay:
- Dư nợ giảm dần: gốc mỗi kỳ = P/n; lãi kỳ k = dư nợ đầu kỳ x lãi suất kỳ.
- Niên kim (annuity): PMT = P x r / (1 - (1 + r)^-n).
  Kỳ trả: hàng tháng (r = lãi năm/12, n = năm x 12) hoặc mỗi 2 tuần (r = lãi năm/26, n = năm x 26).
  Hiển thị: số tiền kỳ tới và bảng lịch trả nợ (gốc, lãi, tổng, dư nợ còn lại).
  Ví dụ: vay 500 triệu, 9%/năm, 10 năm, trả tháng. Niên kim khoảng 6,33 triệu mỗi tháng. Dư nợ giảm dần kỳ đầu 7,92 triệu (gốc 4,17 + lãi 3,75).
  Tùy chọn ưu đãi cố định N tháng rồi thả nổi: làm sau nếu còn thời gian.
## 7. Saving
Lãi = tiền gửi x lãi suất năm x số ngày / 365. Hiển thị lãi suất và lãi ước tính mỗi tháng. Rút trước hạn tính lãi không kỳ hạn.

## 8. Phân phối app
KHÔNG đăng Google Play (thầy đồng ý bỏ yêu cầu này vì tốn phí). Phân phối bằng APK release đã ký, và Firebase App Distribution (miễn phí) nếu cần. App ghi rõ là ứng dụng minh họa học tập, thanh toán chạy sandbox.

## 9. Tên và nhóm
Tên app: MAV Bank. Nhóm 3 người. Deadline 01/12/2026.