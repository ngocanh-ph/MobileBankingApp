package com.example.mobilebanking.domain.repository.identity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Hộp khóa bọc dữ liệu nhạy cảm (secret TOTP, bộ đếm sai) trên thiết bị. Bản thật là Android Keystore (AES-GCM, khóa
 * không rời khỏi chip bảo mật, không bao giờ lên Firestore hay log); bản test là hàm đảo byte đơn giản.
 */
public interface SecretVault {

    /** Mã hóa; kết quả tự chứa IV và thẻ xác thực. */
    @NonNull
    byte[] seal(@NonNull byte[] plain);

    /** Giải mã; null nếu dữ liệu bị sửa, hỏng hoặc khóa không còn (ví dụ gỡ cài đặt, đổi khóa). */
    @Nullable
    byte[] open(@NonNull byte[] sealed);
}
