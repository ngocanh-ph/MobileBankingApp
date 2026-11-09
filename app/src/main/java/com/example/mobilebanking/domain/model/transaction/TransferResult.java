package com.example.mobilebanking.domain.model.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.Instant;

import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.model.customer.AuthMethod;

/**
 * Kết quả một lần chuyển tiền, lưu theo txnId để gửi lại cùng txnId thì trả đúng kết quả cũ (idempotency).
 * Thành công hay thất bại đều có mã tham chiếu duy nhất. Bất biến.
 */
public final class TransferResult {

    public enum Status { SUCCESS, FAILED }

    private final Status status;
    private final TransferFailure failure;
    private final String txnId;
    private final String refCode;
    private final String fromAccountNumber;
    private final Recipient recipient;
    private final long amount;
    private final long fee;
    private final String note;
    private final Instant createdAt;
    private final AuthMethod authMethod;
    private final Long fromBalanceAfter;

    private TransferResult(@NonNull Status status, @Nullable TransferFailure failure, @NonNull String txnId,
                           @NonNull String refCode, @NonNull String fromAccountNumber, @NonNull Recipient recipient,
                           long amount, long fee, @NonNull String note, @NonNull Instant createdAt,
                           @Nullable AuthMethod authMethod, @Nullable Long fromBalanceAfter) {
        this.status = status;
        this.failure = failure;
        this.txnId = txnId;
        this.refCode = refCode;
        this.fromAccountNumber = fromAccountNumber;
        this.recipient = recipient;
        this.amount = amount;
        this.fee = fee;
        this.note = note;
        this.createdAt = createdAt;
        this.authMethod = authMethod;
        this.fromBalanceAfter = fromBalanceAfter;
    }

    @NonNull
    public static TransferResult success(@NonNull TransferRequest request, @NonNull String refCode, long fee,
                                         @NonNull Instant createdAt, @NonNull AuthMethod authMethod,
                                         long fromBalanceAfter) {
        return new TransferResult(Status.SUCCESS, null, request.getTxnId(), refCode, request.getFromAccountNumber(),
                request.getRecipient(), request.getAmount(), fee, request.getNote(), createdAt, authMethod,
                fromBalanceAfter);
    }

    @NonNull
    public static TransferResult failed(@NonNull TransferRequest request, @NonNull TransferFailure failure,
                                        @NonNull String refCode, long fee, @NonNull Instant createdAt) {
        return new TransferResult(Status.FAILED, failure, request.getTxnId(), refCode, request.getFromAccountNumber(),
                request.getRecipient(), request.getAmount(), fee, request.getNote(), createdAt, null, null);
    }

    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    @NonNull
    public Status getStatus() {
        return status;
    }

    /** Lý do thất bại; null khi thành công. */
    @Nullable
    public TransferFailure getFailure() {
        return failure;
    }

    @NonNull
    public String getTxnId() {
        return txnId;
    }

    @NonNull
    public String getRefCode() {
        return refCode;
    }

    @NonNull
    public String getFromAccountNumber() {
        return fromAccountNumber;
    }

    @NonNull
    public Recipient getRecipient() {
        return recipient;
    }

    public long getAmount() {
        return amount;
    }

    public long getFee() {
        return fee;
    }

    @NonNull
    public String getNote() {
        return note;
    }

    @NonNull
    public Instant getCreatedAt() {
        return createdAt;
    }

    @Nullable
    public AuthMethod getAuthMethod() {
        return authMethod;
    }

    /** Số dư tài khoản gửi sau giao dịch; null khi thất bại. */
    @Nullable
    public Long getFromBalanceAfter() {
        return fromBalanceAfter;
    }
}
