package com.example.mobilebanking.feature.withdraw;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentWithdrawBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.domain.usecase.WithdrawUseCase;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.example.mobilebanking.ui.util.MoneyTextWatcher;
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

    private static final long[] QUICK_AMOUNTS = {500_000L, 1_000_000L, 5_000_000L};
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
        binding.etNote.setText(viewModel.getNote());

        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            render();
        }));
        binding.etAmount.requestFocus();
        binding.etNote.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                render();
            }
        });

        bindQuickChips();
        binding.cardSource.setOnClickListener(v -> chooseSource());
        binding.btnContinue.setOnClickListener(v -> {
            viewModel.setAmountAndNote(amount, noteText());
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
            binding.ivSourceChevron.setVisibility(accounts.size() > 1 ? View.VISIBLE : View.INVISIBLE);
            if (accounts.isEmpty()) {
                binding.tvSourceName.setText(R.string.withdraw_no_account);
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

    @NonNull
    private String noteText() {
        Editable text = binding.etNote.getText();
        return text == null ? "" : text.toString();
    }

    private void renderSource(@Nullable Account account) {
        if (account == null) {
            return;
        }
        binding.tvSourceName.setText(account.getName());
        binding.tvSourceAvailable.setText(getString(R.string.amount_available, Money.format(account.getBalance())));
    }

    /** Cập nhật hạn mức còn lại, lỗi, gợi ý quét mặt và trạng thái nút Tiếp tục theo số tiền hiện tại. */
    private void render() {
        if (binding == null) {
            return;
        }
        binding.tvDailyRemaining.setText(getString(R.string.amount_daily_remaining,
                Money.format(viewModel.dailyRemaining())));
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
        binding.tvAmountError.setText(error);
        binding.tvAmountError.setVisibility(error == null ? View.GONE : View.VISIBLE);
        binding.tvAuthInfo.setVisibility(biometric ? View.VISIBLE : View.GONE);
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

    /** Gắn ba chip số tiền nhanh (500.000 / 1.000.000 / 5.000.000). */
    private void bindQuickChips() {
        Chip[] chips = {binding.chipQuick1, binding.chipQuick2, binding.chipQuick3};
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
