# MAV Bank: thành phần bên thứ ba

Cập nhật: 26/10/2026. Đồ án học thuật, không phát hành thương mại. Mọi xử lý khuôn mặt chạy trên máy, ảnh và vector không gửi tới dịch vụ ngoài.

## Thư viện eKYC (Khối 12)

| Thành phần | Phiên bản | Giấy phép | Ghi chú |
|---|---|---|---|
| AndroidX CameraX (core, camera2, lifecycle, view) | 1.4.2 | Apache-2.0 | Xem trước và phân tích khung hình |
| Google ML Kit Face Detection (bản bundled, `com.google.mlkit:face-detection`) | 16.1.7 | Điều khoản ML Kit của Google (dùng miễn phí, không cần thẻ, không cần mạng) | Model nằm trong APK, chạy offline; cho hộp mặt, toạ độ hai mắt, xác suất mắt mở, xác suất cười, góc quay đầu |
| TensorFlow Lite (`org.tensorflow:tensorflow-lite`) | 2.16.1 | Apache-2.0 | Chạy model nhận diện mặt trên CPU |

## Model nhận diện mặt (.tflite): CHƯA CHỐT

Trạng thái: **chưa có file model nào trong repo**. App tìm `app/src/main/assets/face/face_embedder.tflite`; thiếu thì `TfliteFaceEmbedder.isAvailable()` là false, eKYC Lab báo "chưa có model" và các màn thật dùng bản mock.

Lý do chưa thêm: mã nguồn các dự án MobileFaceNet/FaceNet phổ biến dùng giấy phép Apache-2.0 hoặc MIT, nhưng **trọng số được huấn luyện trên MS-Celeb-1M / VGGFace2 / CASIA-WebFace**, các bộ dữ liệu có điều khoản chỉ cho nghiên cứu phi thương mại (MS-Celeb-1M đã bị Microsoft gỡ). Chưa có nguồn nào ghi rõ giấy phép riêng cho file trọng số. Cần nhóm xác nhận trước khi thêm (xem báo cáo pha A).

Yêu cầu kỹ thuật của loader (đọc từ chính model, không cần sửa code): đầu vào float32 `[1, N, N, 3]` (N khoảng 112), đầu ra float32 `[1, D]` (D từ 128 đến 192 hoặc 512). Tiền xử lý đang giả định kiểu MobileFaceNet: RGB, `(pixel - 127,5) / 128`. Model khác (FaceNet 160x160) cần xem lại công thức này.

Khi đã chọn model, điền vào bảng dưới rồi mới commit file `.tflite`:

| Mục | Giá trị |
|---|---|
| Tên và phiên bản | (chưa chọn) |
| Nguồn (URL, commit) | |
| Giấy phép mã nguồn | |
| Giấy phép trọng số và dữ liệu huấn luyện | |
| Kích thước file | |
| Người xác nhận giấy phép, ngày | |
