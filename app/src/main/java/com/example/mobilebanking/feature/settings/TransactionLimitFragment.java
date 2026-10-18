package com.example.mobilebanking.feature.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentTransactionLimitBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Policy;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.rules.LimitPolicy;
import com.example.mobilebanking.ui.dialog.ListPickerDialog;
import com.example.mobilebanking.ui.util.MoneyTextWatcher;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Hạn mức giao dịch (Figma: Hạn mức giao dịch): mức đã dùng trong ngày, ngưỡng xác thực khuôn mặt và ô đặt hạn mức tối
 * đa cho từng tài khoản (mỗi giao dịch và mỗi ngày, không vượt chính sách ngân hàng). Cập nhật cần Smart OTP.
 */
public class TransactionLimitFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";
    private static final int MAX_DIGITS = 11;

    private FragmentTransactionLimitBinding binding;
    private TransactionLimitViewModel viewModel;
    private SettingsActionViewModel actions;
    private long perTxn;
    private long daily;
    private String shownAccount = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransactionLimitBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ViewModelProvider.Factory factory = ServiceLocator.viewModelFactory();
        viewModel = new ViewModelProvider(this, factory).get(TransactionLimitViewModel.class);
        actions = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.settings_graph), factory).get(SettingsActionViewModel.class);

        String arg = requireArguments().getString(ARG_ACCOUNT_NUMBER, "");
        viewModel.select(arg.isEmpty() ? actions.getLastAccountNumber() : arg);

        binding.etPerTxn.addTextChangedListener(new MoneyTextWatcher(MAX_DIGITS, value -> {
            perTxn = value;
            binding.tilPerTxn.setError(null);
        }));
        binding.etDaily.addTextChangedListener(new MoneyTextWatcher(MAX_DIGITS, value -> {
            daily = value;
            binding.tilDaily.setError(null);
        }));
        binding.cardAccount.setOnClickListener(v -> pickAccount());
        binding.btnSubmit.setOnClickListener(v -> submit());

        viewModel.getSelected().observe(getViewLifecycleOwner(), this::renderAccount);
        viewModel.getPolicy().observe(getViewLifecycleOwner(), this::renderPolicy);
        actions.getNotice().observe(getViewLifecycleOwner(), event -> {
            Boolean ok = event.getContentIfNotHandled();
            if (ok != null) {
                Snackbar.make(binding.getRoot(), ok ? R.string.lim_done : R.string.lim_failed,
                        Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void renderAccount(@Nullable Account account) {
        if (account == null) {
            binding.tvAccountName.setText(R.string.lim_no_account);
            binding.tvAccountNumber.setText("");
            binding.btnSubmit.setEnabled(false);
            return;
        }
        binding.btnSubmit.setEnabled(true);
        binding.tvAccountName.setText(account.getName());
        binding.tvAccountNumber.setText(AccountNumberRule.format(account.getNumber()));
        long used = account.getEffectiveDailyUsed(viewModel.today());
        long remaining = account.getDailyRemaining(viewModel.today());
        binding.tvDailyLimit.setText(Money.format(account.getDailyLimit()));
        binding.usedBar.setProgress(account.getDailyLimit() == 0 ? 0
                : (int) Math.min(100, used * 100 / account.getDailyLimit()));
        binding.tvUsed.setText(getString(R.string.lim_used, Money.format(used), Money.format(remaining)));
        // Điền sẵn hạn mức hiện tại khi đổi sang tài khoản khác (không ghi đè khi đang gõ)
        if (!account.getNumber().equals(shownAccount)) {
            shownAccount = account.getNumber();
            binding.etPerTxn.setText(Money.formatPlain(account.getPerTxnLimit()));
            binding.etDaily.setText(Money.formatPlain(account.getDailyLimit()));
        }
    }

    private void renderPolicy(@Nullable Resource<Policy> resource) {
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        Policy policy = resource.data;
        binding.tvFaceThreshold.setText(Money.format(policy.getBiometricPerTxn()));
        binding.tilPerTxn.setHelperText(getString(R.string.lim_range_helper, Money.format(LimitPolicy.MIN_LIMIT),
                Money.format(policy.getDefaultPerTxnLimit())));
        binding.tilDaily.setHelperText(getString(R.string.lim_range_helper, Money.format(LimitPolicy.MIN_LIMIT),
                Money.format(policy.getDefaultDailyLimit())));
    }

    private void pickAccount() {
        List<Account> accounts = viewModel.getAccounts().getValue();
        if (accounts == null || accounts.size() < 2) {
            return;
        }
        List<String> labels = new ArrayList<>();
        for (Account account : accounts) {
            labels.add(account.getName() + " · " + AccountNumberRule.format(account.getNumber()));
        }
        ListPickerDialog.show(requireContext(), R.string.lim_pick_account, labels,
                index -> viewModel.select(accounts.get(index).getNumber()));
    }

    private void submit() {
        FormUtils.hideKeyboard(requireActivity());
        Account account = viewModel.getSelected().getValue();
        Resource<Policy> policyResource = viewModel.getPolicy().getValue();
        if (account == null || policyResource == null || policyResource.data == null) {
            return;
        }
        Policy policy = policyResource.data;
        LimitPolicy.Error error = LimitPolicy.validate(perTxn, daily, policy);
        if (error != null) {
            showError(error, policy);
            return;
        }
        actions.prepareLimits(account.getNumber(), perTxn, daily);
        NavHostFragment.findNavController(this).navigate(R.id.action_limit_to_smart_otp);
    }

    private void showError(@NonNull LimitPolicy.Error error, @NonNull Policy policy) {
        switch (error) {
            case NOT_POSITIVE:
                binding.tilPerTxn.setError(perTxn <= 0 ? getString(R.string.lim_err_positive) : null);
                binding.tilDaily.setError(daily <= 0 ? getString(R.string.lim_err_positive) : null);
                break;
            case BELOW_MINIMUM:
                binding.tilPerTxn.setError(perTxn < LimitPolicy.MIN_LIMIT
                        ? getString(R.string.lim_err_min, Money.format(LimitPolicy.MIN_LIMIT)) : null);
                binding.tilDaily.setError(daily < LimitPolicy.MIN_LIMIT
                        ? getString(R.string.lim_err_min, Money.format(LimitPolicy.MIN_LIMIT)) : null);
                break;
            case EXCEEDS_POLICY_PER_TXN:
                binding.tilPerTxn.setError(getString(R.string.lim_err_policy_txn,
                        Money.format(policy.getDefaultPerTxnLimit())));
                break;
            case EXCEEDS_POLICY_DAILY:
                binding.tilDaily.setError(getString(R.string.lim_err_policy_daily,
                        Money.format(policy.getDefaultDailyLimit())));
                break;
            default:
                binding.tilPerTxn.setError(getString(R.string.lim_err_txn_above_daily));
                break;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
