package com.example.mobilebanking.domain.map;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.LatLng;

/** Strategy chỉ đường đi bộ. Đồng bộ và có thể chặn mạng: chỉ gọi từ luồng nền. */
public interface RoutingService {

    @NonNull
    Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException;
}
