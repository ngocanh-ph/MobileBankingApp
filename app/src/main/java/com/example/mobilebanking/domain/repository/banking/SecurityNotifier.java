package com.example.mobilebanking.domain.repository.banking;

import androidx.annotation.NonNull;

/** Gửi thông báo SECURITY_ALERT cho một khách (đăng nhập thiết bị mới, đổi số điện thoại, khóa và mở khóa). */
public interface SecurityNotifier {

    /** Gửi cảnh báo; lỗi mạng bị bỏ qua (không được làm hỏng luồng chính). */
    void alert(@NonNull String userId, @NonNull String title, @NonNull String body);

    SecurityNotifier NONE = (userId, title, body) -> {
    };
}
