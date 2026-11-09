package com.example.mobilebanking.domain.rules;

import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.customer.Role;
import com.example.mobilebanking.domain.model.customer.User;

/** Kiểm tra vai trò ở điều hướng và use case: Customer không được vào màn hay thao tác của cán bộ. */
public final class RoleGuard {

    private RoleGuard() {
    }

    public static boolean canAccessOfficer(@Nullable User user) {
        return user != null && user.getRole() == Role.OFFICER;
    }
}
