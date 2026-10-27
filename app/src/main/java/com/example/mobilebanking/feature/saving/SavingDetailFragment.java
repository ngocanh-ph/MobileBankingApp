package com.example.mobilebanking.feature.saving;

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
import com.example.mobilebanking.databinding.FragmentSavingDetailBinding;
import com.example.mobilebanking.databinding.ItemSavingMonthBinding;
import com.example.mobilebanking.domain.rules.MonthlyInterestSchedule;
import com.example.mobilebanking.feature.account.ProductActionViewModel;
import com.example.mobilebanking.feature.authstep.AuthRequirement;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * Chi tiết sổ tiết kiệm (Figma: Chi tiết tiết kiệm): số tiền gốc, lãi suất, tiến độ tới ngày đáo hạn, ngày gửi và
 * đáo hạn, lãi ước tính mỗi tháng, bảng lãi theo tháng (lãi trong tháng và lãi tích lũy), lãi dự kiến và tổng nhận khi
 * đáo hạn (tính từ công thức). "Tất toán trước hạn" đi
 * qua Smart OTP (và khuôn mặt theo BiometricRule) rồi qua pipeline giao dịch chuẩn.
 */
public class SavingDetailFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";

    private FragmentSavingDetailBinding binding;
    private SavingDetailViewModel viewModel;
    private ProductActionViewModel actions;
    private String accountNumber;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSavingDetailBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        accountNumber = requireArguments().getString(ARG_ACCOUNT_NUMBER, "");
        ViewModelProvider.Factory factory = ServiceLocator.viewModelFactory();
        viewModel = new ViewModelProvider(this, factory).get(SavingDetailViewModel.class);
        actions = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.saving_graph), factory).get(ProductActionViewModel.class);
        viewModel.load(accountNumber);
        binding.btnEarly.setOnClickListener(v -> confirmEarly());
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@NonNull Resource<SavingDetailViewModel.State> resource) {
        if (resource.status == Resource.Status.ERROR) {
            Snackbar.make(binding.getRoot(), R.string.saving_not_found, Snackbar.LENGTH_SHORT).show();
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        if (resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        SavingDetailViewModel.State s = resource.data;
        binding.header.setTitle(s.account.getName());
        binding.summary.tvLabel.setText(R.string.saving_principal_label);
        binding.summary.tvAmount.setText(Money.format(s.principal));
        binding.summary.tvSubtitle.setText(getString(R.string.saving_rate_line, Percent.format(s.annualRatePercent)));
        binding.summary.progress.setProgress(s.progressPercent);
        String maturityText = DateUtils.formatDate(s.maturity);
        if (s.settled) {
            binding.summary.tvFooter.setText(R.string.saving_settled_line);
        } else if (s.daysLeft > 0) {
            binding.summary.tvFooter.setText(getString(R.string.saving_days_left, s.daysLeft, maturityText));
        } else if (s.daysLeft == 0) {
            binding.summary.tvFooter.setText(getString(R.string.saving_due_today, maturityText));
        } else {
            binding.summary.tvFooter.setText(getString(R.string.saving_matured_line, maturityText));
        }
        setRow(binding.rowStart, R.string.saving_start_date, DateUtils.formatDate(s.start));
        setRow(binding.rowMaturity, R.string.saving_maturity_date, maturityText);
        setRow(binding.rowMonthly, R.string.saving_monthly_interest, Money.format(s.monthlyInterest));
        setRow(binding.rowInterest, R.string.saving_total_interest, Money.format(s.totalInterest));
        setRow(binding.rowTotal, R.string.saving_total_receive, Money.format(s.totalAtMaturity()));
        renderMonths(s);
        binding.tvNote.setText(s.settled ? R.string.saving_note_settled : R.string.saving_note);
        boolean canEarly = !s.settled && !s.matured && s.earlyInterest != null;
        binding.btnEarly.setVisibility(canEarly ? View.VISIBLE : View.GONE);
    }

    /** Bảng "Lãi theo tháng": tháng đã qua hiện đậm, tháng chưa tới hiện mờ (đều là số tính từ công thức). */
    private void renderMonths(@NonNull SavingDetailViewModel.State s) {
        binding.monthsRows.removeAllViews();
        binding.blockMonths.setVisibility(s.months.isEmpty() ? View.GONE : View.VISIBLE);
        for (MonthlyInterestSchedule.Row row : s.months) {
            ItemSavingMonthBinding item = ItemSavingMonthBinding.inflate(getLayoutInflater(), binding.monthsRows, false);
            item.tvMonth.setText(getString(R.string.saving_month_row, row.getMonth(), DateUtils.formatDate(row.getTo())));
            item.tvInterest.setText(Money.format(row.getInterest()));
            item.tvCumulative.setText(Money.format(row.getCumulative()));
            int color = ContextCompat.getColor(requireContext(),
                    s.settled || row.isElapsed(s.today) ? R.color.mav_text_primary : R.color.mav_text_secondary);
            item.tvMonth.setTextColor(color);
            item.tvInterest.setTextColor(color);
            item.tvCumulative.setTextColor(color);
            binding.monthsRows.addView(item.getRoot());
        }
    }

    private void setRow(@NonNull com.example.mobilebanking.ui.components.InfoRowView row, int label,
                        @NonNull String value) {
        row.setLabel(getString(label));
        row.setValue(value);
    }

    private void confirmEarly() {
        SavingDetailViewModel.State s = latest();
        if (s == null || s.earlyInterest == null) {
            return;
        }
        long receive = s.principal + s.earlyInterest;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.saving_early_title)
                .setMessage(getString(R.string.saving_early_body, Money.format(receive), Money.format(s.principal),
                        Money.format(s.earlyInterest), Percent.format(s.demandRatePercent), s.daysHeld))
                .setNegativeButton(R.string.saving_early_cancel, null)
                .setPositiveButton(R.string.saving_early_continue, (d, w) -> startAuthentication())
                .show();
    }

    @Nullable
    private SavingDetailViewModel.State latest() {
        Resource<SavingDetailViewModel.State> resource = viewModel.getState().getValue();
        return resource == null ? null : resource.data;
    }

    private void startAuthentication() {
        if (!actions.prepareEarlySettlement(accountNumber)) {
            Snackbar.make(binding.getRoot(), R.string.saving_not_found, Snackbar.LENGTH_SHORT).show();
            return;
        }
        AuthRequirement requirement = actions.authRequirement();
        if (requirement == null) {
            return;
        }
        actions.beginAuthentication();
        NavHostFragment.findNavController(this).navigate(requirement.biometric
                ? R.id.action_saving_to_face : R.id.action_saving_to_smart_otp);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
