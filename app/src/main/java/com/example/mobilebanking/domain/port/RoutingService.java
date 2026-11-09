package com.example.mobilebanking.domain.port;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.branch.Route;

/** Strategy chỉ đường đi bộ. Đồng bộ và có thể chặn mạng: chỉ gọi từ luồng nền. */
public interface RoutingService {

    @NonNull
    Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException;
}
