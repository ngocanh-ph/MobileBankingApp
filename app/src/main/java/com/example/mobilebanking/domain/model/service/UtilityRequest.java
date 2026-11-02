package com.example.mobilebanking.domain.model.service;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Yêu cầu tra cứu hoặc mua một dịch vụ tiện ích. {@code params} tùy loại: hóa đơn có {@code customerCode}; nạp điện
 * thoại có {@code carrier}, {@code phone}, {@code denomination}; vé và hàng có {@code itemId}, {@code qty}.
 * Số tiền không nằm trong yêu cầu: nhà cung cấp tự tính khi tra cứu để client không tự đặt giá.
 */
public final class UtilityRequest {

    public static final String CUSTOMER_CODE = "customerCode";
    public static final String PLATFORM = "platform";
    public static final String ORDER_CODE = "orderCode";
    public static final String CARRIER = "carrier";
    public static final String PHONE = "phone";
    public static final String DENOMINATION = "denomination";
    public static final String ITEM_ID = "itemId";
    public static final String QTY = "qty";
    /** Danh sách ghế chọn, ngăn cách bằng dấu phẩy: "E5,E6". */
    public static final String SEATS = "seats";
    /** Vé khứ hồi: mã chuyến bay chiều về (mục danh mục FLIGHT ngược tuyến chuyến đi). */
    public static final String RETURN_ITEM_ID = "returnItemId";
    /** Khách sạn: số phòng, số đêm và ngày nhận phòng (yyyy-MM-dd). */
    public static final String ROOMS = "rooms";
    public static final String NIGHTS = "nights";
    public static final String CHECK_IN = "checkIn";

    private final ServiceType serviceType;
    private final Map<String, String> params;

    public UtilityRequest(@NonNull ServiceType serviceType, @NonNull Map<String, String> params) {
        this.serviceType = serviceType;
        this.params = Collections.unmodifiableMap(new LinkedHashMap<>(params));
    }

    @NonNull
    public ServiceType getServiceType() {
        return serviceType;
    }

    @NonNull
    public Map<String, String> getParams() {
        return params;
    }

    @Nullable
    public String param(@NonNull String key) {
        return params.get(key);
    }

    /** Tham số số nguyên; {@code fallback} khi thiếu hoặc không phải số. */
    public long longParam(@NonNull String key, long fallback) {
        String value = params.get(key);
        if (value == null) {
            return fallback;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
