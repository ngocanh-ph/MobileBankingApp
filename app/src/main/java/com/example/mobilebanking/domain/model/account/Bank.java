package com.example.mobilebanking.domain.model.account;

import androidx.annotation.NonNull;

/** Ngân hàng trong danh sách liên ngân hàng mô phỏng (banks/{bankCode}). MAV Bank là ngân hàng nội bộ. */
public final class Bank {

    public static final String MAV_CODE = "MAV";

    private final String code;
    private final String name;
    private final String fullName;
    private final boolean active;

    public Bank(@NonNull String code, @NonNull String name, boolean active) {
        this(code, name, "", active);
    }

    public Bank(@NonNull String code, @NonNull String name, @NonNull String fullName, boolean active) {
        this.code = code;
        this.name = name;
        this.fullName = fullName;
        this.active = active;
    }

    /** Mã ngân hàng: "MAV", "VCB", "TCB"... */
    @NonNull
    public String getCode() {
        return code;
    }

    /** Tên hiển thị: "Vietcombank". */
    @NonNull
    public String getName() {
        return name;
    }

    /** Tên pháp lý rút gọn hiển thị dưới tên: "NHTMCP Ngoại thương VN". Rỗng nếu chưa có. */
    @NonNull
    public String getFullName() {
        return fullName;
    }

    public boolean isActive() {
        return active;
    }

    /** true với MAV Bank: chuyển nội bộ, miễn phí, số tài khoản đúng 10 chữ số. */
    public boolean isInternal() {
        return MAV_CODE.equals(code);
    }

    /** Chữ cái đầu để làm biểu tượng khi chưa có logo ngân hàng. */
    @NonNull
    public String getInitial() {
        return name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }
}
