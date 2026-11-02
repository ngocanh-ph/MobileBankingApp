package com.example.mobilebanking.data.service;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.banking.Receipt;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.model.service.UtilityRequest;
import com.example.mobilebanking.domain.model.service.ProviderException;
import com.example.mobilebanking.domain.model.service.TopupOptions;
import com.example.mobilebanking.domain.repository.service.UtilityProvider;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Nhà cung cấp nạp điện thoại mock (topupProviders, Security and Data Model B6): ba nhà mạng và sáu mệnh giá theo Figma.
 * Số tiền phải trả = mệnh giá trừ chiết khấu (hiện 0 ₫). Số điện thoại phải 10 số bắt đầu bằng 0.
 */
public class MockTopupProvider implements UtilityProvider, TopupOptions {

    public static final String VIETTEL = "VIETTEL";
    public static final String VINAPHONE = "VINAPHONE";
    public static final String MOBIFONE = "MOBIFONE";

    private static final List<String> CARRIERS = Collections.unmodifiableList(Arrays.asList(VIETTEL, VINAPHONE, MOBIFONE));
    private static final List<Long> DENOMINATIONS = Collections.unmodifiableList(
            Arrays.asList(10_000L, 20_000L, 50_000L, 100_000L, 200_000L, 500_000L));
    private static final Pattern PHONE = Pattern.compile("0\\d{9}");

    /** Nhà mạng hỗ trợ theo thứ tự hiển thị. */
    @NonNull
    @Override
    public List<String> carriers() {
        return CARRIERS;
    }

    /** Mệnh giá hỗ trợ (VND) theo thứ tự hiển thị. */
    @NonNull
    @Override
    public List<Long> denominations() {
        return DENOMINATIONS;
    }

    /** Chiết khấu cho mệnh giá này (VND); hiện luôn 0 theo Figma. */
    @Override
    public long discountFor(long denomination) {
        return 0;
    }

    @Override
    public boolean supports(@NonNull ServiceType type) {
        return type == ServiceType.PHONE_TOPUP;
    }

    @NonNull
    @Override
    public Quote lookup(@NonNull UtilityRequest request) {
        String carrier = request.param(UtilityRequest.CARRIER);
        String phone = request.param(UtilityRequest.PHONE) == null ? ""
                : request.param(UtilityRequest.PHONE).replaceAll("\\s+", "");
        long denomination = request.longParam(UtilityRequest.DENOMINATION, -1);
        if (request.getServiceType() != ServiceType.PHONE_TOPUP || carrier == null || !CARRIERS.contains(carrier)
                || !PHONE.matcher(phone).matches() || !DENOMINATIONS.contains(denomination)) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        long discount = discountFor(denomination);
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put(UtilityRequest.CARRIER, carrier);
        payload.put(UtilityRequest.PHONE, phone);
        payload.put(UtilityRequest.DENOMINATION, Long.toString(denomination));
        payload.put("discount", Long.toString(discount));
        payload.put(Quote.DESCRIPTION, "Nạp tiền " + displayName(carrier) + " " + phone);
        return new Quote(ServiceType.PHONE_TOPUP, carrier, "Nạp tiền " + displayName(carrier), phone,
                Math.subtractExact(denomination, discount), payload);
    }

    @NonNull
    @Override
    public Receipt fulfill(@NonNull Order order) {
        String carrier = order.getPayload().get(UtilityRequest.CARRIER);
        if (carrier == null || !CARRIERS.contains(carrier)) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        return new Receipt(null, Collections.<String, String>emptyMap());
    }

    /** "VIETTEL" thành "Viettel". */
    @NonNull
    public static String displayName(@NonNull String carrier) {
        return carrier.substring(0, 1) + carrier.substring(1).toLowerCase(java.util.Locale.ROOT);
    }
}
