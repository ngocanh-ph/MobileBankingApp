package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.model.TransferFailure;

/**
 * Kết quả {@link TransactionService#pay}: thành công kèm giao dịch và giá trị fulfill, hoặc thất bại kèm lý do. Gửi lại
 * cùng txnId trả {@code replayed} = true và {@code value} null (đơn cũ lấy từ OrderRepository theo txnId).
 */
public final class PaymentResult<T> {

    private final Transaction transaction;
    private final TransferFailure failure;
    private final T value;
    private final boolean replayed;

    private PaymentResult(@Nullable Transaction transaction, @Nullable TransferFailure failure, @Nullable T value,
                          boolean replayed) {
        this.transaction = transaction;
        this.failure = failure;
        this.value = value;
        this.replayed = replayed;
    }

    @NonNull
    static <T> PaymentResult<T> success(@NonNull Transaction transaction, @Nullable T value) {
        return new PaymentResult<>(transaction, null, value, false);
    }

    @NonNull
    static <T> PaymentResult<T> failed(@NonNull TransferFailure failure, @Nullable Transaction transaction) {
        return new PaymentResult<>(transaction, failure, null, false);
    }

    @NonNull
    static <T> PaymentResult<T> replay(@NonNull Transaction existing) {
        TransferFailure failure = existing.getStatus() == Transaction.Status.SUCCESS
                ? null : (existing.getFailure() == null ? TransferFailure.SYSTEM_ERROR : existing.getFailure());
        return new PaymentResult<>(existing, failure, null, true);
    }

    public boolean isSuccess() {
        return failure == null;
    }

    /** Giao dịch đã ghi (SUCCESS hoặc FAILED); null khi thất bại trước khi biết tài khoản nguồn. */
    @Nullable
    public Transaction getTransaction() {
        return transaction;
    }

    @Nullable
    public TransferFailure getFailure() {
        return failure;
    }

    /** Giá trị nhà cung cấp trả khi fulfill; null nếu thất bại hoặc là lần gửi lại. */
    @Nullable
    public T getValue() {
        return value;
    }

    public boolean isReplayed() {
        return replayed;
    }
}
