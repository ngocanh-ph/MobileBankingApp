package com.example.mobilebanking.presentation.banking.withdraw;

import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;
import com.example.mobilebanking.domain.rules.banking.BiometricRule;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentWithdrawBinding;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.rules.identity.ValidationResult;
import com.example.mobilebanking.presentation.identity.auth.AuthRequirement;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Rút tiền (Figma: Rút tiền): chọn tài khoản thanh toán, số tiền (chip 500.000, 1.000.000, 5.000.000) và ghi chú tùy
 * chọn. Báo lỗi theo TransferLimitRule ngay khi gõ; Tiếp tục sang quét mặt (khi BiometricRule yêu cầu) rồi Smart OTP.
 */
public class WithdrawFragment extends WithdrawBaseFragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";

    private static final long[] QUICK_AMOUNTS = {1_000_000L, 2_000_000L};
    private static final int MAX_AMOUNT_DIGITS = 10;

    private FragmentWithdrawBinding binding;
    private WithdrawViewModel viewModel;
    private long amount;
    private boolean biometric;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentWithdrawBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = withdrawViewModel();
        if (savedInstanceState == null && getArguments() != null) {
            viewModel.preselect(getArguments().getString(ARG_ACCOUNT_NUMBER));
        }

        // Khôi phục khi quay lại từ màn xác thực hoặc thất bại
        amount = viewModel.getAmount();
        if (amount > 0) {
            binding.etAmount.setText(Money.formatPlain(amount));
        }

        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            render();
        }));
        binding.etAmount.requestFocus();
        bindQuickChips();
        binding.etSource.setOnClickListener(v -> chooseSource());
        binding.tilSource.setEndIconOnClickListener(v -> chooseSource());
        binding.btnContinue.setOnClickListener(v -> {
            viewModel.setAmountAndNote(amount, viewModel.getNote());
            // Mỗi lần bấm Tiếp tục là một lượt xác thực mới (txnId mới), kể cả khi Thử lại sau thất bại
            viewModel.beginAuthentication();
            NavHostFragment.findNavController(this).navigate(
                    biometric ? R.id.action_withdraw_to_face : R.id.action_withdraw_to_smart_otp);
        });

        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), account -> {
            renderSource(account);
            render();
        });
        viewModel.getPolicy().observe(getViewLifecycleOwner(), policy -> render());
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), accounts -> {
            binding.tilSource.setEndIconVisible(accounts.size() > 1);
            if (accounts.isEmpty()) {
                binding.etSource.setText(R.string.withdraw_no_account);
            }
        });
        viewModel.getLoadErrors().observe(getViewLifecycleOwner(), event -> {
            String message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void renderSource(@Nullable Account account) {
        if (account == null) {
            return;
        }
        binding.etSource.setText(getString(R.string.vnpay_target, account.getName(),
                com.example.mobilebanking.domain.rules.banking.AccountNumberRule.format(account.getNumber())));
        binding.tilSource.setHelperText(getString(R.string.withdraw_available, Money.format(account.getBalance())));
    }

    /** Cập nhật hạn mức còn lại, lỗi, gợi ý quét mặt và trạng thái nút Tiếp tục theo số tiền hiện tại. */
    private void render() {
        if (binding == null) {
            return;
        }
        Policy policy = viewModel.getPolicy().getValue();
        binding.tilAmount.setHelperText(policy == null ? null
                : getString(R.string.withdraw_limit_per_txn, Money.format(policy.getDefaultPerTxnLimit())));
        boolean ok = false;
        String error = null;
        biometric = false;
        if (amount > 0) {
            ValidationResult result = viewModel.validate(amount);
            if (result != null) {
                ok = result.isValid();
                if (!ok) {
                    error = messageFor(result);
                }
            }
            AuthRequirement auth = viewModel.authRequirement(amount);
            biometric = ok && auth != null && auth.biometric;
        }
        binding.tilAmount.setError(error);
        binding.ivAuthIcon.setImageResource(biometric ? R.drawable.ic_scan_face : R.drawable.ic_lock);
        AuthRequirement requirement = amount > 0 ? viewModel.authRequirement(amount) : null;
        if (!biometric || requirement == null) {
            binding.tvAuthInfo.setText(R.string.withdraw_auth_otp);
        } else if (requirement.reasons.contains(com.example.mobilebanking.domain.rules.banking.BiometricRule.Reason.AMOUNT_OVER_PER_TXN)) {
            binding.tvAuthInfo.setText(getString(R.string.withdraw_auth_over_amount,
                    Money.format(requirement.perTxnThreshold)));
        } else {
            binding.tvAuthInfo.setText(R.string.withdraw_auth_biometric);
        }
        binding.btnContinue.setEnabled(ok);
    }

    @NonNull
    private String messageFor(@NonNull ValidationResult result) {
        long limit = result.getLimit();
        switch (result.getCode()) {
            case INSUFFICIENT_BALANCE:
                return getString(R.string.withdraw_error_insufficient, Money.format(limit));
            case EXCEEDS_PER_TXN_LIMIT:
                return getString(R.string.withdraw_error_per_txn, Money.format(limit));
            case EXCEEDS_DAILY_LIMIT:
                return getString(R.string.withdraw_error_daily, Money.format(limit));
            case ACCOUNT_NOT_ACTIVE:
                return getString(R.string.withdraw_error_not_active);
            default:
                return "";
        }
    }

    private void chooseSource() {
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        if (accounts == null || accounts.size() < 2) {
            return;
        }
        Account current = viewModel.getSourceAccount().getValue();
        String[] labels = new String[accounts.size()];
        int checked = 0;
        for (int i = 0; i < accounts.size(); i++) {
            Account account = accounts.get(i);
            labels[i] = account.getName() + " · " + Money.format(account.getBalance());
            if (current != null && account.getNumber().equals(current.getNumber())) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.withdraw_choose_source)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    viewModel.setSourceAccount(accounts.get(which));
                    dialog.dismiss();
                })
                .show();
    }

    /** Gắn hai chip số tiền nhanh (1.000.000 / 2.000.000). */
    private void bindQuickChips() {
        Chip[] chips = {binding.chipQuick1, binding.chipQuick2};
        for (int i = 0; i < chips.length; i++) {
            final long value = QUICK_AMOUNTS[i];
            chips[i].setText(Money.formatPlain(value));
            chips[i].setOnClickListener(v -> {
                binding.etAmount.setText(Money.formatPlain(value));
                binding.etAmount.setSelection(binding.etAmount.length());
            });
        }
    }
}
