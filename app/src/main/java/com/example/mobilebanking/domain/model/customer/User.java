package com.example.mobilebanking.domain.model.customer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Người dùng đã xác thực. Bất biến. */
public final class User {

    private final String id;
    private final String displayName;
    private final String phone;
    private final Role role;
    private final String customerCode;
    private final String employeeCode;
    private final String branchName;
    private final String branchId;

    public User(@NonNull String id, @NonNull String displayName, @Nullable String phone, @NonNull Role role,
                @Nullable String customerCode) {
        this(id, displayName, phone, role, customerCode, null, null, null);
    }

    /** {@code employeeCode} và {@code branchName} chỉ có ở cán bộ (Figma: "Mã nhân viên: 00128 · CN Tân Hưng"). */
    public User(@NonNull String id, @NonNull String displayName, @Nullable String phone, @NonNull Role role,
                @Nullable String customerCode, @Nullable String employeeCode, @Nullable String branchName) {
        this(id, displayName, phone, role, customerCode, employeeCode, branchName, null);
    }

    /** {@code branchId} là mã chi nhánh của cán bộ (khớp collection branches); null với khách. */
    public User(@NonNull String id, @NonNull String displayName, @Nullable String phone, @NonNull Role role,
                @Nullable String customerCode, @Nullable String employeeCode, @Nullable String branchName,
                @Nullable String branchId) {
        this.employeeCode = employeeCode;
        this.branchName = branchName;
        this.branchId = branchId;
        this.id = id;
        this.displayName = displayName;
        this.phone = phone;
        this.role = role;
        this.customerCode = customerCode;
    }

    /** Mã nhân viên của cán bộ; null với khách hoặc khi chưa cấp. */
    @Nullable
    public String getEmployeeCode() {
        return employeeCode;
    }

    /** Chi nhánh của cán bộ; null với khách hoặc khi chưa gán. */
    @Nullable
    public String getBranchName() {
        return branchName;
    }

    /** Mã chi nhánh của cán bộ; null với khách hoặc khi chưa gán. */
    @Nullable
    public String getBranchId() {
        return branchId;
    }

    @NonNull
    public String getId() {
        return id;
    }

    @NonNull
    public String getDisplayName() {
        return displayName;
    }

    /** Số điện thoại đăng ký (khách hàng); cán bộ có thể không có. */
    @Nullable
    public String getPhone() {
        return phone;
    }

    @NonNull
    public Role getRole() {
        return role;
    }

    /** Mã khách hàng (CIF) hiển thị ở màn Cá nhân; cán bộ không có. */
    @Nullable
    public String getCustomerCode() {
        return customerCode;
    }

    /** Chữ cái viết hoa của tên (từ cuối họ tên) để làm avatar: "Phạm Ngọc Anh" thành "A". */
    @NonNull
    public String getInitial() {
        String name = displayName.trim();
        if (name.isEmpty()) {
            return "?";
        }
        String last = name.substring(name.lastIndexOf(' ') + 1);
        return last.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }

    /** Tên gọi trong lời chào: hai từ cuối của họ tên ("Phạm Ngọc Anh" thành "Ngọc Anh"). */
    @NonNull
    public String getGivenName() {
        String[] parts = displayName.trim().split("\\s+");
        if (parts.length <= 2) {
            return displayName.trim();
        }
        return parts[parts.length - 2] + " " + parts[parts.length - 1];
    }
}
