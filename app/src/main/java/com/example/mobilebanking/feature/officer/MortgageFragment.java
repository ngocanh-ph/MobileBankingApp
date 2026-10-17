package com.example.mobilebanking.feature.officer;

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
import com.example.mobilebanking.core.Percent;
import com.example.mobilebanking.core.ui.ButtonLoading;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentMortgageBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.RepaymentFrequency;
import com.example.mobilebanking.domain.model.RepaymentMethod;
import com.example.mobilebanking.domain.rules.LoanInputRule;
import com.example.mobilebanking.domain.rules.ValidationError;
import com.example.mobilebanking.ui.dialog.ListPickerDialog;
import com.example.mobilebanking.ui.util.MoneyTextWatcher;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Lập khoản vay thế chấp (Figma: Tạo khoản vay thế chấp): chọn khách, phương pháp (giảm dần hoặc niên kim), kỳ trả
 * (tháng hoặc 2 tuần), số tiền, kỳ hạn, lãi suất và tài khoản trả nợ. Số tiền kỳ đầu và tổng lãi cập nhật ngay khi
 * nhập; có thể xem cả bảng lịch trả nợ trước khi giải ngân.
 */
public class MortgageFragment extends OfficerFragment {

    private static final int MAX_PRINCIPAL_DIGITS = 12;

    private FragmentMortgageBinding binding;
    private OfficerViewModel viewModel;
    private long principal;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMortgageBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();

        // Khôi phục lựa chọn đang giữ trong ViewModel (quay lại từ màn lịch trả nợ, xoay màn hình)
        binding.chipMethod.check(viewModel.getMethod().getValue() == RepaymentMethod.ANNUITY
                ? R.id.chipAnnuity : R.id.chipReducing);
        binding.chipFrequency.check(viewModel.getFrequency().getValue() == RepaymentFrequency.BIWEEKLY
                ? R.id.chipBiweekly : R.id.chipMonthly);

        binding.chipMethod.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                viewModel.setMethod(ids.get(0) == R.id.chipAnnuity
                        ? RepaymentMethod.ANNUITY : RepaymentMethod.REDUCING_BALANCE);
                recompute();
            }
        });
        binding.chipFrequency.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                viewModel.setFrequency(ids.get(0) == R.id.chipBiweekly
                        ? RepaymentFrequency.BIWEEKLY : RepaymentFrequency.MONTHLY);
                recompute();
            }
        });

        binding.etPrincipal.addTextChangedListener(new MoneyTextWatcher(MAX_PRINCIPAL_DIGITS, value -> {
            principal = value;
            binding.tilPrincipal.setError(null);
            recompute();
        }));
        binding.etYears.addTextChangedListener(new SimpleWatcher(() -> {
            binding.tilYears.setError(null);
            recompute();
        }));
        binding.etRate.addTextChangedListener(new SimpleWatcher(() -> {
            binding.tilRate.setError(null);
            recompute();
        }));

        binding.cardCustomer.setOnClickListener(v -> pickCustomer());
        binding.etRepay.setOnClickListener(v -> pickRepayAccount());
        binding.tilRepay.setEndIconOnClickListener(v -> pickRepayAccount());
        binding.btnSchedule.setOnClickListener(v -> {
            if (viewModel.getLoanPreview().getValue() == null) {
                Snackbar.make(binding.getRoot(), R.string.schedule_empty, Snackbar.LENGTH_SHORT).show();
            } else {
                NavHostFragment.findNavController(this).navigate(R.id.action_mortgage_to_schedule);
            }
        });
        binding.btnSubmit.setOnClickListener(v -> submit());

        viewModel.getSelectedCustomer().observe(getViewLifecycleOwner(), customer -> {
            binding.cardCustomer.bind(customer);
            binding.tilRepay.setError(null);
        });
        viewModel.getRepayCandidates().observe(getViewLifecycleOwner(), this::onRepayCandidates);
        viewModel.getRepayAccount().observe(getViewLifecycleOwner(), account -> binding.etRepay.setText(
                account == null ? "" : getString(R.string.mortgage_repay_option, account.getFormattedNumber(),
                        Money.format(account.getBalance()))));
        viewModel.getLoanPreview().observe(getViewLifecycleOwner(), preview -> {
            if (preview == null) {
                binding.tvFirstPayment.setText(R.string.mortgage_first_payment_empty);
                binding.tvTotalInterest.setText("");
            } else {
                binding.tvFirstPayment.setText(Money.format(preview.firstPayment));
                binding.tvTotalInterest.setText(Money.format(preview.totalInterest));
            }
        });
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy ->
                ButtonLoading.set(binding.btnSubmit, Boolean.TRUE.equals(busy), R.string.mortgage_submit,
                        R.string.officer_processing));
        viewModel.getSubmitEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerViewModel.SubmitResult result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            if (result.summary != null) {
                NavHostFragment.findNavController(this).navigate(R.id.action_mortgage_to_success);
            } else if (result.error != null) {
                Snackbar.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
            }
        });
        recompute();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void pickCustomer() {
        List<Customer> customers = viewModel.getEligibleCustomers().getValue();
        if (customers == null || customers.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.officer_pick_customer_empty, Snackbar.LENGTH_SHORT).show();
            return;
        }
        pickCustomer(customers, viewModel);
    }

    private void pickRepayAccount() {
        List<Account> candidates = viewModel.getRepayCandidates().getValue();
        if (viewModel.getSelectedCustomer().getValue() == null) {
            Snackbar.make(binding.getRoot(), R.string.officer_error_no_customer, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (candidates == null || candidates.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.mortgage_repay_none, Snackbar.LENGTH_LONG).show();
            return;
        }
        List<String> labels = new ArrayList<>();
        for (Account account : candidates) {
            labels.add(getString(R.string.mortgage_repay_option, account.getFormattedNumber(),
                    Money.format(account.getBalance())));
        }
        ListPickerDialog.show(requireContext(), R.string.mortgage_repay_label,
                labels, index -> viewModel.setRepayAccount(candidates.get(index)));
    }

    /** Khách đổi thì tài khoản trả nợ phải thuộc khách đó: tự chọn tài khoản đầu tiên, nếu không có thì báo. */
    private void onRepayCandidates(@Nullable List<Account> candidates) {
        if (binding == null) {
            return;
        }
        boolean none = viewModel.getSelectedCustomer().getValue() != null
                && (candidates == null || candidates.isEmpty());
        binding.tilRepay.setHelperText(none ? getString(R.string.mortgage_repay_none) : null);
        Account current = viewModel.getRepayAccount().getValue();
        boolean stillValid = false;
        if (current != null && candidates != null) {
            for (Account account : candidates) {
                if (account.getNumber().equals(current.getNumber())) {
                    stillValid = true;
                    break;
                }
            }
        }
        if (!stillValid) {
            viewModel.setRepayAccount(candidates == null || candidates.isEmpty() ? null : candidates.get(0));
        }
    }

    private int years() {
        String text = textOf(binding.etYears).trim();
        if (text.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private double rate() {
        return Percent.parse(textOf(binding.etRate));
    }

    private void recompute() {
        if (binding != null) {
            viewModel.updateLoanPreview(principal, years(), rate());
        }
    }

    private void submit() {
        hideKeyboard();
        if (viewModel.getSelectedCustomer().getValue() == null) {
            Snackbar.make(binding.getRoot(), R.string.officer_error_no_customer, Snackbar.LENGTH_SHORT).show();
            return;
        }
        OfficerViewModel.LoanFormErrors errors = viewModel.validateLoan(principal, years(), rate());
        binding.tilPrincipal.setError(principalMessage(errors.principal));
        binding.tilYears.setError(yearsMessage(errors.years));
        binding.tilRate.setError(rateMessage(errors.rate));
        if (errors.hasErrors()) {
            return;
        }
        if (viewModel.getRepayAccount().getValue() == null) {
            binding.tilRepay.setError(getString(R.string.mortgage_error_no_repay));
            return;
        }
        binding.tilRepay.setError(null);
        viewModel.createLoan();
    }

    @Nullable
    private String principalMessage(@Nullable ValidationError error) {
        if (error == null) {
            return null;
        }
        return error == ValidationError.EMPTY ? getString(R.string.mortgage_error_principal_empty)
                : getString(R.string.mortgage_error_principal_range, Money.format(LoanInputRule.MIN_PRINCIPAL),
                Money.format(LoanInputRule.MAX_PRINCIPAL));
    }

    @Nullable
    private String yearsMessage(@Nullable ValidationError error) {
        if (error == null) {
            return null;
        }
        return error == ValidationError.EMPTY ? getString(R.string.mortgage_error_years_empty)
                : getString(R.string.mortgage_error_years_range, LoanInputRule.MIN_YEARS, LoanInputRule.MAX_YEARS);
    }

    @Nullable
    private String rateMessage(@Nullable ValidationError error) {
        if (error == null) {
            return null;
        }
        return error == ValidationError.EMPTY ? getString(R.string.mortgage_error_rate_empty)
                : getString(R.string.mortgage_error_rate_range, Percent.format(LoanInputRule.MAX_RATE_PERCENT));
    }

    /** Gọi một hành động mỗi khi chữ trong ô thay đổi. */
    private static final class SimpleWatcher implements TextWatcher {
        private final Runnable onChanged;

        SimpleWatcher(@NonNull Runnable onChanged) {
            this.onChanged = onChanged;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
        }

        @Override
        public void afterTextChanged(Editable s) {
            onChanged.run();
        }
    }
}
