package com.example.mobilebanking.domain.model.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Biên nhận nhà cung cấp trả khi fulfill: mã vé hoặc mã đơn (nếu có) và chi tiết bổ sung (ghế, mã đặt phòng...). */
public final class Receipt {

    private final String code;
    private final Map<String, String> details;

    public Receipt(@Nullable String code, @NonNull Map<String, String> details) {
        this.code = code;
        this.details = Collections.unmodifiableMap(new LinkedHashMap<>(details));
    }

    /** Mã vé hoặc mã đơn, null với hóa đơn và nạp điện thoại. */
    @Nullable
    public String getCode() {
        return code;
    }

    @NonNull
    public Map<String, String> getDetails() {
        return details;
    }
}
