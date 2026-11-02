package com.example.mobilebanking.presentation.banking.transfer;

import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.identity.auth.AuthMessages;
import com.example.mobilebanking.presentation.identity.auth.AuthRequirement;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentConfirmBinding;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Recipient;
import com.example.mobilebanking.domain.rules.banking.BiometricRule;
import com.example.mobilebanking.domain.rules.identity.ValidationResult;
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
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(R.id.transferFormFragment, false));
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
        binding.rowSource.setValue(com.example.mobilebanking.domain.rules.banking.AccountNumberRule.format(source.getNumber()));
        binding.rowFee.setValue(fee == 0 ? getString(R.string.new_account_fee_free) : Money.format(fee));
        binding.rowTotal.setValue(Money.format(Money.sum(amount, fee)));
        binding.rowNote.setValue(viewModel.getNote());

        AuthRequirement auth = viewModel.authRequirement(amount);
        boolean biometric = auth != null && auth.biometric;
        binding.tvAuthInfo.setText(authMessage(auth));
        binding.btnConfirm.setText(biometric ? R.string.confirm_button_biometric : R.string.confirm_button_otp);

        binding.btnConfirm.setOnClickListener(v -> {
            // Mỗi lần xác nhận là một lượt xác thực mới (txnId mới), kể cả khi bấm Thử lại sau thất bại
            viewModel.beginAuthentication();
            NavHostFragment.findNavController(this).navigate(
                    biometric ? R.id.action_confirm_to_face : R.id.action_confirm_to_smart_otp);
        });
        binding.btnEditTransfer.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @NonNull
    private String authMessage(@Nullable AuthRequirement auth) {
        return AuthMessages.describe(requireContext(), auth);
    }
}
