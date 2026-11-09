package com.example.mobilebanking.domain.model.system;

/** Lý do một thao tác của cán bộ bị từ chối. Lớp UI ánh xạ sang câu tiếng Việt. */
public enum OfficerError {
    /** Người thực hiện không phải cán bộ. */
    FORBIDDEN,
    CUSTOMER_NOT_FOUND,
    /** Khách chưa eKYC xong hoặc không hoạt động nên chưa được mở tài khoản. */
    CUSTOMER_NOT_ELIGIBLE,
    DUPLICATE_PHONE,
    DUPLICATE_NATIONAL_ID,
    INVALID_AMOUNT,
    BELOW_MIN_DEPOSIT,
    RATE_NOT_FOUND,
    INVALID_RATE,
    INVALID_ACCOUNT_TYPE,
    /** Tài khoản trả nợ không tồn tại, không thuộc khách, không phải tài khoản thanh toán hoặc không hoạt động. */
    REPAY_ACCOUNT_INVALID,
    ACCOUNT_NUMBER_UNAVAILABLE,
    /** Khách đã có khuôn mặt nên không cần gửi yêu cầu đăng ký. */
    FACE_ALREADY_ENROLLED,
    /** Không ghi được lên máy chủ (mất mạng, bị từ chối quyền): thao tác chưa được lưu. */
    SERVICE_UNAVAILABLE
}
