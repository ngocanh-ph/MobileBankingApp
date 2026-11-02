package com.example.mobilebanking.presentation.identity.auth;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.rules.banking.BiometricRule;

import java.util.Set;

/** Phương thức xác thực phải dùng cho một giao dịch: chỉ Smart OTP hay thêm sinh trắc học (theo BiometricRule). */
public final class AuthRequirement {

    public final boolean biometric;
    @NonNull
    public final Set<BiometricRule.Reason> reasons;
    public final long perTxnThreshold;
    public final long dailyThreshold;

    public AuthRequirement(@NonNull Set<BiometricRule.Reason> reasons, long perTxnThreshold, long dailyThreshold) {
        this.biometric = !reasons.isEmpty();
        this.reasons = reasons;
        this.perTxnThreshold = perTxnThreshold;
        this.dailyThreshold = dailyThreshold;
    }
}
