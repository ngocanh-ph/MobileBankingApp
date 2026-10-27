package com.example.mobilebanking.feature.loan;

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
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Percent;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentLoanDetailBinding;
import com.example.mobilebanking.domain.model.Installment;
import com.example.mobilebanking.domain.model.LoanTerms;
import com.example.mobilebanking.domain.model.RepaymentFrequency;
import com.example.mobilebanking.domain.model.RepaymentMethod;
import com.example.mobilebanking.feature.account.ProductActionViewModel;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;

/**
 * Chi tiết khoản vay thế chấp (Figma: Chi tiết khoản vay): dư nợ, tiến độ trả, kỳ tới, lịch trả nợ (RecyclerView). "Trả
 * nợ kỳ này" đi qua màn xác thực dùng chung (Smart OTP, khuôn mặt theo BiometricRule) rồi qua pipeline giao dịch chuẩn;
 * không có khoản nào bị trừ ngầm.
 */
public class LoanDetailFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";
    private static final int COLLAPSED_ROWS = 3;

    private FragmentLoanDetailBinding binding;
    private LoanDetailViewModel viewModel;
    private ProductActionViewModel actions;
    private final LoanInstallmentAdapter adapter = new LoanInstallmentAdapter();
    private String accountNumber;
    private boolean expanded;
    private LoanDetailViewModel.State current;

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
        binding.rvSchedule.setAdapter(adapter);
        binding.sectionSchedule.setOnActionClickListener(v -> {
            expanded = !expanded;
            renderSchedule();
        });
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
        current = s;
        binding.header.setTitle(s.account.getName());
        binding.summary.tvLabel.setText(R.string.loan_principal_label);
        binding.summary.tvAmount.setText(Money.format(s.account.getBalance()));
        String method = getString(s.method == RepaymentMethod.ANNUITY ? R.string.loan_method_annuity
                : R.string.loan_method_reducing);
        Double rate = s.account.getAnnualRatePercent();
        binding.summary.tvSubtitle.setText(getString(R.string.loan_rate_line, method,
                Percent.format(rate == null ? 0 : rate)));
        binding.summary.progress.setProgress(s.progressPercent());
        binding.summary.tvFooter.setText(getString(R.string.loan_paid_progress, s.paid, s.total));

        Installment next = s.next;
        if (next == null) {
            binding.tvNextLabel.setText(R.string.loan_paid_off_label);
            binding.tvNextAmount.setText(Money.format(0));
        } else {
            binding.tvNextLabel.setText(getString(s.overdue ? R.string.loan_next_overdue_label
                    : R.string.loan_next_label, DateUtils.formatDate(next.getDueDate())));
            binding.tvNextAmount.setText(Money.format(next.getTotal()));
        }
        renderFrequency(s, next != null);
        binding.tvNextAmount.setTextColor(ContextCompat.getColor(requireContext(),
                s.overdue ? R.color.mav_text_negative : R.color.mav_text_primary));
        binding.btnPay.setVisibility(next == null ? View.GONE : View.VISIBLE);
        binding.tvNoSchedule.setVisibility(s.schedule.isEmpty() ? View.VISIBLE : View.GONE);
        binding.sectionSchedule.setVisibility(s.schedule.isEmpty() ? View.GONE : View.VISIBLE);
        renderSchedule();
    }

    /** Nhãn kỳ trả ("Mỗi tháng" hoặc "Mỗi 2 tuần") cạnh số tiền phải trả mỗi kỳ, theo kỳ trả khách và cán bộ đã chọn. */
    private void renderFrequency(@NonNull LoanDetailViewModel.State s, boolean hasNext) {
        LoanTerms terms = s.account.getLoanTerms();
        if (!hasNext || terms == null) {
            binding.tvNextFrequency.setVisibility(View.GONE);
            return;
        }
        binding.tvNextFrequency.setText(terms.getFrequency() == RepaymentFrequency.BIWEEKLY
                ? R.string.loan_frequency_biweekly : R.string.loan_frequency_monthly);
        binding.tvNextFrequency.setVisibility(View.VISIBLE);
    }

    private void renderSchedule() {
        if (current == null) {
            return;
        }
        List<Installment> all = current.schedule;
        // Thu gọn: hiện từ kỳ chưa trả sớm nhất, tối đa vài dòng; mở rộng thì hiện toàn bộ lịch
        List<Installment> shown = new ArrayList<>();
        if (expanded || all.size() <= COLLAPSED_ROWS) {
            shown.addAll(all);
        } else {
            int start = current.next == null ? Math.max(0, all.size() - COLLAPSED_ROWS) : current.next.getNo() - 1;
            start = Math.min(start, all.size() - COLLAPSED_ROWS);
            shown.addAll(all.subList(Math.max(0, start), Math.max(0, start) + COLLAPSED_ROWS));
        }
        adapter.submit(shown, current.next == null ? -1 : current.next.getNo());
        binding.sectionSchedule.setActionText(all.size() <= COLLAPSED_ROWS ? null
                : getString(expanded ? R.string.loan_see_less : R.string.loan_see_all));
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
