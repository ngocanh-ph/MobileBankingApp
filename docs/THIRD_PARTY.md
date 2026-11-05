# MAV Bank: thành phần bên thứ ba

Cập nhật: 26/10/2026. Đồ án học thuật, không phát hành thương mại. Mọi xử lý khuôn mặt chạy trên máy, ảnh và vector không gửi tới dịch vụ ngoài.

## Thư viện eKYC (Khối 12)

| Thành phần | Phiên bản | Giấy phép | Ghi chú |
|---|---|---|---|
| AndroidX CameraX (core, camera2, lifecycle, view) | 1.6.2 (trước đây 1.4.2) | Apache-2.0 | Xem trước và phân tích khung hình. Nâng từ 1.4.2 lên 1.6.2 (bản stable mới nhất, đồng bộ 4 artifact) để sửa lỗi emulator Pixel 10 Pro API 37 "Dynamic range profile cannot be converted to a DynamicRange object: 8192"; Preview ép SDR trong `CameraBinder` |
| Google ML Kit Face Detection (bản bundled, `com.google.mlkit:face-detection`) | 16.1.7 | Điều khoản ML Kit của Google (dùng miễn phí, không cần thẻ, không cần mạng) | Model nằm trong APK, chạy offline; cho hộp mặt, toạ độ hai mắt, xác suất mắt mở, xác suất cười, góc quay đầu |
| ZXing core (`com.google.zxing:core`) | 3.5.3 | Apache 2.0 | Chỉ MÃ HÓA mã VietQR ở màn Nhận tiền, không cần mạng, không đọc mã |
| TensorFlow Lite (`org.tensorflow:tensorflow-lite`) | 2.16.1 | Apache-2.0 | Chạy model nhận diện mặt trên CPU |

## Model nhận diện mặt (.tflite): Qualcomm AI Hub MobileFaceNet

Đã chốt ngày 26/10/2026. File: `app/src/main/assets/face/face_embedder.tflite` (đổi tên từ `mobile_facenet.tflite` trong gói). Bản LICENSE đi kèm model: `app/src/main/assets/face/LICENSE-MobileFaceNet.txt` (Apache License 2.0, nguyên văn từ foamliu/MobileFaceNet, theo yêu cầu phân phối của Apache-2.0).

| Mục | Giá trị |
|---|---|
| Tên và phiên bản | MobileFaceNet, Qualcomm AI Hub Models bản phát hành 0.65.0, độ chính xác float, runtime TFLite (QAIRT 2.50.0) |
| Nguồn | Trang model: https://huggingface.co/qualcomm/MobileFaceNet . Gói tải: https://qaihub-public-assets.s3.us-west-2.amazonaws.com/qai-hub-models/models/mobile_facenet/releases/v0.65.0/mobile_facenet-tflite-float.zip (3.720.861 byte). Triển khai gốc: https://github.com/foamliu/MobileFaceNet |
| Giấy phép mã nguồn | Apache-2.0 (model card Qualcomm ghi `apache-2.0`; LICENSE của foamliu/MobileFaceNet là Apache License 2.0) |
| Giấy phép trọng số và dữ liệu huấn luyện | Model card không ghi giấy phép riêng cho trọng số. Huấn luyện trên MS-Celeb-1M (bản refined, 3.804.846 khuôn mặt, 85.164 danh tính, loss ArcFace); bộ dữ liệu này có điều khoản chỉ cho nghiên cứu phi thương mại và đã bị Microsoft gỡ. **Vì vậy chỉ dùng cho đồ án học thuật, không phát hành, chạy hoàn toàn trên thiết bị** (ảnh và vector không gửi ra ngoài) |
| Kích thước file | 3.988.392 byte (SHA-256 `2046ab776fba2ec7e420767ffe7eb74a7402a8412d3d7ea8b9f4ca8420e5f3d7`) |
| Đầu vào | Hai tensor `img1`, `img2`, mỗi tensor float32 `[1, 3, 112, 112]` (NCHW, thứ tự R, G, B), khoảng giá trị [0, 1] theo `metadata.json` |
| Đầu ra | `embeddings` float32 `[2, 128]`: vector của `img1` và `img2` |
| Chuẩn hóa mặc định | `pixel / 255`. eKYC Lab cho đổi sang `(pixel − 127,5) / 128` hoặc `(pixel − 127,5) / 127,5` để so bằng số đo |
| Người xác nhận giấy phép, ngày | (nhóm điền: tên, ngày) |

Cách app dùng model hai đầu vào: ảnh thật đưa vào CẢ HAI tensor và lấy hàng đầu của `embeddings`; hai hàng phải gần giống nhau (cosine ≥ 0,99), lệch nhiều nghĩa là tiền xử lý hoặc layout sai (cảnh báo ở bản debug). Mỗi lần suy luận tốn gấp đôi so với model một ảnh. Đo trên emulator Pixel 10 Pro (x86_64): khoảng 43 ms mỗi lần (chỉ phần model, 20 lần chạy); số trên điện thoại thật cần đo lại.

Loader nhận dạng model từ shape tensor lúc nạp, không dựa vào tên file: một đầu vào `[1,N,N,3]` (NHWC) hoặc một/hai đầu vào giống nhau `[1,3,N,N]` (NCHW), đầu ra `[k,D]` với k bằng số đầu vào, float32. Dạng khác thì `TfliteFaceEmbedder.isAvailable()` là false và app dùng bản mock. Vì model có thể thay, vector lưu kèm `modelVersion` (ví dụ `tflite-112-128-nchw-x2`) và chuẩn hóa đang dùng phải giữ nhất quán giữa lúc đăng ký và lúc xác minh.
