package com.example.mobilebanking.feature.transfer;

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
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentAmountBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.rules.ValidationResult;
import com.example.mobilebanking.ui.util.MoneyTextWatcher;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Nhập số tiền: định dạng nghìn khi gõ, chip số tiền nhanh, số dư khả dụng, hạn mức còn lại và nội dung chuyển
 * khoản. Báo lỗi theo TransferLimitRule ngay khi gõ; chỉ cho tiếp tục khi hợp lệ.
 */
public class AmountFragment extends TransferFragment {

    private static final long[] QUICK_AMOUNTS = {500_000L, 1_000_000L, 5_000_000L};
    private static final int MAX_AMOUNT_DIGITS = 10;

    private FragmentAmountBinding binding;
    private TransferViewModel viewModel;
    private long amount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAmountBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();
        Recipient recipient = viewModel.getSelectedRecipient();
        if (recipient == null) {
            // Mất trạng thái luồng (tiến trình bị hệ thống hủy): về màn chọn người nhận
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(R.id.recipientFragment, false));
            return;
        }
        binding.tvRecipientInitial.setText(recipient.getInitial());
        binding.tvRecipientName.setText(recipient.getName());
        binding.tvRecipientSubtitle.setText(getString(R.string.recipient_row_subtitle,
                recipient.getFormattedNumber(), recipient.getBankName()));

        // Khôi phục khi quay lại từ màn Xác nhận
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
        binding.etAmount.requestFocus();
        binding.etNote.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                render();
            }
        });

        bindQuickChips();

        binding.cardSource.setOnClickListener(v -> chooseSource());
        binding.btnContinue.setOnClickListener(v -> {
            viewModel.setAmountAndNote(amount, noteText());
            NavHostFragment.findNavController(this).navigate(R.id.action_amount_to_confirm);
        });

        viewModel.getSourceAccount().observe(getViewLifecycleOwner(), account -> {
            renderSource(account);
            render();
        });
        viewModel.getPolicy().observe(getViewLifecycleOwner(), policy -> render());
        viewModel.getCheckingAccounts().observe(getViewLifecycleOwner(), accounts ->
                binding.ivSourceChevron.setVisibility(accounts.size() > 1 ? View.VISIBLE : View.INVISIBLE));
        viewModel.getLoadErrors().observe(getViewLifecycleOwner(), event -> {
            String message = event.getContentIfNotHandled();
            if (message != null) {
                Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    @NonNull
    private String noteText() {
        Editable text = binding.etNote.getText();
        return text == null ? "" : text.toString();
    }

    private void renderSource(@Nullable Account account) {
        if (account == null) {
            return;
        }
        binding.tvSourceName.setText(account.getName());
        binding.tvSourceAvailable.setText(getString(R.string.amount_available, Money.format(account.getBalance())));
    }

    /** Cập nhật hạn mức còn lại, thông báo lỗi và trạng thái nút Tiếp tục theo số tiền hiện tại. */
    private void render() {
        if (binding == null) {
            return;
        }
        binding.tvDailyRemaining.setText(getString(R.string.amount_daily_remaining, Money.format(viewModel.dailyRemaining())));
        boolean ok = false;
        String error = null;
        if (amount > 0) {
            ValidationResult result = viewModel.validate(amount);
            if (result != null) {
                ok = result.isValid();
                if (!ok) {
                    error = messageFor(result);
                }
            }
        }
        binding.tvAmountError.setText(error);
        binding.tvAmountError.setVisibility(error == null ? View.GONE : View.VISIBLE);
        binding.btnContinue.setEnabled(ok);
    }

    private void chooseSource() {
        List<Account> accounts = viewModel.getCheckingAccounts().getValue();
        if (accounts == null || accounts.size() < 2) {
            return;
        }
        Account current = viewModel.getSourceAccount().getValue();
        String[] labels = new String[accounts.size()];
        int checked = 0;
        for (int i = 0; i < accounts.size(); i++) {
            Account account = accounts.get(i);
            labels[i] = account.getName() + " · " + Money.format(account.getBalance());
            if (current != null && account.getNumber().equals(current.getNumber())) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.amount_choose_source)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    viewModel.setSourceAccount(accounts.get(which));
                    dialog.dismiss();
                })
                .show();
    }

    /** Gắn ba chip số tiền nhanh (500.000 / 1.000.000 / 5.000.000). */
    private void bindQuickChips() {
        Chip[] chips = {binding.chipQuick1, binding.chipQuick2, binding.chipQuick3};
        for (int i = 0; i < chips.length; i++) {
            final long value = QUICK_AMOUNTS[i];
            chips[i].setText(Money.formatPlain(value));
            chips[i].setOnClickListener(v -> {
                binding.etAmount.setText(Money.formatPlain(value));
                binding.etAmount.setSelection(binding.etAmount.length());
            });
        }
    }
}
