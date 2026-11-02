package com.example.mobilebanking.presentation.banking.transfer;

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
import androidx.core.content.ContextCompat;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.banking.Money;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentTransferFormBinding;
import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.Bank;
import com.example.mobilebanking.presentation.common.util.BankLogos;
import com.example.mobilebanking.domain.model.banking.Policy;
import com.example.mobilebanking.domain.model.banking.Recipient;
import com.example.mobilebanking.domain.rules.banking.AccountNumberRule;
import com.example.mobilebanking.domain.rules.service.QrBankDirectory;
import com.example.mobilebanking.domain.rules.identity.ValidationResult;
import com.example.mobilebanking.presentation.service.qr.QrScanFragment;
import com.google.android.material.snackbar.Snackbar;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;

import java.util.List;

/**
 * Chuyển tiền (Figma V3): một màn gồm tab Cùng ngân hàng / Ngân hàng khác, ô chọn ngân hàng, số tài khoản (tự tra tên
 * người nhận), số tiền kèm phí và nội dung. Báo lỗi theo TransferLimitRule ngay khi gõ; chỉ cho Tiếp tục khi đã tra được
 * người nhận và số tiền hợp lệ, rồi sang màn Xác nhận.
 */
public class TransferFormFragment extends TransferFragment {

    private static final long LOOKUP_DEBOUNCE_MS = 350;
    private static final int MAX_AMOUNT_DIGITS = 10;

    private FragmentTransferFormBinding binding;
    private TransferViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingLookup;
    private boolean formatting;
    private long amount;
    /** Ngân hàng ngoài MAV đã chọn gần nhất, để quay lại tab Ngân hàng khác không phải chọn lại. */
    private Bank lastExternal;
    /** Mở từ mã QR: ngân hàng và số tài khoản bị khóa, số tiền khóa khi mã QR có sẵn. */
    private boolean qrMode;
    private boolean qrFilled;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferFormBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();

        Bundle args = getArguments();
        qrMode = args != null && args.getString(QrScanFragment.ARG_ACCOUNT) != null;
        qrFilled = !viewModel.getAccountNumberInput().isEmpty();
        if (qrMode) {
            binding.bannerQr.setVisibility(View.VISIBLE);
            binding.tabInternal.setEnabled(false);
            binding.tabExternal.setEnabled(false);
            binding.cardBank.setClickable(false);
            binding.etAccountNumber.setEnabled(false);
            if (args.getLong(QrScanFragment.ARG_AMOUNT, 0) > 0) {
                binding.etAmount.setEnabled(false);
            }
        }
        binding.tabInternal.setOnClickListener(v -> selectInternalTab());
        binding.tabExternal.setOnClickListener(v -> selectExternalTab());
        binding.cardBank.setOnClickListener(v -> {
            Bank bank = viewModel.getSelectedBank().getValue();
            if (bank != null && !bank.isInternal()) {
                NavHostFragment.findNavController(this).navigate(R.id.action_form_to_bank_picker);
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
                scheduleLookup(digits);
            }
        });

        amount = viewModel.getAmount();
        if (amount > 0) {
            binding.etAmount.setText(Money.formatPlain(amount));
        }
        String savedNote = viewModel.getNote();
        binding.etNote.setText(savedNote.isEmpty() ? viewModel.defaultNote() : savedNote);
        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            render();
        }));
        binding.btnContinue.setOnClickListener(v -> {
            Recipient recipient = viewModel.getSelectedRecipient();
            if (recipient == null) {
                return;
            }
            Account source = viewModel.getSourceAccount().getValue();
            if (recipient.isInternal() && source != null && recipient.getAccountNumber().equals(source.getNumber())) {
                binding.tilAccountNumber.setError(getString(R.string.recipient_same_account));
                return;
            }
            Editable note = binding.etNote.getText();
            viewModel.setAmountAndNote(amount, note == null ? "" : note.toString());
            NavHostFragment.findNavController(this).navigate(R.id.action_form_to_confirm);
        });

        viewModel.getBanks().observe(getViewLifecycleOwner(), banks -> {
            applyQr();
            renderBank(viewModel.getSelectedBank().getValue());
        });
        viewModel.getSelectedBank().observe(getViewLifecycleOwner(), this::renderBank);
        viewModel.getPolicy().observe(getViewLifecycleOwner(), policy -> render());
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), account -> render());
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

    /** Điền sẵn ngân hàng, số tài khoản, số tiền và nội dung từ mã QR (một lần, khi danh sách ngân hàng đã tải). */
    private void applyQr() {
        Bundle args = getArguments();
        List<Bank> banks = viewModel.getBanks().getValue();
        if (!qrMode || qrFilled || args == null || banks == null || banks.isEmpty()) {
            return;
        }
        qrFilled = true;
        String code = QrBankDirectory.bankCodeOf(args.getString(QrScanFragment.ARG_BIN, ""));
        Bank bank = null;
        for (Bank candidate : banks) {
            if (candidate.getCode().equals(code)) {
                bank = candidate;
            }
        }
        if (bank == null) {
            Snackbar.make(binding.getRoot(), R.string.qr_unsupported_bank, Snackbar.LENGTH_LONG).show();
            binding.getRoot().post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }
        viewModel.selectBank(bank);
        binding.etAccountNumber.setText(AccountNumberRule.format(args.getString(QrScanFragment.ARG_ACCOUNT, "")));
        long qrAmount = args.getLong(QrScanFragment.ARG_AMOUNT, 0);
        if (qrAmount > 0) {
            binding.etAmount.setText(Money.formatPlain(qrAmount));
        }
        String qrNote = args.getString(QrScanFragment.ARG_NOTE, "");
        if (!qrNote.isEmpty()) {
            binding.etNote.setText(qrNote);
        }
    }

    private void selectInternalTab() {
        Bank current = viewModel.getSelectedBank().getValue();
        if (current != null && !current.isInternal()) {
            lastExternal = current;
        }
        Bank internal = findBank(true);
        if (internal != null) {
            viewModel.selectBank(internal);
        }
    }

    private void selectExternalTab() {
        Bank target = lastExternal != null ? lastExternal : findBank(false);
        if (target != null) {
            viewModel.selectBank(target);
        }
    }

    @Nullable
    private Bank findBank(boolean internal) {
        List<Bank> banks = viewModel.getBanks().getValue();
        if (banks == null) {
            return null;
        }
        for (Bank bank : banks) {
            if (bank.isInternal() == internal) {
                return bank;
            }
        }
        return null;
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
        boolean internal = bank.isInternal();
        styleTab(binding.tabInternal, internal);
        styleTab(binding.tabExternal, !internal);
        binding.tvBankTitle.setText(internal ? R.string.transfer_bank_title_internal : R.string.transfer_bank_title_external);
        binding.ivBankLogo.setImageResource(BankLogos.of(bank.getCode()));
        binding.tvBankName.setText(bank.getName());
        binding.tvBankSub.setText(internal ? getString(R.string.transfer_bank_yours) : bank.getFullName());
        binding.ivBankAction.setImageResource(internal ? R.drawable.ic_lock : R.drawable.ic_chevron_down);
        binding.cardBank.setClickable(!internal && !qrMode);
        binding.tilAccountNumber.setHelperText(getString(internal
                ? R.string.new_account_number_helper_internal : R.string.new_account_number_helper_external));
        render();
    }

    private void styleTab(@NonNull android.widget.TextView tab, boolean selected) {
        tab.setBackgroundResource(selected ? R.drawable.bg_segment_selected : 0);
        tab.setTextColor(ContextCompat.getColor(requireContext(),
                selected ? R.color.mav_text_on_brand : R.color.mav_text_secondary));
    }

    private void renderLookup(@NonNull TransferViewModel.LookupState state) {
        if (binding == null) {
            return;
        }
        binding.tilAccountNumber.setError(null);
        boolean found = state.status == TransferViewModel.LookupState.Status.FOUND && state.recipient != null;
        binding.cardOwner.setVisibility(found ? View.VISIBLE : View.GONE);
        if (found) {
            binding.tvOwnerName.setText(state.recipient.getName());
            viewModel.selectRecipient(state.recipient);
        }
        switch (state.status) {
            case LOADING:
                binding.tilAccountNumber.setHelperText(getString(R.string.new_account_looking_up));
                break;
            case NOT_FOUND:
                binding.tilAccountNumber.setError(getString(R.string.new_account_not_found));
                break;
            default:
                break;
        }
        render();
    }

    /** Cập nhật ghi chú phí, lỗi số tiền và trạng thái nút Tiếp tục theo người nhận, số tiền hiện tại. */
    private void render() {
        if (binding == null) {
            return;
        }
        TransferViewModel.LookupState lookup = viewModel.getLookup().getValue();
        boolean found = lookup != null && lookup.status == TransferViewModel.LookupState.Status.FOUND
                && lookup.recipient != null;
        Bank bank = viewModel.getSelectedBank().getValue();
        Policy policy = viewModel.getPolicy().getValue();
        boolean qrAmount = qrMode && getArguments() != null && getArguments().getLong(QrScanFragment.ARG_AMOUNT, 0) > 0;
        String hint = feeHint(bank, policy);
        binding.tilAmount.setHelperText(qrAmount
                ? getString(R.string.qr_amount_helper) + (hint == null ? "" : " · " + hint) : hint);

        boolean ok = false;
        String error = null;
        if (found && amount > 0) {
            ValidationResult result = viewModel.validate(amount);
            if (result != null) {
                ok = result.isValid();
                if (!ok) {
                    error = messageFor(result);
                }
            }
        }
        binding.tilAmount.setError(error);
        binding.btnContinue.setEnabled(ok);
    }

    @Nullable
    private String feeHint(@Nullable Bank bank, @Nullable Policy policy) {
        if (bank == null || policy == null) {
            return null;
        }
        if (bank.isInternal()) {
            return getString(R.string.transfer_fee_internal);
        }
        long fee = amount > 0 ? viewModel.feeFor(amount) : viewModel.minExternalFee();
        String feeText = amount > 0 ? Money.format(fee) : getString(R.string.new_account_fee_from, Money.format(fee));
        return getString(R.string.transfer_fee_external, feeText, Money.format(policy.getInterbankMaxPerTxn()));
    }
}
