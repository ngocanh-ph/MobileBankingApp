package com.example.mobilebanking.presentation.feature.officer.account;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.databinding.FragmentMortgageBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.rules.LoanInputRule;
import com.example.mobilebanking.domain.rules.ValidationError;
import com.example.mobilebanking.presentation.common.dialog.ListPickerDialog;
import com.example.mobilebanking.presentation.common.util.ButtonLoading;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.MoneyWords;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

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

        updateMethodHint(viewModel.getMethod().getValue() == RepaymentMethod.ANNUITY);
        binding.chipMethod.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) {
                boolean annuity = ids.get(0) == R.id.chipAnnuity;
                viewModel.setMethod(annuity ? RepaymentMethod.ANNUITY : RepaymentMethod.REDUCING_BALANCE);
                updateMethodHint(annuity);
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
            setPrincipalError(null);
            binding.tvPrincipalWords.setText(value > 0 ? MoneyWords.toWords(value)
                    : getString(R.string.mortgage_principal_words_empty));
            recompute();
        }));
        binding.chipQuick100.setOnClickListener(v -> fillPrincipal(100_000_000L));
        binding.chipQuick500.setOnClickListener(v -> fillPrincipal(500_000_000L));
        binding.chipQuick1000.setOnClickListener(v -> fillPrincipal(1_000_000_000L));
        binding.chipYears5.setOnClickListener(v -> fillYears(5));
        binding.chipYears10.setOnClickListener(v -> fillYears(10));
        binding.chipYears15.setOnClickListener(v -> fillYears(15));
        binding.chipYears20.setOnClickListener(v -> fillYears(20));
        binding.etYears.addTextChangedListener(new SimpleWatcher(() -> {
            binding.tilYears.setError(null);
            syncYearsChips(years());
            recompute();
        }));
        binding.etRate.addTextChangedListener(new SimpleWatcher(() -> {
            binding.tilRate.setError(null);
            recompute();
        }));

        binding.cardCustomer.setOnClickListener(v -> pickCustomer());
        binding.etRepay.setOnClickListener(v -> pickRepayAccount());
        binding.tilRepay.setEndIconOnClickListener(v -> pickRepayAccount());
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
            boolean has = preview != null;
            binding.tvSummaryHint.setVisibility(has ? View.GONE : View.VISIBLE);
            binding.groupSummaryDetail.setVisibility(has ? View.VISIBLE : View.GONE);
            if (has) {
                binding.tvFirstPayment.setText(Money.format(preview.firstPayment));
                binding.tvTotalInterest.setText(Money.format(preview.totalInterest));
                binding.tvTotalPayable.setText(Money.format(principal + preview.totalInterest));
            } else {
                binding.tvFirstPayment.setText(R.string.mortgage_first_payment_placeholder);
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
                MavToast.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
            }
        });
        recompute();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Mở màn "Chọn khách hàng" (tìm theo tên, CIF, CCCD, số điện thoại); chọn xong quay lại màn này. */
    private void pickCustomer() {
        android.os.Bundle args = new android.os.Bundle();
        args.putBoolean("pick", true);
        NavHostFragment.findNavController(this).navigate(R.id.customerLookupFragment, args);
    }

    private void pickRepayAccount() {
        List<Account> candidates = viewModel.getRepayCandidates().getValue();
        if (viewModel.getSelectedCustomer().getValue() == null) {
            MavToast.make(binding.getRoot(), R.string.officer_error_no_customer, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (candidates == null || candidates.isEmpty()) {
            MavToast.make(binding.getRoot(), R.string.mortgage_repay_none, Snackbar.LENGTH_LONG).show();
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

    private void updateMethodHint(boolean annuity) {
        binding.tvMethodHint.setText(annuity ? R.string.mortgage_method_hint_annuity
                : R.string.mortgage_method_hint_reducing);
    }

    private void setPrincipalError(@Nullable String message) {
        binding.tvPrincipalError.setText(message);
        binding.tvPrincipalError.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }

    /** Chip gợi ý: điền số tiền vào ô, MoneyTextWatcher tự định dạng và cập nhật ước tính. */
    private void fillPrincipal(long amount) {
        binding.etPrincipal.setText(Money.formatPlain(amount));
        binding.etPrincipal.setSelection(binding.etPrincipal.length());
    }

    private void fillYears(int years) {
        binding.etYears.setText(String.valueOf(years));
    }

    /** Chip kỳ hạn sáng theo số năm đang nhập; số năm khác 5/10/15/20 thì bỏ chọn hết. */
    private void syncYearsChips(int years) {
        switch (years) {
            case 5:
                binding.chipYears5.setChecked(true);
                break;
            case 10:
                binding.chipYears10.setChecked(true);
                break;
            case 15:
                binding.chipYears15.setChecked(true);
                break;
            case 20:
                binding.chipYears20.setChecked(true);
                break;
            default:
                binding.chipYears.clearCheck();
                break;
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
            MavToast.make(binding.getRoot(), R.string.officer_error_no_customer, Snackbar.LENGTH_SHORT).show();
            return;
        }
        OfficerViewModel.LoanFormErrors errors = viewModel.validateLoan(principal, years(), rate());
        setPrincipalError(principalMessage(errors.principal));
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
