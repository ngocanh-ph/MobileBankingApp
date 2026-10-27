package com.example.mobilebanking.feature.utilities;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentVnpayBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.usecase.GatewayDepositUseCase;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.example.mobilebanking.ui.components.OptionCardView;
import com.example.mobilebanking.ui.util.MoneyTextWatcher;
import com.google.android.material.chip.Chip;

/**
 * Nạp tiền qua VNPay (Figma: Nạp tiền qua VNPay): nhập số tiền (hoặc chọn nhanh), chọn phương thức rồi tiếp tục tới cổng
 * thanh toán (WebView) SAU khi khách qua Smart OTP (và quét mặt nếu vượt ngưỡng). Tiền chỉ được cộng khi đã xác thực và
 * kết quả trả về có chữ ký hợp lệ (xem VnPayWebFragment).
 */
public class VnPayFragment extends UtilityFragment {

    private static final long[] QUICK_AMOUNTS = {500_000L, 1_000_000L, 2_000_000L};
    private static final int MAX_AMOUNT_DIGITS = 9;

    private FragmentVnpayBinding binding;
    private UtilitiesViewModel viewModel;
    private long amount;
    private int methodIndex;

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
                Money.format(GatewayDepositUseCase.MIN_AMOUNT), Money.format(GatewayDepositUseCase.MAX_AMOUNT)));

        binding.optionQr.setContent(R.drawable.ic_grid, R.string.vnpay_method_qr, R.string.vnpay_method_qr_sub);
        binding.optionAtm.setContent(R.drawable.ic_credit_card, R.string.vnpay_method_atm, R.string.vnpay_method_atm_sub);
        binding.optionCard.setContent(R.drawable.ic_credit_card, R.string.vnpay_method_card,
                R.string.vnpay_method_card_sub);
        OptionCardView[] options = {binding.optionQr, binding.optionAtm, binding.optionCard};
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            options[i].setOnClickListener(v -> {
                methodIndex = index;
                renderMethods(options);
            });
        }
        renderMethods(options);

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
    }

    private void renderMethods(@NonNull OptionCardView[] options) {
        for (int i = 0; i < options.length; i++) {
            options[i].setOptionSelected(i == methodIndex);
        }
    }

    private void renderTarget(@Nullable Account account) {
        binding.tvTarget.setText(account == null ? getString(R.string.vnpay_error_account)
                : getString(R.string.vnpay_target, account.getName(), AccountNumberRule.format(account.getNumber())));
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
        GatewayDepositUseCase.StartResult result = viewModel.startTopUp(amount);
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
                auth.biometric ? R.id.action_vnpay_to_face : R.id.action_vnpay_to_smart_otp);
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
