package com.example.mobilebanking.map.domain;

import androidx.annotation.NonNull;

/** Strategy chỉ đường đi bộ. Đồng bộ và có thể chặn mạng: chỉ gọi từ luồng nền. */
public interface RoutingService {

    @NonNull
    Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException;
}
