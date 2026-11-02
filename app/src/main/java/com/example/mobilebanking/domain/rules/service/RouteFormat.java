package com.example.mobilebanking.domain.rules.service;

import androidx.annotation.NonNull;

/** Định dạng khoảng cách và thời gian kiểu Việt Nam: "450 m", "1,2 km", "6 phút", "1 giờ 5 phút". */
public final class RouteFormat {

    private RouteFormat() {
    }

    @NonNull
    public static String distance(double meters) {
        if (meters < 1000) {
            // Làm tròn tới 10 m cho gọn như thiết kế (450 m), tối thiểu 10 m
            long rounded = Math.max(10, Math.round(meters / 10.0) * 10);
            return rounded >= 1000 ? "1 km" : rounded + " m";
        }
        long tenths = Math.round(meters / 100.0);
        long whole = tenths / 10;
        long frac = tenths % 10;
        return frac == 0 ? whole + " km" : whole + "," + frac + " km";
    }

    /** Làm tròn lên theo phút, tối thiểu 1 phút. */
    @NonNull
    public static String duration(double seconds) {
        long minutes = Math.max(1, (long) Math.ceil(seconds / 60.0));
        if (minutes < 60) {
            return minutes + " phút";
        }
        long hours = minutes / 60;
        long rest = minutes % 60;
        return rest == 0 ? hours + " giờ" : hours + " giờ " + rest + " phút";
    }
}
