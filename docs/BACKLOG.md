# MAV Bank: Backlog (việc đã hoãn)

Cập nhật: 14/10/2026. Danh sách các việc cố ý để lại khi làm khối Auth (Splash, Login, Quên mật khẩu, Thiết bị mới, Smart OTP) với dữ liệu mock.

## Auth

| # | Việc hoãn | Hiện trạng | Cần làm | Tham chiếu |
|---|---|---|---|---|
| 1 | UseCase cho luồng Auth thật | `AuthViewModel` gọi thẳng `AuthRepository` vì luồng mock chỉ chuyển tiếp | Tách `LoginUseCase`, `VerifyDeviceUseCase`, `SetupSmartOtpUseCase`... khi có nghiệp vụ thật (đếm lần sai, kiểm tra thiết bị, đọc policy) | Architecture mục 2 (UI → ViewModel → UseCase → Repository) |
| 2 | Khóa tạm khi sai OTP/PIN nhiều lần | `MockAuthRepository` không đếm số lần sai | Đếm lần sai trong storage gắn Keystore và trong `users/{uid}`; vượt `otpMaxAttempts` thì khóa `lockMinutes` phút; TOTP chỉ nhận cửa sổ ±1 bước. Hai tham số đọc từ `policy/main` trong Firestore | Security and Data Model, rủi ro T6 và collection `policy/main` |
| 3 | Lưu PIN Smart OTP vào Android Keystore | PIN chỉ băm SHA-256 có salt lưu trong SharedPreferences; chưa có TOTP | Sinh khóa trong Keystore, mở bằng PIN hoặc vân tay, sinh mã TOTP theo RFC 6238; secret không bao giờ lên Firestore | Architecture mục 3 (bảng OTP) và mục 7; rủi ro T7, T10 |
| 4 | Đăng nhập sinh trắc | Nút "Đăng nhập bằng khuôn mặt" chỉ hiện thông báo placeholder | Quyết định phương thức: khuôn mặt (CameraX + ML Kit + TFLite, xem eKYC) hoặc vân tay `BiometricPrompt` làm dự phòng; gắn với thiết bị đã tin cậy | Architecture mục 5 (eKYC), UI Design (Login) |
| 5 | Nối Firebase Auth thay `MockAuthRepository` | Toàn bộ xác thực là mock (khách `0901234567`, cán bộ `officer01`, OTP cố định `123456`) | Viết `FirebaseAuthRepository` cùng interface `AuthRepository`, đổi lớp cài đặt trong `ServiceLocator`; thiết bị tin cậy lưu ở `users/{uid}/devices/{deviceId}`; khách hàng không tự đăng ký | Architecture mục 3, Security and Data Model (users, devices) |

## Ghi chú liên quan

- Quên mật khẩu hiện chỉ báo "đã gửi OTP" rồi quay về Login; chưa có màn nhập OTP và đặt mật khẩu mới (Figma chưa có).
- "Ghi nhớ đăng nhập" chỉ lưu số điện thoại để điền sẵn (đã làm); không giữ phiên, không lưu mật khẩu.
- Bàn phím màn OTP tự mở bằng `WindowInsetsController` sau 300ms; chưa kiểm chứng trên máy thật, cần test trên 3 cỡ máy.
