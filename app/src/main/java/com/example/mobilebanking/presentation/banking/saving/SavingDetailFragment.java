package com.example.mobilebanking.presentation.banking.saving;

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
import com.example.mobilebanking.databinding.FragmentSavingDetailBinding;
import com.example.mobilebanking.presentation.banking.account.AccountCardBinder;
import com.example.mobilebanking.databinding.ItemSavingMonthBinding;
import com.example.mobilebanking.domain.rules.banking.MonthlyInterestSchedule;
import com.example.mobilebanking.presentation.banking.account.ProductActionViewModel;
import com.example.mobilebanking.presentation.identity.auth.AuthRequirement;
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
        binding.header.setTitle(getString(R.string.saving_title));
        AccountCardBinder.bind(binding.accountCard, s.account);
        String maturityText = DateUtils.formatDate(s.maturity);
        setRow(binding.rowRate, R.string.saving_rate_label, getString(R.string.saving_rate_value,
                Percent.format(s.annualRatePercent)));
        binding.rowRate.setValueColor(ContextCompat.getColor(requireContext(), R.color.mav_text_brand));
        Integer months = s.account.getTermMonths();
        setRow(binding.rowTerm, R.string.saving_term_label, months == null ? "" : getString(R.string.saving_term_value, months));
        setRow(binding.rowStart, R.string.saving_start_date, DateUtils.formatDate(s.start));
        setRow(binding.rowMaturity, R.string.saving_maturity_date, maturityText);
        setRow(binding.rowMonthly, R.string.saving_monthly_interest, "≈ " + Money.format(s.monthlyInterest));
        binding.rowMonthly.setValueColor(ContextCompat.getColor(requireContext(), R.color.mav_text_positive));
        renderMonths(s);
        boolean canEarly = !s.settled && !s.matured && s.earlyInterest != null;
        binding.btnEarly.setVisibility(canEarly ? View.VISIBLE : View.GONE);
    }

    /** Bảng "Lãi theo tháng": tháng đã qua hiện đậm, tháng chưa tới hiện mờ (đều là số tính từ công thức). */
    private void renderMonths(@NonNull SavingDetailViewModel.State s) {
        binding.monthsRows.removeAllViews();
        binding.blockMonths.setVisibility(s.months.isEmpty() ? View.GONE : View.VISIBLE);
        for (MonthlyInterestSchedule.Row row : s.months) {
            ItemSavingMonthBinding item = ItemSavingMonthBinding.inflate(getLayoutInflater(), binding.monthsRows, false);
            item.tvMonth.setText(String.format(java.util.Locale.ROOT, "%02d/%d", row.getTo().getMonthValue(), row.getTo().getYear()));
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

    private void setRow(@NonNull com.example.mobilebanking.presentation.common.component.InfoRowView row, int label,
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
