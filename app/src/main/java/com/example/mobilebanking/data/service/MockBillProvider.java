package com.example.mobilebanking.data.service;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.model.service.Quote;
import com.example.mobilebanking.domain.model.banking.Receipt;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.model.service.UtilityRequest;
import com.example.mobilebanking.domain.model.service.ProviderException;
import com.example.mobilebanking.domain.repository.service.UtilityProvider;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Nhà cung cấp hóa đơn điện và nước mock (mockBills, Security and Data Model B6): tra mã khách hàng ra tên khách, kỳ
 * cước, hạn thanh toán và số tiền; mã lạ báo không tìm thấy. Hóa đơn đã fulfill được đánh dấu đã thanh toán nên tra
 * lại báo {@code ALREADY_PAID}. Dữ liệu khớp Figma: PE0123456789 là Phạm Ngọc Anh, kỳ 09/2026, 842.000 ₫.
 */
public class MockBillProvider implements UtilityProvider {

    public static final String ELECTRIC_PROVIDER = "EVN";
    public static final String WATER_PROVIDER = "SAWACO";
    public static final String ELECTRIC_NAME = "Điện lực TP.HCM (EVN)";
    public static final String WATER_NAME = "Cấp nước Sài Gòn (SAWACO)";

    public static final String CODE_ELECTRIC_ANH = "PE0123456789";
    public static final String CODE_WATER_ANH = "WA0123456789";

    private static final Pattern CODE_FORMAT = Pattern.compile("[A-Z0-9]{8,14}");

    private static final class Bill {
        final ServiceType type;
        final String customerName;
        final String period;
        final LocalDate dueDate;
        final long amount;

        Bill(ServiceType type, String customerName, String period, LocalDate dueDate, long amount) {
            this.type = type;
            this.customerName = customerName;
            this.period = period;
            this.dueDate = dueDate;
            this.amount = amount;
        }
    }

    private final Map<String, Bill> bills = new HashMap<>();
    private final Set<String> paid = new HashSet<>();

    public MockBillProvider() {
        bills.put(CODE_ELECTRIC_ANH, new Bill(ServiceType.ELECTRICITY, "Phạm Ngọc Anh", "09/2026",
                LocalDate.of(2026, 10, 20), 842_000L));
        bills.put("PE0987654321", new Bill(ServiceType.ELECTRICITY, "Trần Minh Khoa", "09/2026",
                LocalDate.of(2026, 10, 20), 1_260_500L));
        bills.put("PE0555000111", new Bill(ServiceType.ELECTRICITY, "Đỗ Thị Mai", "09/2026",
                LocalDate.of(2026, 10, 20), 478_300L));
        bills.put(CODE_WATER_ANH, new Bill(ServiceType.WATER, "Phạm Ngọc Anh", "09/2026",
                LocalDate.of(2026, 10, 25), 215_000L));
        bills.put("WA0777888999", new Bill(ServiceType.WATER, "Võ Quốc Bảo", "09/2026",
                LocalDate.of(2026, 10, 25), 138_600L));
    }

    @Override
    public boolean supports(@NonNull ServiceType type) {
        return type.isBill();
    }

    /** "pe 0123 456 789" thành "PE0123456789". */
    @NonNull
    public static String normalizeCode(String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "").toUpperCase(java.util.Locale.ROOT);
    }

    @NonNull
    @Override
    public synchronized Quote lookup(@NonNull UtilityRequest request) {
        String code = normalizeCode(request.param(UtilityRequest.CUSTOMER_CODE));
        if (!request.getServiceType().isBill() || !CODE_FORMAT.matcher(code).matches()) {
            throw new ProviderException(ProviderException.Reason.INVALID_REQUEST);
        }
        Bill bill = bills.get(code);
        if (bill == null || bill.type != request.getServiceType()) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        if (paid.contains(code)) {
            throw new ProviderException(ProviderException.Reason.ALREADY_PAID);
        }
        boolean electric = bill.type == ServiceType.ELECTRICITY;
        String providerId = electric ? ELECTRIC_PROVIDER : WATER_PROVIDER;
        Map<String, String> payload = new LinkedHashMap<>();
        payload.put(UtilityRequest.CUSTOMER_CODE, code);
        payload.put("customerName", bill.customerName);
        payload.put("period", bill.period);
        payload.put("dueDate", bill.dueDate.toString());
        payload.put(Quote.DESCRIPTION, (electric ? "Tiền điện " : "Tiền nước ") + providerId);
        return new Quote(bill.type, providerId, electric ? ELECTRIC_NAME : WATER_NAME, code, bill.amount, payload);
    }

    @NonNull
    @Override
    public synchronized Receipt fulfill(@NonNull Order order) {
        String code = normalizeCode(order.getPayload().get(UtilityRequest.CUSTOMER_CODE));
        Bill bill = bills.get(code);
        if (bill == null) {
            throw new ProviderException(ProviderException.Reason.NOT_FOUND);
        }
        if (!paid.add(code)) {
            throw new ProviderException(ProviderException.Reason.ALREADY_PAID);
        }
        return new Receipt(null, Collections.<String, String>emptyMap());
    }
}
