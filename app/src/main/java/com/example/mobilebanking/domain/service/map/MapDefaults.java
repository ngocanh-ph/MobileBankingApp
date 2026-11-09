package com.example.mobilebanking.domain.service.map;

import com.example.mobilebanking.domain.model.branch.LatLng;

/** Giá trị mặc định của bản đồ khi chưa biết vị trí người dùng. */
public final class MapDefaults {

    /** Đại học Tôn Đức Thắng (19 Nguyễn Hữu Thọ, quận 7): dùng khi từ chối quyền vị trí, tắt GPS hoặc đang ở quá xa mọi chi nhánh. */
    public static final LatLng DEFAULT_LOCATION = new LatLng(10.73201, 106.69847);

    /** Vị trí cách mọi điểm giao dịch xa hơn mức này (mét) được coi là ngoài vùng phục vụ (ví dụ emulator đặt ở Mỹ). */
    public static final double SERVICE_RADIUS_METERS = 100_000;

    private MapDefaults() {
    }
}
