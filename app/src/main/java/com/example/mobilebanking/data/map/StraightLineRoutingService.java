package com.example.mobilebanking.data.map;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.branch.Route;
import com.example.mobilebanking.domain.port.RoutingService;
import com.example.mobilebanking.domain.service.map.BranchFinder;

import java.util.Arrays;
import java.util.Collections;

/** Dự phòng không cần mạng: đường thẳng, khoảng cách nhân 1,3 (đường thật quanh co), đi bộ 5 km/h. */
public class StraightLineRoutingService implements RoutingService {

    public static final double DETOUR_FACTOR = 1.3;
    public static final double WALKING_SPEED_KMH = 5.0;

    @NonNull
    @Override
    public Route route(@NonNull LatLng from, @NonNull LatLng to) {
        double meters = BranchFinder.distanceMeters(from, to) * DETOUR_FACTOR;
        double seconds = meters / (WALKING_SPEED_KMH * 1000.0 / 3600.0);
        return new Route(Arrays.asList(from, to), meters, seconds, Collections.<Route.Step>emptyList(), true);
    }
}
