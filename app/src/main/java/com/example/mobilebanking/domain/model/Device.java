package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;

import java.time.Instant;

/** Thiết bị đã đăng nhập (Figma: Thiết bị đã đăng nhập). {@code current} là thiết bị đang cầm ("Thiết bị này"). */
public final class Device {

    private final String id;
    private final String name;
    private final String location;
    private final Instant lastActiveAt;
    private final boolean current;

    public Device(@NonNull String id, @NonNull String name, @NonNull String location, @NonNull Instant lastActiveAt,
                  boolean current) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.lastActiveAt = lastActiveAt;
        this.current = current;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getName() {
        return name;
    }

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
}
