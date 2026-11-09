# MAV Bank (Android)
Ứng dụng mobile banking cho môn Mobile Apps Development, TDTU. Nhóm 3 người, deadline 1/12/2026.

## Ràng buộc cứng
- Zero cost: chỉ dùng dịch vụ miễn phí, không thẻ tín dụng (Firebase Spark, VNPay sandbox). Ngoại lệ duy nhất: Google Maps SDK for Android + Routes API (chủ dự án chốt 09/11/2026), cần API key gắn tài khoản Google Cloud có thẻ do một thành viên tạo, đặt cảnh báo ngân sách và giới hạn key theo package + SHA-1 của cả 3 thành viên.
- Key và secret để trong local.properties, KHÔNG commit (khóa Google Maps/Routes, service-account.json). Ngoại lệ (chủ dự án chốt 09/11/2026, repo private): app/google-services.json và team.properties (khóa Maps/Routes, VNPay sandbox) được commit để clone về chạy ngay; service-account.json thì tuyệt đối không.
- Tên package gốc: com.example.mobilebanking.

## Stack
- Java 11, minSdk 26, XML + ViewBinding (không dùng Compose).
- Single Activity + Fragments + Navigation Component.
- MVVM + UseCase + Repository, ServiceLocator (không dùng Hilt).
- Firebase Auth + Firestore, Google Maps SDK for Android + Routes API cho bản đồ và chỉ đường (MAPS_API_KEY cho bản đồ và ROUTES_API_KEY cho chỉ đường, trong local.properties). Không có bản đồ offline (điều khoản Google không cho phép). Vị trí hiện tại: GPS thật, nếu không có hoặc ngoài TP.HCM thì dùng TDTU (19 Nguyễn Hữu Thọ).

## Cấu trúc package (com.example.mobilebanking)
- app/ (Activity, Application, ServiceLocator), common/ (tiện ích xuyên tầng), presentation/ (common + feature/<ten>), domain/ (model, repository, port, usecase, rules, service), data/ (firebase, local, mock, payment, map, face, chatbot).
- Phụ thuộc chỉ hướng vào trong: presentation và data -> domain; domain không import data, presentation hay Android UI. Chi tiết: docs/MAV Bank Architecture.md mục 9.

## Quy ước
- UI tiếng Việt, font Plus Jakarta Sans.
- Không hardcode màu, kích thước: dùng colors.xml, dimens.xml, styles theo Design System.
- Màu đặt tên mav_<nhóm>_<tên> (vd mav_bg_brand, mav_text_primary), khớp Android code syntax trong Figma. Màu prim_* chỉ dùng nội bộ trong colors.xml.
- Dimen dùng mav_space_* (spacing) và mav_radius_*. Style chữ dùng MAV.TextAppearance.*. Theme: Theme.MAVBank (chỉ light).
- Một màn hình = Fragment + layout XML + ViewModel. Làm với dữ liệu mock trước, nối Firebase sau.
- Tên layout: fragment_<ten>.xml, item_<ten>.xml. Icon: ic_<ten>.xml (vector) trong res/drawable, 24dp, nét vẽ dùng @color/mav_icon_default. Đổi màu bằng app:tint hoặc android:tint, không sửa strokeColor trong file.
- Trả lời và comment bằng tiếng Việt, giữ nguyên thuật ngữ tiếng Anh.

## Responsive
- Chỉ hỗ trợ phone dọc.
- Dùng dp cho kích thước, sp cho chữ.
- Không đặt width/height cố định cho layout lớn, dùng ConstraintLayout (0dp, guideline) hoặc match_parent.
- Nội dung dài phải cuộn được (ScrollView hoặc RecyclerView).
- Mỗi màn hình phải test trên 3 cỡ: Pixel 4a (nhỏ), Medium Phone, Pixel 8 Pro (lớn).

## Business rule quan trọng
- Cần sinh trắc học khi giao dịch: > 10 triệu/lần, > 20 triệu/ngày, hoặc thiết bị mới. Đăng nhập trên thiết bị lạ không có màn vân tay riêng (đã bỏ 09/11/2026), chỉ tạo lại PIN Smart OTP.
- Chuyển liên ngân hàng (kiểu Napas) là mô phỏng, chỉ trừ tiền bên gửi.
- Khách hàng không tự đăng ký, tài khoản do cán bộ tạo ở quầy.

## Tài liệu
Đọc thư mục docs/ trước khi code tính năng mới. Figma: https://www.figma.com/design/JHXA8omuGZISghmzykQA1J/MAV-Bank-UI

## Cách làm việc
Mỗi lần làm một màn hình, cho xem diff trước khi lưu, chạy build kiểm tra rồi mới sang màn tiếp.
