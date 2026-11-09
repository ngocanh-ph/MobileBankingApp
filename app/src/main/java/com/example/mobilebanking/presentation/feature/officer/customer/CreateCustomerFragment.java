package com.example.mobilebanking.presentation.feature.officer.customer;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentCreateCustomerBinding;
import com.example.mobilebanking.domain.service.address.VnAddressBook;
import com.example.mobilebanking.presentation.common.dialog.SearchPickerSheet;
import com.example.mobilebanking.presentation.common.util.DateTextWatcher;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/** Tạo khách hàng, bước 1/3: nhập thông tin (Figma: Tạo khách hàng · Thông tin). Báo lỗi ở từng ô. */
public class CreateCustomerFragment extends OfficerFragment {

    private FragmentCreateCustomerBinding binding;
    private static final String STATE_PROVINCE = "province";
    private static final String STATE_WARD = "ward";

    private OfficerViewModel viewModel;
    @Nullable
    private String province;
    @Nullable
    private String ward;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCreateCustomerBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();

        binding.etDob.addTextChangedListener(new DateTextWatcher());
        clearErrorOnEdit(binding.etName, binding.tilName);
        clearErrorOnEdit(binding.etCccd, binding.tilCccd);
        clearErrorOnEdit(binding.etDob, binding.tilDob);
        clearErrorOnEdit(binding.etPhone, binding.tilPhone);
        clearErrorOnEdit(binding.etEmail, binding.tilEmail);
        clearErrorOnEdit(binding.etStreet, binding.tilStreet);

        VnAddressBook book = ServiceLocator.addressBook();
        binding.etProvince.setOnClickListener(v -> SearchPickerSheet.show(requireContext(),
                R.string.picker_province_title, R.string.picker_province_hint, book.provinces(), province, picked -> {
                    if (!picked.equals(province)) {
                        ward = null; // đổi tỉnh thì phải chọn lại phường/xã
                        binding.etWard.setText("");
                    }
                    province = picked;
                    binding.etProvince.setText(picked);
                    binding.tilProvince.setError(null);
                }));
        binding.tilProvince.setEndIconOnClickListener(v -> binding.etProvince.performClick());
        binding.etWard.setOnClickListener(v -> {
            if (province == null) {
                binding.tilProvince.setError(getString(R.string.pe_err_province));
                return;
            }
            SearchPickerSheet.show(requireContext(), R.string.picker_ward_title, R.string.picker_ward_hint,
                    book.wardsOf(province), ward, picked -> {
                        ward = picked;
                        binding.etWard.setText(picked);
                        binding.tilWard.setError(null);
                    });
        });
        binding.tilWard.setEndIconOnClickListener(v -> binding.etWard.performClick());
        if (savedInstanceState != null) {
            province = savedInstanceState.getString(STATE_PROVINCE);
            ward = savedInstanceState.getString(STATE_WARD);
        }

        viewModel.getDuplicateChecks().observe(getViewLifecycleOwner(), event -> {
            OfficerViewModel.DuplicateCheck check = event.getContentIfNotHandled();
            if (check != null && binding != null) {
                onDuplicateCheck(check);
            }
        });
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> {
            if (binding != null) {
                binding.btnContinue.setEnabled(!Boolean.TRUE.equals(busy));
            }
        });
        binding.btnContinue.setOnClickListener(v -> submit());
        binding.etStreet.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PROVINCE, province);
        outState.putString(STATE_WARD, ward);
    }

    private void submit() {
        hideKeyboard();
        // Địa chỉ gồm Tỉnh/Thành phố và Phường/Xã bắt buộc chọn, số nhà và tên đường không bắt buộc
        boolean addressOk = true;
        if (province == null) {
            binding.tilProvince.setError(getString(R.string.pe_err_province));
            addressOk = false;
        }
        if (ward == null) {
            binding.tilWard.setError(getString(R.string.pe_err_ward));
            addressOk = false;
        }
        String address = addressOk ? VnAddressBook.compose(textOf(binding.etStreet), ward, province) : "";
        OfficerViewModel.CustomerFormErrors errors = viewModel.submitCustomerForm(
                textOf(binding.etName), textOf(binding.etCccd), textOf(binding.etDob), textOf(binding.etPhone),
                textOf(binding.etEmail), address.isEmpty() ? "-" : address);
        binding.tilName.setError(customerFieldMessage(errors.fullName, R.string.customer_error_name_empty,
                R.string.customer_error_name_invalid, R.string.customer_error_name_invalid));
        binding.tilCccd.setError(customerFieldMessage(errors.nationalId, R.string.customer_error_cccd_empty,
                R.string.customer_error_cccd_invalid, R.string.customer_error_cccd_invalid));
        binding.tilDob.setError(customerFieldMessage(errors.dateOfBirth, R.string.customer_error_dob_empty,
                R.string.customer_error_dob_invalid, R.string.customer_error_dob_range));
        binding.tilPhone.setError(customerFieldMessage(errors.phone, R.string.customer_error_phone_empty,
                R.string.customer_error_phone_invalid, R.string.customer_error_phone_invalid));
        binding.tilEmail.setError(customerFieldMessage(errors.email, R.string.customer_error_email_invalid,
                R.string.customer_error_email_invalid, R.string.customer_error_email_invalid));
        binding.tilStreet.setError(customerFieldMessage(errors.address, R.string.customer_error_address_invalid,
                R.string.customer_error_address_invalid, R.string.customer_error_address_invalid));
        if (!errors.hasErrors() && addressOk) {
            // Trùng số điện thoại/CCCD báo ngay tại trang này, không cho sang bước CCCD
            viewModel.checkCustomerDuplicates(textOf(binding.etPhone), textOf(binding.etCccd));
        }
    }

    private void onDuplicateCheck(@NonNull OfficerViewModel.DuplicateCheck check) {
        if (check.error != null) {
            MavToast.make(binding.getRoot(), messageFor(check.error), Snackbar.LENGTH_LONG).show();
            return;
        }
        binding.tilPhone.setError(check.phoneTaken ? getString(R.string.officer_error_duplicate_phone) : null);
        binding.tilCccd.setError(check.nationalIdTaken ? getString(R.string.officer_error_duplicate_cccd) : null);
        if (check.isClear()) {
            NavHostFragment.findNavController(this).navigate(R.id.action_create_customer_to_ekyc);
        } else if (check.phoneTaken) {
            binding.etPhone.requestFocus();
        } else {
            binding.etCccd.requestFocus();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
