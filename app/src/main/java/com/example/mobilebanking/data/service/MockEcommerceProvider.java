package com.example.mobilebanking.data.service;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.banking.Receipt;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.model.service.UtilityRequest;
import com.example.mobilebanking.domain.model.service.ProviderException;
import com.example.mobilebanking.domain.repository.service.UtilityProvider;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Sàn thương mại điện tử mock (Shopee, Lazada, Tiki): tra đơn hàng theo mã đơn rồi thanh toán, như hóa đơn điện nước.
 * Số tiền cố định trong dữ liệu mẫu; mỗi mã đơn chỉ thanh toán được một lần.
 */
public class MockEcommerceProvider implements UtilityProvider {

    public static final String SHOPEE = "SHOPEE";
    public static final String LAZADA = "LAZADA";
    public static final String TIKI = "TIKI";

    public static final String CODE_SHOPEE_ABC = "SPX2610278841";

    private static final class Order0 {
        final String platform;
        final String seller;
        final long amount;

        Order0(String platform, String seller, long amount) {
            this.platform = platform;
            this.seller = seller;
            this.amount = amount;
        }
    }

    private final Map<String, Order0> orders = new HashMap<>();
    private final Set<String> paid = new HashSet<>();

    public MockEcommerceProvider() {
        orders.put(CODE_SHOPEE_ABC, new Order0(SHOPEE, "ABC Store", 590_000L));
        orders.put("SPX2610270002", new Order0(SHOPEE, "Fashion House", 349_000L));
        orders.put("LZD8800123456", new Order0(LAZADA, "Gia Dụng Xanh", 1_250_000L));
        orders.put("LZD8800654321", new Order0(LAZADA, "Tech Zone", 2_490_000L));
        orders.put("TKI7700112233", new Order0(TIKI, "Nhà Sách Phương Nam", 215_000L));
        orders.put("TKI7700445566", new Order0(TIKI, "Tiki Trading", 830_000L));
    }

    @Override
    public boolean supports(@NonNull ServiceType type) {
        return type.isOrder();
    }

    @NonNull
    public static String platformName(@NonNull String platform) {
        switch (platform) {
            case LAZADA:
                return "Lazada";
            case TIKI:
                return "Tiki";
            default:
                return "Shopee";
        }
    }

    @NonNull
    public static String normalizeCode(String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    @NonNull
    @Override
    public synchronized Quote lookup(@NonNull UtilityRequest request) {
        String code = normalizeCode(request.param(UtilityRequest.ORDER_CODE));
        String platform = request.param(UtilityRequest.PLATFORM);
        if (!request.getServiceType().isOrder() || code.length() < 8 || platform == null) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        Order0 order = orders.get(code);
        if (order == null || !order.platform.equals(platform)) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        if (paid.contains(code)) {
            throw new ProviderException(ProviderException.Reason.ALREADY_PAID);
        }
        String name = platformName(order.platform);
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put(UtilityRequest.ORDER_CODE, code);
        payload.put(UtilityRequest.PLATFORM, order.platform);
        payload.put("platformName", name);
        payload.put("seller", order.seller);
        payload.put(Quote.DESCRIPTION, "Đơn hàng " + name + " " + code);
        return new Quote(ServiceType.ECOMMERCE, order.platform, name, code, order.amount, payload);
    }

    @NonNull
    @Override
    public synchronized Receipt fulfill(@NonNull Order order) {
        String code = normalizeCode(order.getPayload().get(UtilityRequest.ORDER_CODE));
        if (!orders.containsKey(code)) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        if (!paid.add(code)) {
            throw new ProviderException(ProviderException.Reason.ALREADY_PAID);
        }
        return new Receipt(null, Collections.<String, String>emptyMap());
    }
}
