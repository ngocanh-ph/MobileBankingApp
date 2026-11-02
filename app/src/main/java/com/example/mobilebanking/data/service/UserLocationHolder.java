package com.example.mobilebanking.data.service;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.service.LatLng;

/** Vị trí gần nhất đã biết của người dùng, chỉ giữ trong bộ nhớ (không lưu, không gửi đi đâu). Màn bản đồ ghi, chatbot đọc. */
public class UserLocationHolder {

    private volatile LatLng location;

    @Nullable
    public LatLng get() {
        return location;
    }

    public void set(@NonNull LatLng value) {
        location = value;
    }
}
