package com.example.mobilebanking.domain.model.system;

/** Thao tác nhạy cảm của cán bộ phải ghi audit log (Security and Data Model, B7). */
public enum AuditAction {
    CREATE_CUSTOMER,
    ENROLL_KYC,
    CREATE_ACCOUNT,
    CREATE_LOAN,
    DEPOSIT,
    UPDATE_INTEREST_RATE,
    /** Thao tác của khách (Khối 8b): đổi mật khẩu (không bao giờ ghi mật khẩu), hạn mức, Smart OTP, thiết bị. */
    CHANGE_PASSWORD,
    UPDATE_LIMITS,
    /** Cán bộ sửa SĐT, email, địa chỉ của khách (kèm lý do). */
    EDIT_CUSTOMER,
    CHANGE_SMART_OTP_PIN,
    DEACTIVATE_SMART_OTP,
    REMOVE_DEVICE,
    /** Chuyển tiền (nội bộ hoặc liên ngân hàng), ghi cùng giao dịch trong sổ cái Firestore. */
    TRANSFER,
    /** Dòng tiền còn lại qua TransactionService: thanh toán, nạp, rút, trả nợ, lãi tiết kiệm. */
    TRANSACTION,
    /** Kích hoạt (hoặc đặt lại) Smart OTP trên một thiết bị; không ghi PIN hay secret. */
    ACTIVATE_SMART_OTP,
    /** Thiết bị mới được tin cậy sau khi xác thực sinh trắc học. */
    TRUST_DEVICE,
    /** Khách bị khóa vì sai PIN/OTP quá nhiều lần. */
    LOCK_CUSTOMER,
    /** Cán bộ mở khóa khách (Officer). */
    UNLOCK_CUSTOMER,
    /** Cán bộ đăng ký lại khuôn mặt cho khách (ghi đè kyc); log chỉ có modelVersion, enrolledAt và lý do, không có vector hay ảnh. */
    RE_ENROLL_FACE,
    /** Khách hết lượt quét mặt cho một giao dịch lớn (giao dịch bị hủy); không ghi ảnh hay vector. */
    FACE_VERIFY_FAILED,
    /** Khách tự sửa email và địa chỉ của chính mình (sau Smart OTP); before/after chỉ có hai trường đó. */
    CUSTOMER_SELF_EDIT,
    /** Cán bộ mở hoặc đóng quyền để khách tự đăng ký khuôn mặt; log chỉ có cờ open, không có vector hay ảnh. */
    FACE_ENROLLMENT_PERMISSION,
    /** Khách tự quét và lưu khuôn mặt của mình; log chỉ có modelVersion và enrolledAt, không có vector hay ảnh. */
    SELF_ENROLL_FACE,
    /** Cán bộ tự sửa email và địa chỉ trong hồ sơ của mình; before/after chỉ có hai trường đó. */
    OFFICER_SELF_EDIT,
    /** Cán bộ khóa một tài khoản thanh toán của khách (FROZEN) theo yêu cầu; log có số tài khoản và lý do. */
    LOCK_ACCOUNT,
    /** Cán bộ mở khóa tài khoản thanh toán đã khóa. */
    UNLOCK_ACCOUNT,
    /** Cán bộ đóng một tài khoản của khách (CLOSED) theo yêu cầu; chỉ khi không còn tiền hay dư nợ. */
    CLOSE_ACCOUNT,
    /** Cán bộ quét khuôn mặt hộ khách tại quầy sau khi khách đồng ý; log chỉ có modelVersion, enrolledAt, consent. */
    ENROLL_FACE_AT_COUNTER
}
