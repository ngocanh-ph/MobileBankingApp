package com.example.mobilebanking.domain.repository.service;

import com.example.mobilebanking.domain.model.service.Order;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/** Đơn tiện ích (orders). Đồng bộ, gọi trong khối nguyên tử cùng giao dịch thanh toán. */
public interface OrderRepository {

    void save(@NonNull Order order);

    /** Đơn của một giao dịch; dùng để gửi lại cùng txnId trả đúng đơn cũ. */
    @Nullable
    Order findByTxnId(@NonNull String txnId);

    @Nullable
    Order findById(@NonNull String orderId);

    /** Đơn của một chủ sở hữu, mới nhất trước. */
    @NonNull
    List<Order> findByOwner(@NonNull String ownerUid);
}
