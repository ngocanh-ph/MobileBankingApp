package com.example.mobilebanking.presentation.feature.saving;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentSavingDetailBinding;
import com.example.mobilebanking.databinding.ItemSavingMonthBinding;
import com.example.mobilebanking.domain.rules.MonthlyInterestSchedule;
import com.example.mobilebanking.domain.rules.SavingInterestRule;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.account.AccountCardBinder;
import com.example.mobilebanking.presentation.feature.account.ProductActionViewModel;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;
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
        binding.btnPartial.setOnClickListener(v -> showPartialSheet());
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
    }

    private void render(@NonNull Resource<SavingDetailViewModel.State> resource) {
        if (resource.status == Resource.Status.ERROR) {
            MavToast.make(binding.getRoot(), R.string.saving_not_found, Snackbar.LENGTH_SHORT).show();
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
        binding.btnPartial.setVisibility(canEarly ? View.VISIBLE : View.GONE);
    }

    /** Sheet nhập số tiền rút một phần; kiểm tra 0 < số tiền < gốc rồi hỏi xác nhận kèm lãi dự kiến. */
    private void showPartialSheet() {
        SavingDetailViewModel.State s = latest();
        if (s == null || s.earlyInterest == null) {
            return;
        }
        com.google.android.material.bottomsheet.BottomSheetDialog sheet =
                new com.google.android.material.bottomsheet.BottomSheetDialog(requireContext());
        com.example.mobilebanking.databinding.DialogSavingWithdrawBinding sheetBinding =
                com.example.mobilebanking.databinding.DialogSavingWithdrawBinding.inflate(getLayoutInflater());
        sheet.setContentView(sheetBinding.getRoot());
        long principal = s.principal;
        long max = SavingInterestRule.maxPartialWithdrawal(principal);
        sheetBinding.tvWithdrawHint.setText(max > 0
                ? getString(R.string.saving_partial_hint, Money.format(max), Money.format(SavingInterestRule.MIN_SAVING_BALANCE))
                : getString(R.string.saving_partial_too_small, Money.format(SavingInterestRule.MIN_SAVING_BALANCE)));
        sheetBinding.btnWithdrawContinue.setEnabled(false);
        sheetBinding.btnWithdrawCancel.setOnClickListener(v -> sheet.dismiss());
        // Kiểm tra ngay khi gõ: lỗi hiện dưới ô nhập và nút Tiếp tục bị chặn đến khi hợp lệ
        sheetBinding.etWithdrawAmount.addTextChangedListener(new MoneyTextWatcher(13, value -> {
            String error = null;
            if (value > 0) {
                if (value >= principal) {
                    error = getString(R.string.saving_partial_invalid, Money.format(principal));
                } else if (!SavingInterestRule.leavesEnoughPrincipal(principal, value)) {
                    error = getString(R.string.saving_partial_min_remaining, Money.format(SavingInterestRule.MIN_SAVING_BALANCE));
                }
            }
            sheetBinding.tilWithdrawAmount.setError(error);
            sheetBinding.btnWithdrawContinue.setEnabled(value > 0 && error == null);
        }));
        sheetBinding.btnWithdrawContinue.setOnClickListener(v -> {
            long amount = MoneyTextWatcher.parse(sheetBinding.etWithdrawAmount.getText());
            if (amount <= 0 || amount >= principal || !SavingInterestRule.leavesEnoughPrincipal(principal, amount)) {
                return;
            }
            sheet.dismiss();
            confirmPartial(amount);
        });
        sheet.show();
    }

    private void confirmPartial(long amount) {
        SavingDetailViewModel.State s = latest();
        if (s == null) {
            return;
        }
        if (!actions.preparePartialWithdrawal(accountNumber, amount)) {
            MavToast.make(binding.getRoot(), R.string.saving_not_found, Snackbar.LENGTH_SHORT).show();
            return;
        }
        long total = actions.getAmount();
        long interest = total - amount;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.saving_partial_confirm_title)
                .setMessage(getString(R.string.saving_partial_confirm_body, Money.format(amount),
                        Money.format(interest), Percent.format(s.demandRatePercent), s.daysHeld,
                        Money.format(total), Money.format(s.principal - amount)))
                .setNegativeButton(R.string.saving_early_cancel, null)
                .setPositiveButton(R.string.saving_early_continue, (d, w) -> authenticatePrepared())
                .show();
    }

    private void authenticatePrepared() {
        AuthRequirement requirement = actions.authRequirement();
        if (requirement == null) {
            return;
        }
        actions.beginAuthentication();
        NavHostFragment.findNavController(this).navigate(requirement.startsWithFace()
                ? R.id.action_saving_to_face : R.id.action_saving_to_smart_otp);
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
            MavToast.make(binding.getRoot(), R.string.saving_not_found, Snackbar.LENGTH_SHORT).show();
            return;
        }
        AuthRequirement requirement = actions.authRequirement();
        if (requirement == null) {
            return;
        }
        actions.beginAuthentication();
        NavHostFragment.findNavController(this).navigate(requirement.startsWithFace()
                ? R.id.action_saving_to_face : R.id.action_saving_to_smart_otp);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
