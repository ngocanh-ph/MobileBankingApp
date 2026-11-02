package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.Branch;
import com.example.mobilebanking.domain.model.service.LatLng;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Tìm chi nhánh gần nhất bằng khoảng cách haversine (đường chim bay). Thuần Java. */
public final class BranchFinder {

    private static final double EARTH_RADIUS_METERS = 6_371_008.8;

    private BranchFinder() {
    }

    /** Khoảng cách trên mặt cầu giữa hai tọa độ, đơn vị mét. */
    public static double distanceMeters(@NonNull LatLng a, @NonNull LatLng b) {
        double lat1 = Math.toRadians(a.getLatitude());
        double lat2 = Math.toRadians(b.getLatitude());
        double dLat = lat2 - lat1;
        double dLon = Math.toRadians(b.getLongitude() - a.getLongitude());
        double h = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(lat1) * Math.cos(lat2) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.min(1.0, Math.sqrt(h)));
    }

    /** Mọi chi nhánh, gần nhất trước. */
    @NonNull
    public static List<BranchDistance> sortByDistance(@NonNull List<Branch> branches, @NonNull LatLng from) {
        List<BranchDistance> result = new ArrayList<>(branches.size());
        for (Branch branch : branches) {
            result.add(new BranchDistance(branch, distanceMeters(from, branch.getLocation())));
        }
        result.sort(Comparator.comparingDouble(BranchDistance::getMeters));
        return result;
    }

    /** Điểm gần nhất, null nếu danh sách rỗng. */
    @Nullable
    public static BranchDistance nearest(@NonNull List<Branch> branches, @NonNull LatLng from) {
        List<BranchDistance> sorted = sortByDistance(branches, from);
        return sorted.isEmpty() ? null : sorted.get(0);
    }
}
