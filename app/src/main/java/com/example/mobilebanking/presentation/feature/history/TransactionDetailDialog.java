package com.example.mobilebanking.presentation.feature.history;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.DialogTransactionDetailBinding;
import com.example.mobilebanking.domain.model.customer.AuthMethod;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.presentation.common.component.InfoRowView;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/** Chi tiết một giao dịch (bấm một dòng ở Lịch sử): số tiền, loại, nội dung, thời gian, trạng thái, mã tham chiếu... */
final class TransactionDetailDialog {

    private TransactionDetailDialog() {
    }

    static void show(@NonNull Context context, @NonNull Transaction tx) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogTransactionDetailBinding binding = DialogTransactionDetailBinding.inflate(LayoutInflater.from(context));
        boolean incoming = tx.getDirection() == Transaction.Direction.IN;
        binding.tvAmount.setText(Money.formatSigned(tx.getAmount(), incoming));
        binding.tvAmount.setTextColor(ContextCompat.getColor(context,
                incoming ? R.color.mav_text_positive : R.color.mav_text_negative));

        row(context, binding, R.string.txdetail_type, context.getString(typeLabel(tx.getType())));
        row(context, binding, R.string.txdetail_description, tx.getDescription());
        row(context, binding, R.string.txdetail_time, context.getString(R.string.success_time,
                DateUtils.formatTime(tx.getCreatedAt()), DateUtils.formatDate(tx.getCreatedAt())));
        row(context, binding, R.string.txdetail_status, context.getString(HistoryAdapter.statusLabel(tx.getStatus())));
        row(context, binding, R.string.txdetail_fee, tx.getFee() > 0 ? Money.format(tx.getFee())
                : context.getString(R.string.txdetail_free));
        row(context, binding, R.string.txdetail_account, AccountNumberRule.format(tx.getAccountNumber()));
        Long balance = incoming ? tx.getToBalanceAfter() : tx.getFromBalanceAfter();
        if (balance != null) {
            row(context, binding, R.string.txdetail_balance, Money.format(balance));
        }
        row(context, binding, R.string.txdetail_auth, tx.getAuthMethod() == null
                ? context.getString(R.string.txdetail_none) : context.getString(authLabel(tx.getAuthMethod())));
        row(context, binding, R.string.txdetail_ref, tx.getRefCode() == null
                ? context.getString(R.string.txdetail_none) : tx.getRefCode());

        binding.btnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.setContentView(binding.getRoot());
        dialog.show();
    }

    private static void row(Context context, DialogTransactionDetailBinding binding, @StringRes int label,
                            String value) {
        InfoRowView row = new InfoRowView(context);
        row.setLabel(context.getString(label));
        row.setValue(value);
        binding.rows.addView(row, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    @StringRes
    static int typeLabel(@NonNull Transaction.Type type) {
        switch (type) {
            case TRANSFER_INTERNAL:
                return R.string.txtype_transfer_internal;
            case TRANSFER_EXTERNAL:
                return R.string.txtype_transfer_external;
            case DEPOSIT:
                return R.string.txtype_deposit;
            case WITHDRAW:
                return R.string.txtype_withdraw;
            case BILL_PAYMENT:
                return R.string.txtype_bill;
            case TOPUP:
                return R.string.txtype_topup;
            case CHECKOUT:
                return R.string.txtype_checkout;
            case LOAN_REPAYMENT:
                return R.string.txtype_loan;
            case SAVING_OPEN:
                return R.string.txtype_saving_open;
            default:
                return R.string.txtype_interest;
        }
    }

    @StringRes
    private static int authLabel(@NonNull AuthMethod method) {
        switch (method) {
            case FACE:
                return R.string.txauth_face;
            case OTP_FACE:
                return R.string.txauth_otp_face;
            case OTP_FINGERPRINT:
                return R.string.txauth_otp_fingerprint;
            case OFFICER:
                return R.string.txauth_officer;
            case GATEWAY:
                return R.string.txauth_gateway;
            case SYSTEM:
                return R.string.txauth_system;
            default:
                return R.string.txauth_otp;
        }
    }
}
