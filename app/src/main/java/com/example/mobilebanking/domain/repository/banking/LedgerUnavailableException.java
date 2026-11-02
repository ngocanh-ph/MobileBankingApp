package com.example.mobilebanking.domain.repository.banking;

import androidx.annotation.NonNull;

/**
 * Sổ cái không hoàn tất được giao dịch vì lý do hạ tầng (mất mạng, hết thời gian, tranh chấp quá số lần thử lại), KHÔNG
 * phải lỗi nghiệp vụ. Không có thay đổi nào được ghi nếu ngoại lệ này được ném ra từ một khối nguyên tử còn chạy; riêng
 * trường hợp hết thời gian chờ có thể giao dịch vẫn được ghi sau đó, nên gửi lại cùng txnId để biết kết quả (idempotent).
 */
public class LedgerUnavailableException extends RuntimeException {

    public LedgerUnavailableException(@NonNull Throwable cause) {
        super(cause.getMessage(), cause);
    }
}
