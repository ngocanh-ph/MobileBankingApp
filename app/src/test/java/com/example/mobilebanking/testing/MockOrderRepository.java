package com.example.mobilebanking.testing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.repository.service.OrderRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Đơn tiện ích mock giữ trong bộ nhớ (thuần Java, test được bằng JUnit). */
public class MockOrderRepository implements OrderRepository {

    private final List<Order> orders = new ArrayList<>();

    @Override
    public synchronized void save(@NonNull Order order) {
        for (int i = 0; i < orders.size(); i++) {
            if (orders.get(i).getId().equals(order.getId())) {
                orders.set(i, order);
                return;
            }
        }
        orders.add(order);
    }

    @Nullable
    @Override
    public synchronized Order findByTxnId(@NonNull String txnId) {
        for (Order order : orders) {
            if (order.getTxnId().equals(txnId)) {
                return order;
            }
        }
        return null;
    }

    @Nullable
    @Override
    public synchronized Order findById(@NonNull String orderId) {
        for (Order order : orders) {
            if (order.getId().equals(orderId)) {
                return order;
            }
        }
        return null;
    }

    @NonNull
    @Override
    public synchronized List<Order> findByOwner(@NonNull String ownerUid) {
        List<Order> result = new ArrayList<>();
        for (Order order : orders) {
            if (order.getOwnerUid().equals(ownerUid)) {
                result.add(order);
            }
        }
        Collections.sort(result, Comparator.comparing(Order::getCreatedAt).reversed());
        return result;
    }
}
