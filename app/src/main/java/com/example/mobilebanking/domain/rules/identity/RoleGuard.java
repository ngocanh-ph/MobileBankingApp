package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.Role;
import com.example.mobilebanking.domain.model.identity.User;
import androidx.annotation.Nullable;

/** Kiểm tra vai trò ở điều hướng và use case: Customer không được vào màn hay thao tác của cán bộ. */
public final class RoleGuard {

    private RoleGuard() {
    }

    public static boolean canAccessOfficer(@Nullable User user) {
        return user != null && user.getRole() == Role.OFFICER;
    }
}
