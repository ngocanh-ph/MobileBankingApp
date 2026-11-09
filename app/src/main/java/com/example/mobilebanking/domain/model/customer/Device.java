package com.example.mobilebanking.domain.model.customer;

import androidx.annotation.NonNull;

import java.time.Instant;

/**
 * Thiết bị đã đăng nhập (Figma: Thiết bị đã đăng nhập). {@code current} là thiết bị đang cầm ("Thiết bị này").
 * {@code trusted}: còn được tin cậy; {@code smartOtpActivated}: Smart OTP đã kích hoạt trên máy đó.
 */
public final class Device {

    private final String id;
    private final String name;
    private final String location;
    private final Instant lastActiveAt;
    private final boolean current;
    private final boolean trusted;
    private final boolean smartOtpActivated;

    public Device(@NonNull String id, @NonNull String name, @NonNull String location, @NonNull Instant lastActiveAt,
                  boolean current) {
        this(id, name, location, lastActiveAt, current, true, false);
    }

    public Device(@NonNull String id, @NonNull String name, @NonNull String location, @NonNull Instant lastActiveAt,
                  boolean current, boolean trusted, boolean smartOtpActivated) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.lastActiveAt = lastActiveAt;
        this.current = current;
        this.trusted = trusted;
        this.smartOtpActivated = smartOtpActivated;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getName() {
        return name;
    }

    /** Địa điểm hiển thị; rỗng nếu không có (thiết bị thật không thu thập vị trí). */
    @NonNull
    public String getLocation() {
        return location;
    }

    @NonNull
    public Instant getLastActiveAt() {
        return lastActiveAt;
    }

    public boolean isCurrent() {
        return current;
    }

    public boolean isTrusted() {
        return trusted;
    }

    public boolean isSmartOtpActivated() {
        return smartOtpActivated;
    }
}
