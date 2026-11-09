package com.example.mobilebanking.domain.model.utility;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import com.example.mobilebanking.domain.model.transaction.Receipt;

/**
 * Đơn tiện ích (orders/{orderId}, Security and Data Model B5). Bất biến. {@code payload} chứa chi tiết theo loại
 * (mã khách hàng, kỳ cước, mã mặt hàng, số lượng, ghế...). {@code ticketCode} là mã vé hoặc mã đơn do nhà cung cấp
 * sinh khi fulfill; null với hóa đơn và nạp điện thoại.
 */
public final class Order {

    private final String id;
    private final ServiceType serviceType;
    private final String providerId;
    private final String ownerUid;
    private final Map<String, String> payload;
    private final long amount;
    private final String txnId;
    private final OrderStatus status;
    private final String ticketCode;
    private final Instant createdAt;

    public Order(@NonNull String id, @NonNull ServiceType serviceType, @NonNull String providerId,
                 @NonNull String ownerUid, @NonNull Map<String, String> payload, long amount, @NonNull String txnId,
                 @NonNull OrderStatus status, @Nullable String ticketCode, @NonNull Instant createdAt) {
        this.id = id;
        this.serviceType = serviceType;
        this.providerId = providerId;
        this.ownerUid = ownerUid;
        this.payload = Collections.unmodifiableMap(new LinkedHashMap<>(payload));
        this.amount = amount;
        this.txnId = txnId;
        this.status = status;
        this.ticketCode = ticketCode;
        this.createdAt = createdAt;
    }

    @NonNull
    public String getId() {
        return id;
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
    public String getOwnerUid() {
        return ownerUid;
    }

    @NonNull
    public Map<String, String> getPayload() {
        return payload;
    }

    public long getAmount() {
        return amount;
    }

    /** Id giao dịch thanh toán đơn này, cũng là khóa idempotency. */
    @NonNull
    public String getTxnId() {
        return txnId;
    }

    @NonNull
    public OrderStatus getStatus() {
        return status;
    }

    @Nullable
    public String getTicketCode() {
        return ticketCode;
    }

    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Đơn sau khi nhà cung cấp xác nhận: SUCCESS, kèm mã vé/mã đơn và chi tiết bổ sung của biên nhận. */
    @NonNull
    public Order completed(@NonNull Receipt receipt) {
        Map<String, String> merged = new LinkedHashMap<>(payload);
        merged.putAll(receipt.getDetails());
        return new Order(id, serviceType, providerId, ownerUid, merged, amount, txnId, OrderStatus.SUCCESS,
                receipt.getCode(), createdAt);
    }
}
