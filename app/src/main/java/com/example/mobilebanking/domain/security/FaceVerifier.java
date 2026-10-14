package com.example.mobilebanking.domain.security;

import androidx.annotation.NonNull;

import java.util.List;

/**
 * Xác thực khuôn mặt cho giao dịch lớn (liveness rồi so khớp). Bản mock giả lập thành công; bản thật dùng CameraX,
 * ML Kit Face Detection và TFLite MobileFaceNet (Architecture mục 5).
 */
public interface FaceVerifier {

    /** Các thử thách liveness theo thứ tự cần thực hiện. */
    @NonNull
    List<LivenessChallenge> challenges();

    /** Kết quả cuối sau khi người dùng đã hoàn thành các thử thách. */
    boolean verify(@NonNull String userId);
}
