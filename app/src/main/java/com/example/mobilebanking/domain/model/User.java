package com.example.mobilebanking.domain.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** Người dùng đã xác thực. Bất biến. */
public final class User {

    private final String id;
    private final String displayName;
    private final String phone;
    private final Role role;

    public User(@NonNull String id, @NonNull String displayName, @Nullable String phone, @NonNull Role role) {
        this.id = id;
        this.displayName = displayName;
        this.phone = phone;
        this.role = role;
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
}
