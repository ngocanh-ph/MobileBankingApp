package com.example.mobilebanking.domain.repository.service;

import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import androidx.annotation.NonNull;

/** Strategy chỉ đường đi bộ. Đồng bộ và có thể chặn mạng: chỉ gọi từ luồng nền. */
public interface RoutingService {

    @NonNull
    Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException;
}
