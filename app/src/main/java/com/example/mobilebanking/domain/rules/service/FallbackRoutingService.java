package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import androidx.annotation.NonNull;

/** Thử dịch vụ chính; mọi lỗi (không key, offline, hết hạn mức...) thì dùng ước tính đường thẳng. */
public class FallbackRoutingService implements RoutingService {

    private final RoutingService primary;
    private final RoutingService fallback;

    public FallbackRoutingService(@NonNull RoutingService primary, @NonNull RoutingService fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @NonNull
    @Override
    public Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException {
        try {
            return primary.route(from, to);
        } catch (RoutingException | RuntimeException e) {
            return fallback.route(from, to);
        }
    }
}
