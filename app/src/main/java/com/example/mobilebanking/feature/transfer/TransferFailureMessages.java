package com.example.mobilebanking.feature.transfer;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.TransferFailure;

/** Đổi lý do thất bại của giao dịch sang chuỗi tiếng Việt: câu đầy đủ (mô tả) và câu ngắn (dòng "Lý do"). */
final class TransferFailureMessages {

    private TransferFailureMessages() {
    }

    @StringRes
    static int message(@NonNull TransferFailure failure) {
        switch (failure) {
            case INSUFFICIENT_BALANCE:
                return R.string.fail_msg_insufficient;
            case EXCEEDS_PER_TXN_LIMIT:
                return R.string.fail_msg_per_txn;
            case EXCEEDS_DAILY_LIMIT:
                return R.string.fail_msg_daily;
            case EXCEEDS_INTERBANK_LIMIT:
                return R.string.fail_msg_interbank;
            case ACCOUNT_NOT_ACTIVE:
            case ACCOUNT_NOT_FOUND:
                return R.string.fail_msg_not_active;
            case SAME_ACCOUNT:
                return R.string.fail_msg_same_account;
            case RECIPIENT_NOT_FOUND:
                return R.string.fail_msg_recipient;
            case AMOUNT_INVALID:
                return R.string.fail_msg_invalid;
            case OTP_REQUIRED:
                return R.string.fail_msg_otp_required;
            case FACE_REQUIRED:
                return R.string.fail_msg_face_required;
            case OTP_ATTEMPTS_EXCEEDED:
                return R.string.fail_msg_otp_attempts;
            case SYSTEM_ERROR:
            default:
                return R.string.fail_msg_system;
        }
    }

    @StringRes
    static int shortReason(@NonNull TransferFailure failure) {
        switch (failure) {
            case INSUFFICIENT_BALANCE:
                return R.string.fail_short_insufficient;
            case EXCEEDS_PER_TXN_LIMIT:
                return R.string.fail_short_per_txn;
            case EXCEEDS_DAILY_LIMIT:
                return R.string.fail_short_daily;
            case EXCEEDS_INTERBANK_LIMIT:
                return R.string.fail_short_interbank;
            case ACCOUNT_NOT_ACTIVE:
            case ACCOUNT_NOT_FOUND:
                return R.string.fail_short_not_active;
            case SAME_ACCOUNT:
                return R.string.fail_short_same_account;
            case RECIPIENT_NOT_FOUND:
                return R.string.fail_short_recipient;
            case AMOUNT_INVALID:
                return R.string.fail_short_invalid;
            case OTP_REQUIRED:
                return R.string.fail_short_otp_required;
            case FACE_REQUIRED:
                return R.string.fail_short_face_required;
            case OTP_ATTEMPTS_EXCEEDED:
                return R.string.fail_short_otp_attempts;
            case SYSTEM_ERROR:
            default:
                return R.string.fail_short_system;
        }
    }
}
