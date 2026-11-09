package com.example.mobilebanking.presentation.feature.officer.cashdeposit;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentCashDepositBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.account.AccountType;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.usecase.transaction.CashDepositUseCase;
import com.example.mobilebanking.presentation.common.util.ButtonLoading;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * Nạp tiền mặt tại quầy (Figma: Nạp / rút tiền tại quầy, tab Nạp tiền): chọn khách đã có CCCD được xác minh, chọn tài
 * khoản thanh toán đang hoạt động, nhập số tiền khách đưa. Không giới hạn và không cần Smart OTP của khách: cán bộ đã đối
 * chiếu CCCD tại quầy, giao dịch được ghi lịch sử và audit ({@link CashDepositUseCase}).
 */
public class CashDepositFragment extends OfficerFragment {

    private static final int MAX_AMOUNT_DIGITS = 13;
    private static final String STATE_ACCOUNT = "account";

    private FragmentCashDepositBinding binding;
    private OfficerViewModel officer;
    private CashDepositViewModel viewModel;
    private Customer customer;
    private List<Account> usable = new ArrayList<>();
    @Nullable
    private String selectedNumber;
    private long amount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCashDepositBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        officer = officerViewModel();
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(CashDepositViewModel.class);
        customer = officer.getSelectedCustomer().getValue();
        if (savedInstanceState != null) {
            selectedNumber = savedInstanceState.getString(STATE_ACCOUNT);
        }
        binding.cardCustomer.bind(customer);
        binding.cardCustomer.setOnClickListener(v -> pickCustomer());
        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            binding.tilAmount.setError(null);
            render();
        }));
        binding.etAccount.setOnClickListener(v -> pickAccount());
        binding.tilAccount.setEndIconOnClickListener(v -> pickAccount());
        binding.btnConfirm.setOnClickListener(v -> confirm());

        if (customer != null) {
            viewModel.accountsOf(customer.getUid()).observe(getViewLifecycleOwner(), resource -> {
                if (resource == null || binding == null || resource.data == null) {
                    return;
                }
                onAccounts(resource);
            });
        }
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> {
            if (binding != null) {
                ButtonLoading.set(binding.btnConfirm, Boolean.TRUE.equals(busy), R.string.cd_confirm,
                        R.string.officer_processing);
            }
        });
        viewModel.getResults().observe(getViewLifecycleOwner(), event -> {
            CashDepositUseCase.Result result = event.getContentIfNotHandled();
            if (result != null && binding != null) {
                onResult(result);
            }
        });
        viewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            if (event.getContentIfNotHandled() != null && binding != null) {
                MavToast.show(requireContext(), R.string.cd_err_generic);
            }
        });
        render();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_ACCOUNT, selectedNumber);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** Mở màn Chọn khách hàng (tìm theo tên, CIF, CCCD, SĐT); chọn xong quay lại màn này. */
    private void pickCustomer() {
        Bundle args = new Bundle();
        args.putBoolean("pick", true);
        NavHostFragment.findNavController(this).navigate(R.id.customerLookupFragment, args);
    }

    private void onAccounts(@NonNull Resource<List<Account>> resource) {
        usable = new ArrayList<>();
        for (Account account : resource.data) {
            if (account.getType() == AccountType.CHECKING && account.getStatus() == AccountStatus.ACTIVE) {
                usable.add(account);
            }
        }
        if (selectedNumber == null || find(selectedNumber) == null) {
            selectedNumber = usable.isEmpty() ? null : usable.get(0).getNumber();
        }
        render();
    }

    @Nullable
    private Account find(@NonNull String number) {
        for (Account account : usable) {
            if (account.getNumber().equals(number)) {
                return account;
            }
        }
        return null;
    }

    @Nullable
    private Account selected() {
        return selectedNumber == null ? null : find(selectedNumber);
    }

    private void pickAccount() {
        if (usable.size() < 2) {
            return;
        }
        String[] labels = new String[usable.size()];
        for (int i = 0; i < labels.length; i++) {
            labels[i] = getString(R.string.cd_account_value, usable.get(i).getName(),
                    usable.get(i).getFormattedNumber());
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.cd_account_label)
                .setItems(labels, (d, which) -> {
                    selectedNumber = usable.get(which).getNumber();
                    render();
                })
                .show();
    }

    private void render() {
        if (binding == null) {
            return;
        }
        Account account = selected();
        if (account == null) {
            binding.etAccount.setText("");
            binding.tilAccount.setHelperText(customer == null ? getString(R.string.cd_no_customer)
                    : getString(R.string.cd_no_account));
            binding.tvCurrent.setText("");
            binding.tvAfter.setText("");
        } else {
            binding.etAccount.setText(getString(R.string.cd_account_value, account.getName(),
                    account.getFormattedNumber()));
            binding.tilAccount.setHelperText(getString(R.string.cd_account_balance,
                    Money.format(account.getBalance())));
            binding.tvCurrent.setText(Money.format(account.getBalance()));
            binding.tvAfter.setText(Money.format(account.getBalance() + amount));
        }
        binding.tvAmountRow.setText(amount > 0 ? "+" + Money.format(amount) : Money.format(0));
        boolean ready = account != null && amount > 0;
        binding.btnConfirm.setEnabled(ready);
    }

    private void confirm() {
        hideKeyboard();
        Account account = selected();
        if (customer == null || account == null) {
            MavToast.show(requireContext(), customer == null ? R.string.cd_no_customer : R.string.cd_no_account);
            return;
        }
        if (amount <= 0) {
            binding.tilAmount.setError(getString(R.string.cd_err_amount));
            return;
        }
        long value = amount;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.cd_dialog_title)
                .setMessage(getString(R.string.cd_dialog_message, Money.format(value), account.getFormattedNumber(),
                        customer.getFullName()))
                .setNegativeButton(R.string.ma_cancel, null)
                .setPositiveButton(R.string.cd_dialog_confirm, (d, w) -> viewModel.deposit(account.getNumber(), value))
                .show();
    }

    private void onResult(@NonNull CashDepositUseCase.Result result) {
        if (result.isSuccess()) {
            Account account = result.getAccount();
            MavToast.show(requireContext(), getString(R.string.cd_done,
                    Money.format(result.getTransaction().getAmount()),
                    account == null ? "" : account.getFormattedNumber()));
            binding.etAmount.setText("");
            return;
        }
        CashDepositUseCase.Error error = result.getError();
        if (error == null) {
            MavToast.show(requireContext(), R.string.cd_err_generic);
            return;
        }
        switch (error) {
            case FORBIDDEN:
                MavToast.show(requireContext(), R.string.officer_error_forbidden);
                break;
            case ACCOUNT_NOT_ACTIVE:
            case ACCOUNT_NOT_FOUND:
            case WRONG_TYPE:
                MavToast.show(requireContext(), R.string.cd_err_account_not_active);
                break;
            default:
                MavToast.show(requireContext(), R.string.cd_err_amount);
                break;
        }
    }
}
