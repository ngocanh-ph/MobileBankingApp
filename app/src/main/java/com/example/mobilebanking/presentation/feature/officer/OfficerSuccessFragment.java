package com.example.mobilebanking.presentation.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.databinding.FragmentOfficerSuccessBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.loan.LoanTerms;
import com.example.mobilebanking.domain.model.loan.RepaymentFrequency;
import com.example.mobilebanking.domain.model.loan.RepaymentMethod;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.presentation.common.component.InfoRowView;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;

/**
 * Kết quả thao tác của cán bộ (Figma: Tạo khách hàng thành công): tóm tắt khách hàng, tài khoản hoặc khoản vay vừa
 * tạo. Với khách mới có mật khẩu tạm để đưa cho khách (có FLAG_SECURE vì màn hiển thị mật khẩu); nút về Tổng quan.
 */
public class OfficerSuccessFragment extends OfficerFragment {

    private FragmentOfficerSuccessBinding binding;
    private OfficerViewModel viewModel;
    private boolean secure;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOfficerSuccessBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();
        binding.btnHome.setOnClickListener(v -> goHome());
        // Quay lại ở màn kết quả về Tổng quan, không quay lại form đã gửi
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        goHome();
                    }
                });
        viewModel.getSummary().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onStart() {
        super.onStart();
        if (secure) {
            SecureWindow.enable(requireActivity());
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        SecureWindow.disable(requireActivity());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void goHome() {
        viewModel.resetCustomerFlow();
        NavHostFragment.findNavController(this).popBackStack(R.id.officerHomeFragment, false);
    }

    private void render(@Nullable OfficerViewModel.Summary summary) {
        if (summary == null || binding == null) {
            return;
        }
        binding.rowsContainer.removeAllViews();
        Customer customer = summary.customer;
        addRow(R.string.officer_success_customer, customer.getFullName());
        switch (summary.kind) {
            case CUSTOMER:
                binding.tvTitle.setText(R.string.officer_success_customer_title);
                binding.tvBody.setText(R.string.officer_success_customer_body);
                addRow(R.string.officer_success_cif, customer.getCif());
                addRow(R.string.officer_success_login, customer.getPhone());
                addRow(R.string.officer_success_temp_password, summary.tempPassword == null ? "" : summary.tempPassword);
                addRow(R.string.officer_success_cccd, getString(R.string.officer_success_cccd_verified));
                addRow(R.string.officer_success_checking, summary.account == null
                        ? getString(R.string.officer_success_checking_none) : summary.account.getFormattedNumber());
                addRow(R.string.officer_success_face, getString(summary.faceEnrolled
                        ? R.string.officer_success_face_enrolled : R.string.officer_success_face_self));
                binding.btnOpenAccount.setVisibility(View.VISIBLE);
                binding.btnOpenAccount.setOnClickListener(v -> {
                    viewModel.selectCustomerByUid(customer.getUid());
                    NavHostFragment.findNavController(this).navigate(R.id.action_success_to_open_account);
                });
                // Sinh trắc học là tùy chọn sau khi tạo khách: chưa có khuôn mặt thì cho chọn cách đăng ký
                binding.btnFaceEnroll.setVisibility(summary.faceEnrolled ? View.GONE : View.VISIBLE);
                binding.btnFaceEnroll.setOnClickListener(v -> {
                    viewModel.selectCustomerByUid(customer.getUid());
                    NavHostFragment.findNavController(this).navigate(R.id.action_success_to_face_method);
                });
                secure = true;
                SecureWindow.enable(requireActivity());
                break;
            case ACCOUNT:
                binding.tvTitle.setText(R.string.officer_success_account_title);
                binding.tvBody.setVisibility(View.GONE);
                bindAccount(summary.account);
                binding.btnOpenAccount.setVisibility(View.GONE);
                binding.btnFaceEnroll.setVisibility(View.GONE);
                break;
            default:
                binding.tvTitle.setText(R.string.officer_success_loan_title);
                binding.tvBody.setText(R.string.officer_success_loan_body);
                bindLoan(summary.account);
                binding.btnOpenAccount.setVisibility(View.GONE);
                binding.btnFaceEnroll.setVisibility(View.GONE);
                break;
        }
    }

    private void bindAccount(@Nullable Account account) {
        if (account == null) {
            return;
        }
        boolean saving = account.getType() == AccountType.SAVING;
        addRow(R.string.officer_success_account_type, getString(saving
                ? R.string.officer_account_type_saving : R.string.officer_account_type_checking));
        addRow(R.string.officer_success_account_number, account.getFormattedNumber());
        addRow(R.string.officer_success_amount, Money.format(account.getBalance()));
        if (saving && account.getTermMonths() != null && account.getAnnualRatePercent() != null) {
            addRow(R.string.officer_success_term, getString(R.string.officer_term_months, account.getTermMonths()));
            addRow(R.string.officer_success_rate, getString(R.string.officer_rate_value, Percent.format(account.getAnnualRatePercent())));
        }
    }

    private void bindLoan(@Nullable Account account) {
        if (account == null) {
            return;
        }
        addRow(R.string.officer_success_loan_number, account.getFormattedNumber());
        addRow(R.string.officer_success_loan_amount, Money.format(account.getBalance()));
        LoanTerms terms = account.getLoanTerms();
        if (terms != null) {
            addRow(R.string.officer_success_rate, getString(R.string.officer_rate_value, Percent.format(terms.getAnnualRatePercent())));
            addRow(R.string.officer_success_loan_term, getString(R.string.officer_term_years, terms.getTermYears()));
            addRow(R.string.officer_success_loan_method, getString(terms.getMethod() == RepaymentMethod.ANNUITY
                    ? R.string.mortgage_method_annuity : R.string.mortgage_method_reducing));
            addRow(R.string.officer_success_loan_frequency, getString(
                    terms.getFrequency() == RepaymentFrequency.BIWEEKLY
                            ? R.string.mortgage_frequency_biweekly : R.string.mortgage_frequency_monthly));
        }
        if (account.getNextDueAmount() != null && account.getNextDueDate() != null) {
            addRow(R.string.officer_success_loan_first, getString(R.string.officer_first_payment_value,
                    Money.format(account.getNextDueAmount()), DateUtils.formatDate(account.getNextDueDate())));
        }
        if (account.getRepayAccount() != null) {
            addRow(R.string.officer_success_loan_repay,
                    AccountNumberRule.format(account.getRepayAccount()));
        }
    }

    private void addRow(@StringRes int label, @NonNull String value) {
        InfoRowView row = new InfoRowView(requireContext());
        row.setLabel(getString(label));
        row.setValue(value);
        binding.rowsContainer.addView(row, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }
}
