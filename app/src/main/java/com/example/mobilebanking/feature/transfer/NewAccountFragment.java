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
import com.example.mobilebanking.core.Money;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentNewAccountBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.Bank;
import com.example.mobilebanking.domain.model.Recipient;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.google.android.material.snackbar.Snackbar;

/**
 * Chuyển đến tài khoản mới: chọn ngân hàng, nhập số tài khoản (MAV đúng 10 chữ số, ngân hàng khác 8 đến 16),
 * tự tra tên chủ tài khoản khi đủ độ dài hợp lệ, có thể lưu vào danh bạ rồi tiếp tục nhập số tiền.
 */
public class NewAccountFragment extends TransferFragment {

    private static final long LOOKUP_DEBOUNCE_MS = 350;

    private FragmentNewAccountBinding binding;
    private TransferViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable pendingLookup;
    private boolean formatting;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNewAccountBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = transferViewModel();

        // Chip: quay lại màn chọn người nhận ở tab tương ứng
        binding.chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty() || checkedIds.get(0) == R.id.chipNewAccount) {
                return;
            }
            viewModel.setTab(checkedIds.get(0) == R.id.chipRecent
                    ? TransferViewModel.RecipientTab.RECENT : TransferViewModel.RecipientTab.CONTACTS);
            NavHostFragment.findNavController(this).popBackStack(R.id.recipientFragment, false);
        });

        View.OnClickListener pickBank = v ->
                NavHostFragment.findNavController(this).navigate(R.id.action_new_account_to_bank_picker);
        binding.etBank.setOnClickListener(pickBank);
        binding.tilBank.setEndIconOnClickListener(pickBank);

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

        binding.btnSaveContact.setOnClickListener(v -> {
            TransferViewModel.LookupState state = viewModel.getLookup().getValue();
            if (state != null && state.recipient != null) {
                viewModel.saveToContacts(state.recipient);
            }
        });
        binding.btnContinue.setOnClickListener(v -> {
            TransferViewModel.LookupState state = viewModel.getLookup().getValue();
            if (state != null && state.recipient != null) {
                continueWith(state.recipient);
            }
        });

        viewModel.getSelectedBank().observe(getViewLifecycleOwner(), this::renderBank);
        viewModel.getPolicy().observe(getViewLifecycleOwner(), p -> renderInfo(viewModel.getSelectedBank().getValue()));
        viewModel.getLookup().observe(getViewLifecycleOwner(), this::renderLookup);
        viewModel.getBeneficiaries().observe(getViewLifecycleOwner(), r ->
                renderSaveButton(viewModel.getLookup().getValue()));
        viewModel.getSaveEvents().observe(getViewLifecycleOwner(), event -> {
            Resource<com.example.mobilebanking.domain.model.Beneficiary> resource = event.getContentIfNotHandled();
            if (resource == null) {
                return;
            }
            if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
                Snackbar.make(binding.getRoot(), getString(R.string.new_account_save_done, resource.data.getName()),
                        Snackbar.LENGTH_SHORT).show();
            } else if (resource.message != null) {
                Snackbar.make(binding.getRoot(), resource.message, Snackbar.LENGTH_LONG).show();
            }
        });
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
        if (bank == null) {
            return;
        }
        binding.etBank.setText(getString(R.string.new_account_bank_display, bank.getName(), bank.getCode()));
        binding.tilAccountNumber.setHelperText(getString(bank.isInternal()
                ? R.string.new_account_number_helper_internal : R.string.new_account_number_helper_external));
        renderInfo(bank);
    }

    /** Hình thức, phí và thời gian nhận theo ngân hàng đang chọn (phí chính xác tính ở màn số tiền). */
    private void renderInfo(@Nullable Bank bank) {
        boolean internal = bank != null && bank.isInternal();
        binding.rowMethod.setValue(getString(internal
                ? R.string.new_account_method_internal : R.string.new_account_method_fast));
        long fee = internal ? viewModel.internalFee() : viewModel.minExternalFee();
        String feeText = fee == 0 ? getString(R.string.new_account_fee_free)
                : (internal ? Money.format(fee) : getString(R.string.new_account_fee_from, Money.format(fee)));
        binding.rowFee.setValue(feeText);
        binding.rowTime.setValue(getString(R.string.new_account_time_instant));
    }

    private void renderLookup(@NonNull TransferViewModel.LookupState state) {
        binding.tilAccountNumber.setError(null);
        boolean found = state.status == TransferViewModel.LookupState.Status.FOUND && state.recipient != null;
        binding.cardOwner.setVisibility(found ? View.VISIBLE : View.GONE);
        binding.btnContinue.setEnabled(found);
        switch (state.status) {
            case LOADING:
                binding.tilAccountNumber.setHelperText(getString(R.string.new_account_looking_up));
                break;
            case NOT_FOUND:
                binding.tilAccountNumber.setError(getString(R.string.new_account_not_found));
                break;
            case FOUND:
                binding.tvOwnerName.setText(state.recipient == null ? "" : state.recipient.getName());
                break;
            default:
                Bank bank = viewModel.getSelectedBank().getValue();
                binding.tilAccountNumber.setHelperText(getString(bank != null && bank.isInternal()
                        ? R.string.new_account_number_helper_internal : R.string.new_account_number_helper_external));
                break;
        }
        renderSaveButton(state);
    }

    private void renderSaveButton(@Nullable TransferViewModel.LookupState state) {
        if (binding == null) {
            return;
        }
        boolean found = state != null && state.status == TransferViewModel.LookupState.Status.FOUND
                && state.recipient != null;
        binding.btnSaveContact.setVisibility(found ? View.VISIBLE : View.GONE);
        if (found) {
            boolean saved = viewModel.isInContacts(state.recipient);
            binding.btnSaveContact.setEnabled(!saved);
            binding.btnSaveContact.setText(saved ? R.string.new_account_saved : R.string.new_account_save);
        }
    }

    private void continueWith(@NonNull Recipient recipient) {
        Account source = viewModel.getSourceAccount().getValue();
        if (recipient.isInternal() && source != null && recipient.getAccountNumber().equals(source.getNumber())) {
            Snackbar.make(binding.getRoot(), R.string.recipient_same_account, Snackbar.LENGTH_LONG).show();
            return;
        }
        viewModel.selectRecipient(recipient);
        NavHostFragment.findNavController(this).navigate(R.id.action_new_account_to_amount);
    }
}
