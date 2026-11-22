package com.example.mobilebanking.presentation.feature.transfer;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentConfirmBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.rules.BiometricRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.auth.step.AuthMessages;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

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
            view.post(() -> {
                NavHostFragment.findNavController(this).popBackStack(R.id.transferRecipientFragment, false);
            });
            return;
        }
        // Kiểm tra lại lần cuối: trạng thái có thể đã đổi từ lúc nhập số tiền
        ValidationResult result = viewModel.validate(amount);
        if (result == null || !result.isValid()) {
            MavToast.make(requireActivity().findViewById(android.R.id.content), R.string.confirm_invalid,
                    Snackbar.LENGTH_LONG).show();
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }

        long fee = viewModel.feeFor(amount);
        binding.rowSource.setValue(com.example.mobilebanking.domain.rules.AccountNumberRule.format(source.getNumber()));
        binding.rowRecipient.setValue(recipient.getName());
        binding.rowAccountNumber.setValue(recipient.getAccountNumber());
        binding.rowBank.setValue(recipient.getBankName());
        binding.rowMethod.setValue(getString(R.string.transfer_method_fast));
        binding.rowFee.setValue(fee == 0 ? getString(R.string.new_account_fee_free) : Money.format(fee));
        binding.rowAmount.setValue(Money.format(amount));
        binding.rowNote.setValue(viewModel.getNote());
        binding.tvTotal.setText(Money.format(Money.sum(amount, fee)));

        AuthRequirement auth = viewModel.authRequirement(amount);
        boolean biometric = auth != null && auth.startsWithFace();
        // Chỉ nhắc cách xác thực khi có yêu cầu đặc biệt (khuôn mặt); chỉ cần Smart OTP thì không hiện ghi chú
        boolean otpOnly = auth == null || (!auth.biometric && !auth.faceSufficient());
        binding.groupAuthInfo.setVisibility(otpOnly ? View.GONE : View.VISIBLE);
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
