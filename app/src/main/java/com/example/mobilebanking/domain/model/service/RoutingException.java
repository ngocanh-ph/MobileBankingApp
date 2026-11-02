package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;

/** Dịch vụ chỉ đường không trả được đường đi (thiếu key, mất mạng, hết hạn mức, dữ liệu sai...). */
public class RoutingException extends Exception {

    public enum Reason { NOT_CONFIGURED, NETWORK, SERVICE_ERROR, BAD_RESPONSE }

    private final Reason reason;

    public RoutingException(@NonNull Reason reason, @NonNull String message) {
        super(message);
        this.reason = reason;
    }

    public RoutingException(@NonNull Reason reason, @NonNull String message, @NonNull Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    @NonNull
    public Reason getReason() {
        return reason;
    }
}
