package com.example.mobilebanking.feature.transfer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentConfirmBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.google.android.material.snackbar.Snackbar;

/**
 * Xác nhận giao dịch: tóm tắt người gửi, người nhận, số tiền, phí, tổng và nội dung; nêu rõ phương thức xác thực
 * phải dùng (chỉ Smart OTP, hay Smart OTP và khuôn mặt) theo BiometricRule. Bấm Xác nhận thì sang khuôn mặt (nếu cần) rồi Smart OTP.
 */
public class ConfirmFragment extends TransferFragment {

    private FragmentConfirmBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentConfirmBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TransferViewModel viewModel = transferViewModel();
        Recipient recipient = viewModel.getSelectedRecipient();
        Account source = viewModel.getSourceAccount().getValue();
        long amount = viewModel.getAmount();
        if (recipient == null || source == null || amount <= 0) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(R.id.recipientFragment, false));
            return;
        }
        // Kiểm tra lại lần cuối: trạng thái có thể đã đổi từ lúc nhập số tiền
        ValidationResult result = viewModel.validate(amount);
        if (result == null || !result.isValid()) {
            Snackbar.make(requireActivity().findViewById(android.R.id.content), R.string.confirm_invalid,
                    Snackbar.LENGTH_LONG).show();
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }

        long fee = viewModel.feeFor(amount);
        binding.tvAmount.setText(Money.format(amount));
        binding.rowRecipient.setValue(recipient.getName());
        binding.rowAccountNumber.setValue(recipient.getFormattedNumber());
        binding.rowBank.setValue(recipient.getBankName());
        binding.rowSource.setValue(source.getName());
        binding.rowFee.setValue(fee == 0 ? getString(R.string.new_account_fee_free) : Money.format(fee));
        binding.rowTotal.setValue(Money.format(Money.sum(amount, fee)));
        binding.rowNote.setValue(viewModel.getNote());

        TransferViewModel.AuthRequirement auth = viewModel.authRequirement(amount);
        boolean biometric = auth != null && auth.biometric;
        binding.tvAuthInfo.setText(authMessage(auth));
        binding.btnConfirm.setText(biometric ? R.string.confirm_button_biometric : R.string.confirm_button_otp);

        binding.btnConfirm.setOnClickListener(v -> {
            // Mỗi lần xác nhận là một lượt xác thực mới (txnId mới), kể cả khi bấm Thử lại sau thất bại
            viewModel.beginAuthentication();
            NavHostFragment.findNavController(this).navigate(
                    biometric ? R.id.action_confirm_to_face : R.id.action_confirm_to_smart_otp);
        });
        binding.btnBack.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Giải thích vì sao cần (hoặc không cần) sinh trắc học, ưu tiên lý do theo số tiền, tổng ngày, thiết bị mới. */
    @NonNull
    private String authMessage(@Nullable TransferViewModel.AuthRequirement auth) {
        if (auth == null || !auth.biometric) {
            return getString(R.string.confirm_auth_otp_only);
        }
        String message;
        if (auth.reasons.contains(BiometricRule.Reason.AMOUNT_OVER_PER_TXN)) {
            message = getString(R.string.confirm_auth_amount, Money.format(auth.perTxnThreshold));
        } else if (auth.reasons.contains(BiometricRule.Reason.DAILY_TOTAL_EXCEEDED)) {
            message = getString(R.string.confirm_auth_daily, Money.format(auth.dailyThreshold));
        } else {
            return getString(R.string.confirm_auth_new_device);
        }
        // Thiết bị mới đồng thời với lý do khác: vẫn ghi rõ để người dùng biết
        if (auth.reasons.contains(BiometricRule.Reason.NEW_DEVICE)) {
            message = message + " " + getString(R.string.confirm_auth_also_new_device);
        }
        return message;
    }
}
