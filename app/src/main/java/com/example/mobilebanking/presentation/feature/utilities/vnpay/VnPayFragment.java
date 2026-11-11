package com.example.mobilebanking.presentation.feature.utilities.vnpay;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentVnpayBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.usecase.transaction.GatewayDepositUseCase;
import com.example.mobilebanking.presentation.common.util.FormUtils;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;
import com.example.mobilebanking.presentation.feature.utilities.UtilitiesViewModel;
import com.example.mobilebanking.presentation.feature.utilities.UtilityFragment;
import com.google.android.material.chip.Chip;

/**
 * Nạp tiền qua VNPay (Figma: Nạp tiền qua VNPay): nhập số tiền (hoặc chọn nhanh), chọn phương thức rồi tiếp tục tới cổng
 * thanh toán (WebView) SAU khi khách qua Smart OTP (và quét mặt nếu vượt ngưỡng). Tiền chỉ được cộng khi đã xác thực và
 * kết quả trả về có chữ ký hợp lệ (xem VnPayWebFragment).
 */
public class VnPayFragment extends UtilityFragment {

    private static final long[] QUICK_AMOUNTS = {100_000L, 500_000L, 1_000_000L};
    private static final int MAX_AMOUNT_DIGITS = 9;

    private FragmentVnpayBinding binding;
    private UtilitiesViewModel viewModel;
    private long amount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentVnpayBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = utilitiesViewModel();
        binding.tilAmount.setHelperText(getString(R.string.vnpay_amount_helper,
                Money.format(GatewayDepositUseCase.MIN_AMOUNT)));

        for (long quick : QUICK_AMOUNTS) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipAmounts, false);
            chip.setText(Money.formatPlain(quick));
            chip.setCheckable(true);
            chip.setOnClickListener(v -> binding.etAmount.setText(Money.formatPlain(quick)));
            binding.chipAmounts.addView(chip);
        }

        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            binding.tilAmount.setError(null);
            syncQuickChips();
        }));
        binding.etAmount.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                next();
                return true;
            }
            return false;
        });
        binding.btnContinue.setOnClickListener(v -> next());
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), this::renderTarget);
        viewModel.getTopUpStartEvents().observe(getViewLifecycleOwner(), event -> {
            GatewayDepositUseCase.StartResult result = event.getContentIfNotHandled();
            if (result != null) {
                onStartResult(result);
            }
        });
    }

    private void renderTarget(@Nullable Account account) {
        if (account == null) {
            binding.etSource.setText(R.string.vnpay_error_account);
            binding.tilSource.setHelperText(null);
            return;
        }
        binding.etSource.setText(getString(R.string.vnpay_target, account.getName(),
                AccountNumberRule.format(account.getNumber())));
        binding.tilSource.setHelperText(getString(R.string.vnpay_balance, Money.format(account.getBalance())));
    }

    /** Chip nhanh được chọn đúng khi số tiền đang nhập trùng giá trị của chip. */
    private void syncQuickChips() {
        for (int i = 0; i < binding.chipAmounts.getChildCount(); i++) {
            Chip chip = (Chip) binding.chipAmounts.getChildAt(i);
            chip.setChecked(QUICK_AMOUNTS[i] == amount);
        }
    }

    private void next() {
        FormUtils.hideKeyboard(requireActivity());
        binding.btnContinue.setEnabled(false);
        viewModel.startTopUp(amount);
    }

    private void onStartResult(@NonNull GatewayDepositUseCase.StartResult result) {
        binding.btnContinue.setEnabled(true);
        if (result.getError() != null) {
            binding.tilAmount.setError(messageFor(result.getError()));
            return;
        }
        // Mọi giao dịch qua 2FA: Smart OTP (kèm khuôn mặt nếu vượt ngưỡng) TRƯỚC khi mở cổng
        viewModel.beginTopUpAuthentication();
        AuthRequirement auth = viewModel.authRequirement();
        if (auth == null) {
            binding.tilAmount.setError(getString(R.string.vnpay_error_policy));
            return;
        }
        NavHostFragment.findNavController(this).navigate(
                auth.startsWithFace() ? R.id.action_vnpay_to_face : R.id.action_vnpay_to_smart_otp);
    }

    @NonNull
    private String messageFor(@NonNull GatewayDepositUseCase.Error error) {
        switch (error) {
            case INVALID_AMOUNT:
                return getString(R.string.vnpay_error_amount, Money.format(GatewayDepositUseCase.MIN_AMOUNT),
                        Money.format(GatewayDepositUseCase.MAX_AMOUNT));
            case NOT_CONFIGURED:
                return getString(R.string.vnpay_error_not_configured);
            default:
                return getString(R.string.vnpay_error_account);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
