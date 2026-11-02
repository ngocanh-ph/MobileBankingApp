package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.LatLng;

/** Giá trị mặc định của bản đồ khi chưa biết vị trí người dùng. */
public final class MapDefaults {

    /** Gần Đại học Tôn Đức Thắng, quận 7: dùng khi từ chối quyền vị trí, tắt GPS hoặc đang ở quá xa mọi chi nhánh. */
    public static final LatLng DEFAULT_LOCATION = new LatLng(10.7329, 106.6997);

    /** Vị trí cách mọi điểm giao dịch xa hơn mức này (mét) được coi là ngoài vùng phục vụ (ví dụ emulator đặt ở Mỹ). */
    public static final double SERVICE_RADIUS_METERS = 100_000;

    private MapDefaults() {
    }
}
