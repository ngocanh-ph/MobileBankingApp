package com.example.mobilebanking.domain.model.banking;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

/** Thông báo của người dùng (users/{uid}/notifications). Bất biến; đánh dấu đã đọc tạo bản mới. */
public final class Notification {

    /** Các loại theo tài liệu dữ liệu. */
    public enum Type {
        TRANSFER_RECEIVED, TRANSFER_SENT, ACCOUNT_LOCKED, RATE_CHANGED, LOAN_DUE_SOON,
        LOAN_OVERDUE, KYC_ENROLLED, SECURITY_ALERT, SAVING_MATURED,
        /** Thanh toán tiện ích (hóa đơn, nạp điện thoại, mua vé/hàng). */
        PAYMENT_SENT,
        /** Tiền vào từ nạp ban đầu, giải ngân hoặc cổng thanh toán (không phải chuyển khoản). */
        DEPOSIT_RECEIVED
    }

    private final String id;
    private final Type type;
    private final String title;
    private final String body;
    private final Instant createdAt;
    private final boolean read;
    private final String deepLink;

    public Notification(@NonNull String id, @NonNull Type type, @NonNull String title, @NonNull String body,
                        @NonNull Instant createdAt, boolean read, @Nullable String deepLink) {
        this.id = id;
        this.type = type;
        this.title = title;
        this.body = body;
        this.createdAt = createdAt;
        this.read = read;
        this.deepLink = deepLink;
    }

    @NonNull
    public Notification asRead() {
        return read ? this : new Notification(id, type, title, body, createdAt, true, deepLink);
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public Type getType() {
        return type;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public String getBody() {
        return body;
    }

    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isRead() {
        return read;
    }

    /** Đích điều hướng trong app khi bấm vào thông báo; null nếu không có. */
    @Nullable
    public String getDeepLink() {
        return deepLink;
    }
}
