package com.example.mobilebanking.domain.model.service;

/** Tọa độ (độ, WGS84). Thuần Java để domain không phụ thuộc thư viện bản đồ. */
public final class LatLng {

    private final double latitude;
    private final double longitude;

    public LatLng(double latitude, double longitude) {
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public double getLatitude() {
        return latitude;
    }

    public double getLongitude() {
        return longitude;
    }
}
