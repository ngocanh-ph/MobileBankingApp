package com.example.mobilebanking.presentation.feature.officer.account;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.databinding.FragmentOpenAccountBinding;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.rules.SavingInterestRule;
import com.example.mobilebanking.presentation.common.util.ButtonLoading;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Mở tài khoản cho khách đã eKYC (Figma: Mở tài khoản): chọn khách, loại tài khoản (thanh toán, tiết kiệm có kỳ hạn
 * với lãi suất từ InterestRateRepository, hoặc chuyển sang lập khoản vay) và số tiền ban đầu. Tiết kiệm hiện lãi
 * ước tính theo công thức lãi = tiền gửi x lãi suất x số ngày / 365.
 */
public class OpenAccountFragment extends OfficerFragment {

    private static final int MAX_AMOUNT_DIGITS = 13;

    private FragmentOpenAccountBinding binding;
    private OfficerViewModel viewModel;
    private long amount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOpenAccountBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();

        binding.optionChecking.setContent(R.drawable.ic_wallet, R.string.open_type_checking,
                R.string.open_type_checking_sub);
        binding.optionSaving.setContent(R.drawable.ic_trending_up, R.string.open_type_saving,
                R.string.open_type_saving_sub);
        binding.optionMortgage.setContent(R.drawable.ic_building, R.string.open_type_mortgage,
                R.string.open_type_mortgage_sub);
        binding.optionChecking.setOnClickListener(v -> viewModel.setOpenType(AccountType.CHECKING));
        binding.optionSaving.setOnClickListener(v -> viewModel.setOpenType(AccountType.SAVING));
        binding.optionMortgage.setOnClickListener(v -> viewModel.setOpenType(AccountType.MORTGAGE));
        binding.cardCustomer.setOnClickListener(v -> pickCustomer());

        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            binding.tilAmount.setError(null);
            renderEstimate();
        }));
        binding.chipTerms.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                Chip chip = group.findViewById(checkedIds.get(0));
                if (chip != null && chip.getTag() instanceof Integer) {
                    viewModel.setTermMonths((Integer) chip.getTag());
                }
            }
        });
        binding.btnSubmit.setOnClickListener(v -> submit());

        viewModel.getSelectedCustomer().observe(getViewLifecycleOwner(), binding.cardCustomer::bind);
        viewModel.getOpenType().observe(getViewLifecycleOwner(), type -> renderType());
        viewModel.getRates().observe(getViewLifecycleOwner(), rates -> renderTerms());
        viewModel.getTermMonths().observe(getViewLifecycleOwner(), months -> {
            renderHelper();
            renderEstimate();
        });
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy ->
                ButtonLoading.set(binding.btnSubmit, Boolean.TRUE.equals(busy), currentSubmitText(),
                        R.string.officer_processing));
        viewModel.getSubmitEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerViewModel.SubmitResult result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            if (result.summary != null) {
                NavHostFragment.findNavController(this).navigate(R.id.action_open_account_to_success);
            } else if (result.error != null) {
                MavToast.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
            }
        });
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

    private int currentSubmitText() {
        return viewModel.getOpenType().getValue() == AccountType.MORTGAGE
                ? R.string.open_continue_loan : R.string.open_submit;
    }

    /** Hiện đúng ô theo loại: thanh toán chỉ có số tiền, tiết kiệm thêm kỳ hạn và lãi ước tính, vay thì sang màn vay. */
    private void renderType() {
        AccountType type = viewModel.getOpenType().getValue();
        binding.optionChecking.setOptionSelected(type == AccountType.CHECKING);
        binding.optionSaving.setOptionSelected(type == AccountType.SAVING);
        binding.optionMortgage.setOptionSelected(type == AccountType.MORTGAGE);
        boolean saving = type == AccountType.SAVING;
        binding.scrollTerms.setVisibility(saving ? View.VISIBLE : View.GONE);
        binding.amountBlock.setVisibility(type == AccountType.MORTGAGE ? View.GONE : View.VISIBLE);
        binding.tvAmountLabel.setText(saving ? R.string.open_amount_label_saving : R.string.open_amount_label_checking);
        binding.btnSubmit.setText(currentSubmitText());
        renderHelper();
        renderEstimate();
    }

    /** Tạo chip kỳ hạn từ danh sách lãi suất của InterestRateRepository. */
    private void renderTerms() {
        List<InterestRate> rates = viewModel.getRates().getValue();
        Integer selected = viewModel.getTermMonths().getValue();
        if (rates == null || binding == null) {
            return;
        }
        binding.chipTerms.removeAllViews();
        for (InterestRate rate : rates) {
            if (rate.getTermMonths() <= 0) {
                continue; // "Không kỳ hạn" chỉ để chỉnh lãi suất, chưa mở được sổ loại này (BACKLOG #64)
            }
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipTerms, false);
            chip.setId(View.generateViewId());
            chip.setTag(rate.getTermMonths());
            chip.setText(getString(R.string.open_term_months, rate.getTermMonths()));
            chip.setChecked(selected != null && selected == rate.getTermMonths());
            binding.chipTerms.addView(chip);
        }
    }

    private void renderHelper() {
        if (binding == null) {
            return;
        }
        if (viewModel.getOpenType().getValue() == AccountType.SAVING) {
            InterestRate rate = viewModel.selectedRate();
            binding.tilAmount.setHelperText(rate == null ? getString(R.string.open_error_no_rate)
                    : getString(R.string.open_amount_helper_saving, Percent.format(rate.getAnnualRatePercent()),
                    Money.format(SavingInterestRule.MIN_DEPOSIT)));
        } else {
            binding.tilAmount.setHelperText(getString(R.string.open_amount_helper_checking));
        }
    }

    /** Lãi ước tính = tiền gửi x lãi suất x số ngày / 365, tính từ hôm nay đến ngày đáo hạn. */
    private void renderEstimate() {
        if (binding == null) {
            return;
        }
        InterestRate rate = viewModel.selectedRate();
        Integer months = viewModel.getTermMonths().getValue();
        boolean show = viewModel.getOpenType().getValue() == AccountType.SAVING && rate != null && months != null
                && amount >= SavingInterestRule.MIN_DEPOSIT;
        binding.tvEstimate.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            long interest = SavingInterestRule.interestForTerm(amount, rate.getAnnualRatePercent(),
                    viewModel.today(), months);
            long perMonth = SavingInterestRule.estimatedPerMonth(amount, rate.getAnnualRatePercent(),
                    viewModel.today(), months);
            binding.tvEstimate.setText(getString(R.string.open_estimate, Money.format(interest), months,
                    Money.format(perMonth)));
        }
    }

    private void submit() {
        hideKeyboard();
        if (viewModel.getSelectedCustomer().getValue() == null) {
            MavToast.make(binding.getRoot(), R.string.officer_error_no_customer, Snackbar.LENGTH_SHORT).show();
            return;
        }
        AccountType type = viewModel.getOpenType().getValue();
        if (type == AccountType.MORTGAGE) {
            NavHostFragment.findNavController(this).navigate(R.id.action_open_account_to_mortgage);
            return;
        }
        if (type == AccountType.SAVING) {
            if (amount < SavingInterestRule.MIN_DEPOSIT) {
                binding.tilAmount.setError(getString(R.string.open_error_min_deposit,
                        Money.format(SavingInterestRule.MIN_DEPOSIT)));
                return;
            }
            if (viewModel.selectedRate() == null) {
                binding.tilAmount.setError(getString(R.string.open_error_no_rate));
                return;
            }
        }
        viewModel.openAccount(amount);
    }
}
