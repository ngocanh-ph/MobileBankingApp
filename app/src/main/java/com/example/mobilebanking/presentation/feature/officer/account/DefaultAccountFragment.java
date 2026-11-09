package com.example.mobilebanking.presentation.feature.officer.account;

import com.example.mobilebanking.R;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentDefaultAccountBinding;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.MoneyTextWatcher;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Tạo khách hàng, bước 3/3 (Figma V3: Tài khoản thanh toán mặc định): hiện thông tin tài khoản sẽ tự mở khi hoàn tất
 * (số tài khoản tự sinh, hạn mức mặc định) và ô nạp tiền mặt ban đầu (không bắt buộc). Bấm Hoàn tất thì lưu khách cùng tài
 * khoản thanh toán rồi sang màn kết quả; khách muốn có thêm tài khoản thì mở ở mục Mở tài khoản.
 */
public class DefaultAccountFragment extends OfficerFragment {

    private static final int MAX_AMOUNT_DIGITS = 12;

    private FragmentDefaultAccountBinding binding;
    private OfficerViewModel officer;
    private long initialAmount;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentDefaultAccountBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        officer = officerViewModel();
        if (!officer.hasCustomerDraft() || !officer.isCccdComplete()) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.rowType.setValue(getString(R.string.da_type_value));
        binding.rowNumber.setValue(getString(R.string.da_number_value));
        binding.rowLimit.setValue(getString(R.string.da_limit_value, Money.format(Account.DEFAULT_PER_TXN_LIMIT)));
        binding.rowStatus.setValue(getString(R.string.da_status_value));
        binding.etInitial.addTextChangedListener(new MoneyTextWatcher(MAX_AMOUNT_DIGITS, value -> initialAmount = value));
        binding.btnFinish.setOnClickListener(v -> {
            hideKeyboard();
            officer.finishCreateCustomer(initialAmount);
        });
        officer.getBusy().observe(getViewLifecycleOwner(), busy -> binding.btnFinish.setEnabled(!Boolean.TRUE.equals(busy)));
        officer.getSubmitEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerViewModel.SubmitResult result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            if (result.summary != null) {
                NavHostFragment.findNavController(this).navigate(R.id.action_default_account_to_success);
            } else if (result.error != null) {
                // Trùng số điện thoại hoặc CCCD: quay lại sửa thông tin
                MavToast.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
                NavHostFragment.findNavController(this).popBackStack(R.id.createCustomerFragment, false);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
