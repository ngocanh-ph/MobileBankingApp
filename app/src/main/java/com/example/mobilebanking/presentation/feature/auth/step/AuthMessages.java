package com.example.mobilebanking.presentation.feature.auth.step;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.domain.rules.BiometricRule;

/** Câu giải thích vì sao cần (hoặc không cần) sinh trắc học ở màn xác nhận, dùng chung cho chuyển tiền và tiện ích. */
public final class AuthMessages {

    private AuthMessages() {
    }

    /** Ưu tiên lý do theo số tiền, tổng trong ngày, rồi thiết bị mới. */
    @NonNull
    public static String describe(@NonNull Context context, @Nullable AuthRequirement auth) {
        if (auth != null && auth.faceSufficient()) {
            return context.getString(R.string.confirm_auth_face_id);
        }
        if (auth == null || !auth.biometric) {
            return context.getString(R.string.confirm_auth_otp_only);
        }
        String message;
        if (auth.reasons.contains(BiometricRule.Reason.AMOUNT_OVER_PER_TXN)) {
            message = context.getString(R.string.confirm_auth_amount, Money.format(auth.perTxnThreshold));
        } else if (auth.reasons.contains(BiometricRule.Reason.DAILY_TOTAL_EXCEEDED)) {
            message = context.getString(R.string.confirm_auth_daily, Money.format(auth.dailyThreshold));
        } else {
            return context.getString(R.string.confirm_auth_new_device);
        }
        // Thiết bị mới đồng thời với lý do khác: vẫn ghi rõ để người dùng biết
        if (auth.reasons.contains(BiometricRule.Reason.NEW_DEVICE)) {
            message = message + " " + context.getString(R.string.confirm_auth_also_new_device);
        }
        return message;
    }
}
