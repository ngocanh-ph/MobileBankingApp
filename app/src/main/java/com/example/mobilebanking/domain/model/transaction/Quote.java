package com.example.mobilebanking.domain.model.transaction;

import androidx.annotation.NonNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.example.mobilebanking.domain.model.utility.ServiceType;

/**
 * Kết quả tra cứu của nhà cung cấp: dịch vụ, tên và mô tả để hiển thị, số tiền phải trả (VND, long) và {@code payload}
 * chi tiết sẽ lưu vào đơn. Bất biến.
 */
public final class Quote {

    /** Khóa payload: nội dung ghi vào lịch sử giao dịch ("Tiền điện EVN"). */
    public static final String DESCRIPTION = "description";

    private final ServiceType serviceType;
    private final String providerId;
    private final String title;
    private final String subtitle;
    private final long amount;
    private final Map<String, String> payload;

    public Quote(@NonNull ServiceType serviceType, @NonNull String providerId, @NonNull String title,
                 @NonNull String subtitle, long amount, @NonNull Map<String, String> payload) {
        this.serviceType = serviceType;
        this.providerId = providerId;
        this.title = title;
        this.subtitle = subtitle;
        this.amount = amount;
        this.payload = Collections.unmodifiableMap(new LinkedHashMap<>(payload));
    }

    @NonNull
    public ServiceType getServiceType() {
        return serviceType;
    }

    @NonNull
    public String getProviderId() {
        return providerId;
    }

    @NonNull
    public String getTitle() {
        return title;
    }

    @NonNull
    public String getSubtitle() {
        return subtitle;
    }

    public long getAmount() {
        return amount;
    }

    @NonNull
    public Map<String, String> getPayload() {
        return payload;
    }
}
