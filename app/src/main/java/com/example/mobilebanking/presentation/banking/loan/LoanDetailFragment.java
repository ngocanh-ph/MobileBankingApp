package com.example.mobilebanking.presentation.banking.loan;

import com.example.mobilebanking.presentation.common.component.InfoRowView;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.DateUtils;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.domain.model.banking.Percent;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentLoanDetailBinding;
import com.example.mobilebanking.databinding.ItemLoanRowBinding;
import com.example.mobilebanking.domain.rules.banking.LoanSchedulers;
import com.example.mobilebanking.domain.model.banking.Installment;
import com.example.mobilebanking.domain.model.banking.LoanTerms;
import com.example.mobilebanking.domain.model.banking.RepaymentFrequency;
import com.example.mobilebanking.presentation.banking.account.AccountCardBinder;
import com.example.mobilebanking.presentation.banking.account.ProductActionViewModel;
import com.example.mobilebanking.presentation.identity.auth.AuthRequirement;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Chi tiết khoản vay thế chấp (Figma V3: Chi tiết khoản vay): thẻ tài khoản, số tiền phải trả kỳ tới (đổi theo chip kỳ
 * trả), lãi suất, thời hạn, số tiền mỗi tháng và mỗi 2 tuần (ước tính từ cùng điều khoản vay), bảng lịch trả nợ. "Trả nợ
 * kỳ này" đi qua màn xác thực dùng chung (Smart OTP, khuôn mặt theo BiometricRule) rồi qua pipeline giao dịch chuẩn.
 */
public class LoanDetailFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";
    private static final int COLLAPSED_ROWS = 3;

    private FragmentLoanDetailBinding binding;
    private LoanDetailViewModel viewModel;
    private ProductActionViewModel actions;
    private String accountNumber;
    private boolean expanded;
    private LoanDetailViewModel.State current;
    private long monthlyPay;
    private long biweeklyPay;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoanDetailBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        accountNumber = requireArguments().getString(ARG_ACCOUNT_NUMBER, "");
        ViewModelProvider.Factory factory = ServiceLocator.viewModelFactory();
        viewModel = new ViewModelProvider(this, factory).get(LoanDetailViewModel.class);
        actions = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.loan_graph), factory).get(ProductActionViewModel.class);
        binding.tvSeeAll.setOnClickListener(v -> {
            expanded = !expanded;
            renderSchedule();
        });
        binding.chipFrequency.setOnCheckedStateChangeListener((group, ids) -> renderNextAmount());
        binding.btnPay.setOnClickListener(v -> startRepayment());
        viewModel.load(accountNumber);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@NonNull Resource<LoanDetailViewModel.State> resource) {
        if (resource.status == Resource.Status.ERROR) {
            Snackbar.make(binding.getRoot(), R.string.loan_not_found, Snackbar.LENGTH_SHORT).show();
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        LoanDetailViewModel.State s = resource.data;
        boolean first = current == null;
        current = s;
        binding.header.setTitle(getString(R.string.loan_title));
        AccountCardBinder.bind(binding.accountCard, s.account);

        LoanTerms terms = s.account.getLoanTerms();
        if (terms != null) {
            monthlyPay = estimate(terms, RepaymentFrequency.MONTHLY);
            biweeklyPay = estimate(terms, RepaymentFrequency.BIWEEKLY);
            setRow(binding.rowRate, R.string.loan_rate_label, getString(R.string.saving_rate_value,
                    Percent.format(terms.getAnnualRatePercent())));
            setRow(binding.rowTerm, R.string.loan_term_label, getString(R.string.loan_term_value, terms.getTermYears()));
            setRow(binding.rowMonthlyPay, R.string.loan_pay_monthly, "≈ " + Money.format(monthlyPay));
            setRow(binding.rowBiweeklyPay, R.string.loan_pay_biweekly, "≈ " + Money.format(biweeklyPay));
            if (first) {
                // Chip khởi đầu theo kỳ trả thật của khoản vay
                binding.chipFrequency.check(terms.getFrequency() == RepaymentFrequency.BIWEEKLY
                        ? R.id.chipBiweekly : R.id.chipMonthly);
            }
        }
        Installment next = s.next;
        binding.tvNextDue.setText(next == null ? getString(R.string.loan_no_schedule)
                : getString(R.string.loan_due_date, DateUtils.formatDate(next.getDueDate())));
        renderNextAmount();
        binding.btnPay.setVisibility(next == null ? View.GONE : View.VISIBLE);
        binding.tvNoSchedule.setVisibility(s.schedule.isEmpty() ? View.VISIBLE : View.GONE);
        binding.blockSchedule.setVisibility(s.schedule.isEmpty() ? View.GONE : View.VISIBLE);
        renderSchedule();
    }

    /** Số tiền kỳ đầu tiên của cùng khoản vay khi trả theo kỳ khác (ước tính). */
    private static long estimate(@NonNull LoanTerms terms, @NonNull RepaymentFrequency frequency) {
        LoanTerms variant = new LoanTerms(terms.getPrincipal(), terms.getAnnualRatePercent(), terms.getTermYears(),
                terms.getMethod(), frequency, terms.getStartDate());
        List<Installment> schedule = LoanSchedulers.generate(variant);
        return schedule.isEmpty() ? 0 : schedule.get(0).getTotal();
    }

    /** Số tiền phải trả kỳ tới theo chip đang chọn: đúng kỳ thật của khoản vay thì lấy kỳ tới thật, khác thì ước tính. */
    private void renderNextAmount() {
        if (current == null || binding == null) {
            return;
        }
        boolean biweekly = binding.chipFrequency.getCheckedChipId() == R.id.chipBiweekly;
        LoanTerms terms = current.account.getLoanTerms();
        boolean actual = terms != null && (terms.getFrequency() == RepaymentFrequency.BIWEEKLY) == biweekly;
        long amount = actual && current.next != null ? current.next.getTotal() : biweekly ? biweeklyPay : monthlyPay;
        binding.tvNextAmount.setText(Money.format(current.next == null && actual ? 0 : amount));
        binding.tvNextFrequency.setText(biweekly ? R.string.loan_frequency_biweekly : R.string.loan_frequency_monthly);
        binding.tvNextAmount.setTextColor(ContextCompat.getColor(requireContext(),
                current.overdue && actual ? R.color.mav_text_negative : R.color.mav_text_brand));
    }

    private void setRow(@NonNull com.example.mobilebanking.presentation.common.component.InfoRowView row, int label, @NonNull String value) {
        row.setLabel(getString(label));
        row.setValue(value);
    }

    private void renderSchedule() {
        if (current == null) {
            return;
        }
        List<Installment> all = current.schedule;
        // Thu gọn: từ kỳ chưa trả sớm nhất, vài dòng; mở rộng thì hiện toàn bộ lịch
        List<Installment> shown = new ArrayList<>();
        if (expanded || all.size() <= COLLAPSED_ROWS) {
            shown.addAll(all);
        } else {
            int start = current.next == null ? Math.max(0, all.size() - COLLAPSED_ROWS) : current.next.getNo() - 1;
            start = Math.min(start, all.size() - COLLAPSED_ROWS);
            shown.addAll(all.subList(Math.max(0, start), Math.max(0, start) + COLLAPSED_ROWS));
        }
        binding.scheduleRows.removeAllViews();
        for (Installment item : shown) {
            ItemLoanRowBinding row = ItemLoanRowBinding.inflate(getLayoutInflater(), binding.scheduleRows, false);
            row.tvNo.setText(String.valueOf(item.getNo()));
            row.tvPrincipal.setText(Money.formatMillions(item.getPrincipalPart()));
            row.tvInterest.setText(Money.formatMillions(item.getInterestPart()));
            row.tvRemaining.setText(Money.formatMillions(item.getBalanceAfter()));
            binding.scheduleRows.addView(row.getRoot());
        }
        boolean collapsible = all.size() > COLLAPSED_ROWS;
        binding.tvSeeAll.setVisibility(collapsible ? View.VISIBLE : View.GONE);
        binding.tvSeeAll.setText(expanded ? R.string.loan_see_less : R.string.loan_see_all);
    }

    private void startRepayment() {
        if (!actions.prepareRepayment(accountNumber)) {
            Snackbar.make(binding.getRoot(), R.string.loan_not_found, Snackbar.LENGTH_SHORT).show();
            return;
        }
        AuthRequirement requirement = actions.authRequirement();
        if (requirement == null) {
            return;
        }
        actions.beginAuthentication();
        NavHostFragment.findNavController(this).navigate(requirement.biometric
                ? R.id.action_loan_to_face : R.id.action_loan_to_smart_otp);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
