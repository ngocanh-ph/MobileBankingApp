package com.example.mobilebanking.presentation.feature.saving;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Percent;
import com.example.mobilebanking.databinding.FragmentOpenSavingBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.InterestRate;
import com.example.mobilebanking.domain.rules.SavingInterestRule;
import com.example.mobilebanking.presentation.common.dialog.SourceAccountSheet;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.account.ProductActionViewModel;
import com.example.mobilebanking.presentation.feature.auth.step.AuthRequirement;
import com.google.android.material.chip.Chip;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Khách tự mở sổ tiết kiệm có kỳ hạn (nằm trong saving_graph): chọn tài khoản thanh toán nguồn, nhập số tiền gửi
 * (tối thiểu 1.000.000 ₫, không vượt số dư), chọn kỳ hạn rồi xem lãi suất, ngày đáo hạn và lãi dự kiến. "Tiếp tục" đi
 * qua Smart OTP (và khuôn mặt theo BiometricRule) như các giao dịch chuyển tiền khác.
 */
public class OpenSavingFragment extends Fragment {

    private FragmentOpenSavingBinding binding;
    private OpenSavingViewModel viewModel;
    private ProductActionViewModel actions;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentOpenSavingBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        NavController nav = NavHostFragment.findNavController(this);
        ViewModelProvider.Factory factory = ServiceLocator.viewModelFactory();
        viewModel = new ViewModelProvider(this, factory).get(OpenSavingViewModel.class);
        actions = new ViewModelProvider(nav.getViewModelStoreOwner(R.id.saving_graph), factory)
                .get(ProductActionViewModel.class);

        binding.header.setOnBackClickListener(v -> {
            if (!nav.popBackStack()) {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });
        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(13, value -> {
            viewModel.setAmount(value);
            refresh();
        }));
        binding.cardSource.setOnClickListener(v -> {
            List<Account> accounts = viewModel.getCheckingAccounts().getValue();
            if (accounts != null && accounts.size() > 1) {
                SourceAccountSheet.show(requireContext(), accounts, viewModel.getSource().getValue(),
                        viewModel::setSource);
            }
        });
        binding.chipTerms.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) {
                return;
            }
            Chip chip = group.findViewById(ids.get(0));
            if (chip != null && chip.getTag() instanceof Integer) {
                viewModel.setTermMonths((Integer) chip.getTag());
            }
        });
        binding.btnContinue.setOnClickListener(v -> onContinue());

        viewModel.getSource().observe(getViewLifecycleOwner(), account -> refresh());
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), accounts -> refresh());
        viewModel.getTermMonths().observe(getViewLifecycleOwner(), months -> refresh());
        viewModel.getRates().observe(getViewLifecycleOwner(), rates -> {
            renderTerms(rates);
            refresh();
        });
    }

    /** Tạo chip kỳ hạn từ bảng lãi suất hiện hành (bỏ "không kỳ hạn"); mặc định chọn kỳ hạn đầu tiên. */
    private void renderTerms(@Nullable List<InterestRate> rates) {
        if (rates == null || binding == null) {
            return;
        }
        binding.chipTerms.removeAllViews();
        Integer selected = viewModel.getTermMonths().getValue();
        Integer first = null;
        for (InterestRate rate : rates) {
            if (rate.getTermMonths() <= 0) {
                continue;
            }
            if (first == null) {
                first = rate.getTermMonths();
            }
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_term, binding.chipTerms, false);
            chip.setId(View.generateViewId());
            chip.setTag(rate.getTermMonths());
            chip.setText(getString(R.string.open_term_months, rate.getTermMonths()));
            chip.setChecked(selected != null && selected == rate.getTermMonths());
            binding.chipTerms.addView(chip);
        }
        if (selected == null && first != null) {
            viewModel.setTermMonths(first);
            for (int i = 0; i < binding.chipTerms.getChildCount(); i++) {
                Chip chip = (Chip) binding.chipTerms.getChildAt(i);
                chip.setChecked(first.equals(chip.getTag()));
            }
        }
    }

    private void refresh() {
        if (binding == null) {
            return;
        }
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        binding.cardSource.bind(viewModel.getSource().getValue(), accounts != null && accounts.size() > 1);

        String error = null;
        switch (viewModel.amountError()) {
            case BELOW_MIN:
                error = getString(R.string.open_saving_error_min, Money.format(SavingInterestRule.MIN_DEPOSIT));
                break;
            case ABOVE_BALANCE:
                error = getString(R.string.open_saving_error_balance);
                break;
            default:
                break;
        }
        binding.tilAmount.setError(error);
        binding.tilAmount.setHelperText(error == null
                ? getString(R.string.open_saving_amount_helper, Money.format(SavingInterestRule.MIN_DEPOSIT)) : null);

        InterestRate rate = viewModel.selectedRate();
        binding.rowRate.setValue(rate == null ? "—"
                : getString(R.string.saving_rate_value, Percent.format(rate.getAnnualRatePercent())));
        java.time.LocalDate maturity = viewModel.maturityDate();
        binding.rowMaturity.setValue(maturity == null ? "—" : DateUtils.formatDate(maturity));
        binding.rowInterest.setValue(viewModel.getAmount() > 0 && rate != null
                ? "≈ " + Money.format(viewModel.expectedInterest()) : "—");
        binding.btnContinue.setEnabled(viewModel.canContinue());
    }

    private void onContinue() {
        Account source = viewModel.getSource().getValue();
        Integer months = viewModel.getTermMonths().getValue();
        if (source == null || months == null || !viewModel.canContinue()) {
            return;
        }
        if (!actions.prepareOpenSaving(source.getNumber(), viewModel.getAmount(), months)) {
            MavToast.make(binding.getRoot(), R.string.open_saving_not_ready, Snackbar.LENGTH_SHORT).show();
            return;
        }
        AuthRequirement requirement = actions.authRequirement();
        if (requirement == null) {
            MavToast.make(binding.getRoot(), R.string.open_saving_not_ready, Snackbar.LENGTH_SHORT).show();
            return;
        }
        actions.beginAuthentication();
        NavHostFragment.findNavController(this).navigate(requirement.startsWithFace()
                ? R.id.action_open_saving_to_face : R.id.action_open_saving_to_smart_otp);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
