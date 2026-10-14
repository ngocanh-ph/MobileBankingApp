package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;

import java.time.Instant;

/**
 * Giao dịch trong lịch sử của một tài khoản. Bất biến. {@code amount} luôn dương (VND, long);
 * chiều vào/ra nằm ở {@code direction}.
 */
public final class Transaction {

    public enum Type { TRANSFER_INTERNAL, TRANSFER_EXTERNAL, DEPOSIT, WITHDRAW, BILL_PAYMENT, TOPUP, CHECKOUT, LOAN_REPAYMENT, INTEREST_CREDIT }

    public enum Direction { IN, OUT }

    public enum Status { PENDING, SUCCESS, FAILED, REVERSED }

    private final String id;
    private final String accountNumber;
    private final Type type;
    private final Direction direction;
    private final String description;
    private final long amount;
    private final Status status;
    private final Instant createdAt;

    public Transaction(@NonNull String id, @NonNull String accountNumber, @NonNull Type type,
                       @NonNull Direction direction, @NonNull String description, long amount,
                       @NonNull Status status, @NonNull Instant createdAt) {
        if (amount < 0) {
            throw new IllegalArgumentException("amount phải >= 0, chiều vào/ra đặt ở direction");
        }
        this.id = id;
        this.accountNumber = accountNumber;
        this.type = type;
        this.direction = direction;
        this.description = description;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getAccountNumber() {
        return accountNumber;
    }

    @NonNull
    public Type getType() {
        return type;
    }

    @NonNull
    public Direction getDirection() {
        return direction;
    }

    /** Nội dung hiển thị: "Chuyển cho Minh Khoa", "Tiền điện EVN". */
    @NonNull
    public String getDescription() {
        return description;
    }

    public long getAmount() {
        return amount;
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }
}
