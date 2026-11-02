package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;

import java.time.LocalTime;

/**
 * Chi nhánh hoặc cây ATM (Security and Data Model, B6: branches). openHours dạng "08:00-17:00" ("24:00" là hết ngày);
 * giờ mở cửa chưa tính ngày nghỉ (xem docs/BACKLOG.md).
 */
public final class Branch {

    public enum Type { BRANCH, ATM }

    private final String id;
    private final Type type;
    private final String name;
    private final String address;
    private final double latitude;
    private final double longitude;
    private final String openHours;
    private final String phone;
    private final LocalTime opensAt;
    private final LocalTime closesAt;

    public Branch(@NonNull String id, @NonNull Type type, @NonNull String name, @NonNull String address,
                  double latitude, double longitude, @NonNull String openHours, @NonNull String phone) {
        this.id = id;
        this.type = type;
        this.name = name;
        this.address = address;
        this.latitude = latitude;
        this.longitude = longitude;
        this.openHours = openHours;
        this.phone = phone;
        String[] parts = openHours.split("-");
        if (parts.length != 2) {
            throw new IllegalArgumentException("openHours phải có dạng HH:mm-HH:mm: " + openHours);
        }
        this.opensAt = parseTime(parts[0]);
        this.closesAt = parseTime(parts[1]);
    }

    private static LocalTime parseTime(@NonNull String text) {
        String trimmed = text.trim();
        return "24:00".equals(trimmed) ? LocalTime.MAX : LocalTime.parse(trimmed);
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
    public String getName() {
        return name;
    }

    @NonNull
    public String getAddress() {
        return address;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    @NonNull
    public LatLng getLocation() {
        return new LatLng(latitude, longitude);
    }

    @NonNull
    public String getOpenHours() {
        return openHours;
    }

    @NonNull
    public String getPhone() {
        return phone;
    }

    @NonNull
    public LocalTime getOpensAt() {
        return opensAt;
    }

    @NonNull
    public LocalTime getClosesAt() {
        return closesAt;
    }

    /** Đang mở cửa tại giờ {@code time} (tính cả giờ mở, không tính giờ đóng). */
    public boolean isOpenAt(@NonNull LocalTime time) {
        return !time.isBefore(opensAt) && time.isBefore(closesAt);
    }

    public boolean isAtm() {
        return type == Type.ATM;
    }
}
