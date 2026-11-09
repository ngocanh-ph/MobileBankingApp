package com.example.mobilebanking.presentation.feature.transfer;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentTransferInfoBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.Recipient;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.presentation.common.dialog.ListPickerDialog;
import com.example.mobilebanking.presentation.common.util.FormUtils;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.MoneyWords;
import com.example.mobilebanking.presentation.common.util.SystemBars;

import java.util.ArrayList;
import java.util.List;

/**
 * Chuyển tiền, bước 2 (Figma V3: Thông tin chuyển tiền): tài khoản nguồn (đổi được khi có nhiều tài khoản thanh toán),
 * người nhận đã chọn, số tiền có dấu chấm ngăn cách kèm dòng "bằng chữ", nội dung có bộ đếm ký tự. Báo lỗi theo
 * TransferLimitRule ngay khi gõ; chỉ cho Tiếp tục khi số tiền hợp lệ, rồi sang màn Xác nhận.
 */
public class TransferInfoFragment extends TransferFragment {

    private static final int MAX_AMOUNT_DIGITS = 10;

    private FragmentTransferInfoBinding binding;
    private TransferViewModel viewModel;
    private long amount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentTransferInfoBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();
        Recipient recipient = viewModel.getSelectedRecipient();
        if (recipient == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }
        binding.tvRecipientInitial.setText(recipient.getInitial());
        binding.tvRecipientName.setText(recipient.getName());
        binding.tvRecipientNumber.setText(recipient.getAccountNumber());
        binding.tvRecipientBank.setText(recipient.getBankName());

        binding.cardSource.setOnClickListener(v -> pickSource());
        amount = viewModel.getAmount();
        if (amount > 0) {
            binding.etAmount.setText(Money.formatPlain(amount));
        }
        String savedNote = viewModel.getNote();
        binding.etNote.setText(savedNote.isEmpty() ? viewModel.defaultNote() : savedNote);
        updateNoteCounter();
        binding.etAmount.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> {
            amount = value;
            render();
        }));
        binding.etNote.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                updateNoteCounter();
            }
        });
        binding.btnContinue.setOnClickListener(v -> {
            FormUtils.hideKeyboard(requireActivity());
            Editable note = binding.etNote.getText();
            viewModel.setAmountAndNote(amount, note == null ? "" : note.toString());
            NavHostFragment.findNavController(this).navigate(R.id.action_info_to_confirm);
        });

        viewModel.getPolicy().observe(getViewLifecycleOwner(), policy -> render());
        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), account -> {
            renderSource(account);
            render();
        });
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), accounts -> renderSource(
                viewModel.getSourceAccount().getValue()));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void renderSource(@Nullable Account account) {
        if (binding == null || account == null) {
            return;
        }
        binding.tvSourceNumber.setText(AccountNumberRule.format(account.getNumber()));
        binding.tvSourceBalance.setText(getString(R.string.transfer_source_balance, Money.format(account.getBalance())));
        List<Account> all = viewModel.getCheckingAccounts().getValue();
        boolean several = all != null && all.size() > 1;
        binding.ivSourceChevron.setVisibility(several ? View.VISIBLE : View.GONE);
        binding.cardSource.setClickable(several);
    }

    private void pickSource() {
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        if (accounts == null || accounts.size() < 2) {
            return;
        }
        List<String> labels = new ArrayList<>();
        for (Account account : accounts) {
            labels.add(getString(R.string.transfer_own_option, account.getName(),
                    AccountNumberRule.format(account.getNumber()) + " · " + Money.format(account.getBalance())));
        }
        ListPickerDialog.show(requireContext(), R.string.transfer_pick_source, labels,
                index -> viewModel.setSourceAccount(accounts.get(index)));
    }

    private void updateNoteCounter() {
        if (binding == null) {
            return;
        }
        int length = binding.etNote.getText() == null ? 0 : binding.etNote.getText().length();
        binding.tvNoteCounter.setText(getString(R.string.transfer_note_counter, length,
                TransferViewModel.NOTE_MAX_LENGTH));
    }

    /** Cập nhật dòng bằng chữ, ghi chú phí, lỗi số tiền và trạng thái nút Tiếp tục. */
    private void render() {
        if (binding == null) {
            return;
        }
        Recipient recipient = viewModel.getSelectedRecipient();
        binding.tvAmountWords.setText(amount > 0 ? MoneyWords.toWords(amount) : getString(R.string.transfer_words_empty));
        binding.tvFeeInfo.setText(feeLine(recipient));

        boolean ok = false;
        String error = null;
        if (amount > 0 && recipient != null) {
            ValidationResult result = viewModel.validate(amount);
            if (result != null) {
                ok = result.isValid();
                if (!ok) {
                    error = messageFor(result);
                }
            }
        }
        binding.tvAmountError.setText(error);
        binding.tvAmountError.setVisibility(error == null || error.isEmpty() ? View.GONE : View.VISIBLE);
        binding.btnContinue.setEnabled(ok);
    }

    /** "Chuyển nhanh 24/7 · Miễn phí", hoặc kèm phí cụ thể khi chuyển khác ngân hàng và đã nhập số tiền. */
    @NonNull
    private String feeLine(@Nullable Recipient recipient) {
        if (recipient == null) {
            return "";
        }
        if (recipient.isInternal()) {
            return getString(R.string.transfer_fee_line_free, getString(R.string.transfer_method_fast));
        }
        if (amount <= 0) {
            return getString(R.string.transfer_fee_line_plain, getString(R.string.transfer_method_fast));
        }
        long fee = viewModel.feeFor(amount);
        return fee == 0 ? getString(R.string.transfer_fee_line_free, getString(R.string.transfer_method_fast))
                : getString(R.string.transfer_fee_line_fee, getString(R.string.transfer_method_fast), Money.format(fee));
    }
}
