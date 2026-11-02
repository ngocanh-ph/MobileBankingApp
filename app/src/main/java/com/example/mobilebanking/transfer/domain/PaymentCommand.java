package com.example.mobilebanking.transfer.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.auth.domain.AuthMethod;
import com.example.mobilebanking.history.domain.Transaction;

/**
 * Lệnh thanh toán một khoản cho tiện ích (hóa đơn, nạp điện thoại, mua vé/hàng) đi qua
 * {@link TransactionService#pay}. {@code txnId} là idempotency key; {@code orderId} gắn giao dịch với đơn.
 */
public final class PaymentCommand {

    private final String txnId;
    private final String senderUid;
    private final String fromAccountNumber;
    private final long amount;
    private final long fee;
    private final Transaction.Type type;
    private final String description;
    private final String orderId;
    private final AuthMethod authMethod;

    public PaymentCommand(@NonNull String txnId, @NonNull String senderUid, @NonNull String fromAccountNumber,
                          long amount, long fee, @NonNull Transaction.Type type, @NonNull String description,
                          @Nullable String orderId, @NonNull AuthMethod authMethod) {
        this.txnId = txnId;
        this.senderUid = senderUid;
        this.fromAccountNumber = fromAccountNumber;
        this.amount = amount;
        this.fee = fee;
        this.type = type;
        this.description = description;
        this.orderId = orderId;
        this.authMethod = authMethod;
    }

    @NonNull
    public String getTxnId() {
        return txnId;
    }

    @NonNull
    public String getSenderUid() {
        return senderUid;
    }

    @NonNull
    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    public long getAmount() {
        return amount;
    }

    public long getFee() {
        return fee;
    }

    @NonNull
    public Transaction.Type getType() {
        return type;
    }

    @NonNull
    public String getDescription() {
        return description;
    }

    @Nullable
    public String getOrderId() {
        return orderId;
    }

    @NonNull
    public AuthMethod getAuthMethod() {
        return authMethod;
    }
}
