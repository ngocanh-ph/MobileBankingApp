package com.example.mobilebanking.domain.service.transaction;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.transaction.TransferFailure;

import java.util.UUID;

/**
 * Giữ txnId (idempotency key) của một ý định giao dịch. Mỗi lượt xác thực mới sinh txnId mới, TRỪ khi lượt trước kết
 * thúc bằng {@link TransferFailure#UNAVAILABLE} (mất mạng, hết thời gian chờ): khi đó giao dịch có thể đã được ghi mà
 * máy khách không biết, nên "Thử lại" phải gửi lại ĐÚNG txnId cũ để sổ cái trả kết quả cũ hoặc xử lý đúng một lần.
 * Mọi lỗi khác (đã ghi nhận FAILED, thành công) thì lượt sau là giao dịch mới.
 */
public final class RetryableTxnId {

    private String current = UUID.randomUUID().toString();
    private boolean retryWithSameId;

    @NonNull
    public synchronized String current() {
        return current;
    }

    /** Bắt đầu lượt xác thực mới; trả txnId sẽ dùng (cũ nếu lượt trước chưa rõ kết quả). */
    @NonNull
    public synchronized String beginAttempt() {
        if (!retryWithSameId) {
            current = UUID.randomUUID().toString();
        }
        retryWithSameId = false;
        return current;
    }

    /** Ghi nhận kết quả của lượt vừa xong ({@code failure} null nếu thành công). */
    public synchronized void record(@Nullable TransferFailure failure) {
        retryWithSameId = failure == TransferFailure.UNAVAILABLE;
    }
}
