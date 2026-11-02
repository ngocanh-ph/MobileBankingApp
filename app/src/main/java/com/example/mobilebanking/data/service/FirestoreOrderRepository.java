package com.example.mobilebanking.data.service;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.banking.FirestoreTransferLedger;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.service.Order;
import com.example.mobilebanking.domain.model.service.OrderStatus;
import com.example.mobilebanking.domain.model.service.ServiceType;
import com.example.mobilebanking.domain.repository.service.OrderRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Đơn tiện ích ở orders/{orderId} (B5). Ghi và đọc theo id đi qua sổ cái nên đơn được lưu CÙNG giao dịch với khoản trừ
 * tiền (một khối nguyên tử): có tiền bị trừ thì có đơn, và ngược lại. Id đơn là "ord-" + txnId nên gửi lại cùng txnId
 * tìm lại đúng đơn cũ.
 */
public class FirestoreOrderRepository implements OrderRepository {

    private static final String TAG = "FirestoreOrders";
    static final String COLLECTION = "orders";

    private final FirestoreTransferLedger ledger;
    private final FirebaseFirestore db;

    public FirestoreOrderRepository(@NonNull FirestoreTransferLedger ledger, @NonNull FirebaseFirestore db) {
        this.ledger = ledger;
        this.db = db;
    }

    @Override
    public void save(@NonNull Order order) {
        ledger.writeDocument(COLLECTION + "/" + order.getId(), toDoc(order));
    }

    @Nullable
    @Override
    public Order findByTxnId(@NonNull String txnId) {
        Order order = findById("ord-" + txnId);
        return order != null && order.getTxnId().equals(txnId) ? order : null;
    }

    @Nullable
    @Override
    public Order findById(@NonNull String orderId) {
        Map<String, Object> doc = ledger.readDocument(COLLECTION + "/" + orderId);
        return doc == null ? null : fromDoc(orderId, doc);
    }

    @NonNull
    @Override
    public List<Order> findByOwner(@NonNull String ownerUid) {
        List<Order> result = new ArrayList<>();
        try {
            QuerySnapshot snapshot = FirebaseEnv.await(db.collection(COLLECTION).whereEqualTo("ownerUid", ownerUid).get());
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                Order order = doc.getData() == null ? null : fromDoc(doc.getId(), doc.getData());
                if (order != null) {
                    result.add(order);
                }
            }
        } catch (FirebaseDataException e) {
            Log.w(TAG, "Không đọc được đơn của khách", e);
        }
        Collections.sort(result, (a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        return result;
    }

    @NonNull
    public static Map<String, Object> toDoc(@NonNull Order order) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("serviceType", order.getServiceType().name());
        doc.put("providerId", order.getProviderId());
        doc.put("ownerUid", order.getOwnerUid());
        doc.put("payload", new LinkedHashMap<>(order.getPayload()));
        doc.put("amount", order.getAmount());
        doc.put("txnId", order.getTxnId());
        doc.put("status", order.getStatus().name());
        doc.put("ticketCode", order.getTicketCode());
        doc.put("createdAt", FirestoreMappers.timestamp(order.getCreatedAt()));
        return doc;
    }

    @Nullable
    static Order fromDoc(@NonNull String id, @NonNull Map<String, Object> doc) {
        ServiceType type;
        OrderStatus status;
        try {
            type = ServiceType.valueOf(FirestoreMappers.str(doc, "serviceType"));
            status = OrderStatus.valueOf(FirestoreMappers.str(doc, "status"));
        } catch (IllegalArgumentException e) {
            return null;
        }
        Instant createdAt = FirestoreMappers.instant(doc.get("createdAt"));
        if (createdAt == null) {
            return null;
        }
        Map<String, String> payload = new LinkedHashMap<>();
        Object raw = doc.get("payload");
        if (raw instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
                payload.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
            }
        }
        String ticket = FirestoreMappers.str(doc, "ticketCode");
        return new Order(id, type, FirestoreMappers.str(doc, "providerId"), FirestoreMappers.str(doc, "ownerUid"),
                payload, FirestoreMappers.num(doc, "amount", 0), FirestoreMappers.str(doc, "txnId"), status,
                ticket.isEmpty() ? null : ticket, createdAt);
    }
}
