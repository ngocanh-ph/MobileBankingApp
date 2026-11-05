package com.example.mobilebanking.feature.transfer;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.DialogOwnAccountsBinding;
import com.example.mobilebanking.databinding.FragmentTransferRecipientBinding;
import com.example.mobilebanking.databinding.ItemOwnAccountBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.feature.qr.QrScanFragment;
import com.example.mobilebanking.ui.adapter.ContactAdapter;
import com.example.mobilebanking.ui.util.BankLogos;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Chuyển tiền, bước 1 (Figma V3): ngân hàng thụ hưởng (mặc định MAV Bank), công tắc "Cùng chủ" (chọn tài khoản của chính
 * mình), số tài khoản (tự tra tên người nhận) và danh bạ thụ hưởng. Chọn người trong danh bạ thì sang thẳng màn thông tin
 * chuyển tiền; nhập số tài khoản thì bấm Tiếp tục, chỉ khi thiếu hoặc sai số mới báo lỗi.
 */
public class TransferRecipientFragment extends TransferFragment {

    private static final long LOOKUP_DEBOUNCE_MS = 350;

    private FragmentTransferRecipientBinding binding;
    private TransferViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingLookup;
    private boolean formatting;
    private boolean updatingSwitch;
    /** Khách đã bấm Tiếp tục trong lúc còn đang tra cứu tên: có kết quả thì đi tiếp. */
    private boolean continueWhenFound;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferRecipientBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();

        Bundle args = getArguments();
        if (args != null && args.getString(QrScanFragment.ARG_ACCOUNT) != null) {
            // Mở từ mã QR: người nhận đã có sẵn, dùng màn gộp có số tiền và nội dung của QR
            view.post(() -> NavHostFragment.findNavController(this).navigate(R.id.action_recipient_to_qr_form, args));
            return;
        }

        String ownTarget = args == null ? null : args.getString("ownTarget");
        if (ownTarget != null && savedInstanceState == null) {
            openOwnTarget(ownTarget);
        }
        binding.cardBank.setOnClickListener(v -> {
            if (!binding.switchSameOwner.isChecked()) {
                NavHostFragment.findNavController(this).navigate(R.id.action_recipient_to_bank_picker);
            }
        });
        binding.switchSameOwner.setOnCheckedChangeListener((button, checked) -> {
            if (updatingSwitch) {
                return;
            }
            if (checked) {
                showOwnAccounts();
            }
        });
        String existing = viewModel.getAccountNumberInput();
        if (!existing.isEmpty()) {
            binding.etAccountNumber.setText(AccountNumberRule.format(existing));
        }
        binding.etAccountNumber.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (formatting) {
                    return;
                }
                formatting = true;
                String digits = s.toString().replaceAll("\\D", "");
                String grouped = AccountNumberRule.format(digits);
                if (!grouped.equals(s.toString())) {
                    s.replace(0, s.length(), grouped);
                }
                formatting = false;
                binding.tilAccountNumber.setError(null);
                continueWhenFound = false;
                scheduleLookup(digits);
            }
        });
        binding.btnContinue.setOnClickListener(v -> onContinue());

        ContactAdapter adapter = new ContactAdapter(this::onContactChosen);
        binding.rvContacts.setAdapter(adapter);
        viewModel.getContacts().observe(getViewLifecycleOwner(), list -> {
            adapter.submitList(list);
            binding.tvContactsEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        viewModel.getSelectedBank().observe(getViewLifecycleOwner(), this::renderBank);
        viewModel.getLookup().observe(getViewLifecycleOwner(), this::renderLookup);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (pendingLookup != null) {
            handler.removeCallbacks(pendingLookup);
        }
        binding = null;
    }

    /** Chờ người dùng gõ xong một nhịp rồi mới tra cứu để không gọi sau mỗi ký tự. */
    private void scheduleLookup(@NonNull String digits) {
        if (pendingLookup != null) {
            handler.removeCallbacks(pendingLookup);
        }
        pendingLookup = () -> viewModel.onAccountNumberChanged(digits);
        handler.postDelayed(pendingLookup, LOOKUP_DEBOUNCE_MS);
    }

    private void renderBank(@Nullable Bank bank) {
        if (binding == null || bank == null) {
            return;
        }
        binding.ivBankLogo.setImageResource(BankLogos.of(bank.getCode()));
        binding.tvBankName.setText(bank.getName());
        binding.tvBankSub.setText(bank.isInternal() ? getString(R.string.transfer_bank_sub_internal)
                : bank.getFullName());
    }

    private void renderLookup(@NonNull TransferViewModel.LookupState state) {
        if (binding == null) {
            return;
        }
        boolean found = state.status == TransferViewModel.LookupState.Status.FOUND && state.recipient != null;
        binding.cardOwner.setVisibility(found ? View.VISIBLE : View.GONE);
        if (found) {
            binding.tvOwnerName.setText(state.recipient.getName());
            viewModel.selectRecipient(state.recipient);
            if (continueWhenFound) {
                continueWhenFound = false;
                goToInfo();
            }
        } else if (state.status == TransferViewModel.LookupState.Status.NOT_FOUND) {
            continueWhenFound = false;
            binding.tilAccountNumber.setError(getString(R.string.new_account_not_found));
        }
    }

    /**
     * Bấm Tiếp tục khi nhập số tài khoản: sai độ dài thì báo lỗi ngay tại ô (không có dòng nhắc cố định); đủ số thì đợi
     * tra cứu tên người nhận rồi sang màn thông tin chuyển tiền.
     */
    private void onContinue() {
        String digits = viewModel.getAccountNumberInput();
        String typed = binding.etAccountNumber.getText() == null ? ""
                : binding.etAccountNumber.getText().toString().replaceAll("\\D", "");
        Bank bank = viewModel.getSelectedBank().getValue();
        if (bank == null) {
            return;
        }
        if (!viewModel.isAccountNumberValid(bank, typed)) {
            binding.tilAccountNumber.setError(getString(bank.isInternal()
                    ? R.string.transfer_account_invalid_internal : R.string.transfer_account_invalid_external));
            return;
        }
        if (!typed.equals(digits)) {
            // Vừa gõ xong, chưa kịp tra cứu: tra ngay và đi tiếp khi có kết quả
            continueWhenFound = true;
            binding.tilAccountNumber.setError(null);
            if (pendingLookup != null) {
                handler.removeCallbacks(pendingLookup);
            }
            viewModel.onAccountNumberChanged(typed);
            return;
        }
        TransferViewModel.LookupState lookup = viewModel.getLookup().getValue();
        if (lookup != null && lookup.status == TransferViewModel.LookupState.Status.FOUND && lookup.recipient != null) {
            viewModel.selectRecipient(lookup.recipient);
            goToInfo();
        } else if (lookup != null && lookup.status == TransferViewModel.LookupState.Status.LOADING) {
            continueWhenFound = true;
            binding.tilAccountNumber.setHelperText(getString(R.string.transfer_account_checking));
        } else if (lookup != null && lookup.status == TransferViewModel.LookupState.Status.NOT_FOUND) {
            binding.tilAccountNumber.setError(getString(R.string.new_account_not_found));
        } else {
            continueWhenFound = true;
            viewModel.onAccountNumberChanged(typed);
        }
    }

    /** Chọn một người trong danh bạ: đặt ngân hàng và người nhận rồi sang thẳng màn thông tin chuyển tiền. */
    private void onContactChosen(@NonNull Recipient recipient) {
        List<Bank> banks = viewModel.getBanks().getValue();
        if (banks != null) {
            for (Bank bank : banks) {
                if (bank.getCode().equals(recipient.getBankCode())) {
                    viewModel.selectBank(bank);
                    break;
                }
            }
        }
        viewModel.selectRecipient(recipient);
        goToInfo();
    }

    /**
     * Mở từ màn Nhận tiền ("Nạp từ tài khoản của tôi"): đặt tài khoản đang xem làm người nhận cùng chủ rồi sang thẳng
     * màn thông tin; tài khoản nguồn tự đổi sang tài khoản thanh toán khác.
     */
    private void openOwnTarget(@NonNull String accountNumber) {
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), new androidx.lifecycle.Observer<List<Account>>() {
            @Override
            public void onChanged(List<Account> accounts) {
                if (accounts == null || accounts.isEmpty() || binding == null) {
                    return;
                }
                viewModel.getCheckingAccounts().removeObserver(this);
                for (Account account : accounts) {
                    if (account.getNumber().equals(accountNumber)) {
                        viewModel.selectRecipient(viewModel.ownRecipient(account));
                        goToInfo();
                        return;
                    }
                }
            }
        });
    }

    /** Công tắc "Cùng chủ": chọn một trong các tài khoản thanh toán của chính khách, rồi sang thẳng màn thông tin. */
    private void showOwnAccounts() {
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        DialogOwnAccountsBinding sheet = DialogOwnAccountsBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        boolean[] chosen = new boolean[1];
        if (accounts == null || accounts.isEmpty()) {
            sheet.tvOwnEmpty.setVisibility(View.VISIBLE);
        } else {
            for (Account account : accounts) {
                ItemOwnAccountBinding row = ItemOwnAccountBinding.inflate(getLayoutInflater(), sheet.listOwnAccounts,
                        false);
                row.tvOwnAccount.setText(getString(R.string.transfer_own_option, account.getName(),
                        AccountNumberRule.format(account.getNumber())));
                row.getRoot().setOnClickListener(v -> {
                    chosen[0] = true;
                    dialog.dismiss();
                    viewModel.selectRecipient(viewModel.ownRecipient(account));
                    goToInfo();
                });
                sheet.listOwnAccounts.addView(row.getRoot());
            }
        }
        sheet.btnOwnClose.setOnClickListener(v -> dialog.dismiss());
        dialog.setOnDismissListener(d -> {
            if (!chosen[0]) {
                setSameOwnerSwitch(false);
            }
        });
        dialog.show();
    }

    private void setSameOwnerSwitch(boolean checked) {
        if (binding == null) {
            return;
        }
        updatingSwitch = true;
        binding.switchSameOwner.setChecked(checked);
        updatingSwitch = false;
    }

    private void goToInfo() {
        if (binding == null) {
            return;
        }
        // Quay lại từ màn thông tin thì công tắc Cùng chủ về trạng thái tắt (mặc định)
        setSameOwnerSwitch(false);
        Recipient recipient = viewModel.getSelectedRecipient();
        Account source = viewModel.getSourceAccount().getValue();
        if (recipient != null && recipient.isInternal() && source != null
                && recipient.getAccountNumber().equals(source.getNumber()) && viewModel.getCheckingAccounts().getValue() != null
                && viewModel.getCheckingAccounts().getValue().size() > 1) {
            // Chọn đúng tài khoản nguồn làm người nhận: đổi nguồn sang tài khoản khác cho khỏi vướng lỗi cùng tài khoản
            for (Account candidate : viewModel.getCheckingAccounts().getValue()) {
                if (!candidate.getNumber().equals(recipient.getAccountNumber())) {
                    viewModel.setSourceAccount(candidate);
                    break;
                }
            }
        }
        if (recipient == null) {
            Snackbar.make(binding.getRoot(), R.string.new_account_not_found, Snackbar.LENGTH_SHORT).show();
            return;
        }
        NavHostFragment.findNavController(this).navigate(R.id.action_recipient_to_info);
    }
}
