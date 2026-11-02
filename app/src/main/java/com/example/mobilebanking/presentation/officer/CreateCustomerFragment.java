package com.example.mobilebanking.presentation.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentCreateCustomerBinding;
import com.example.mobilebanking.presentation.common.util.DateTextWatcher;

/** Tạo khách hàng, bước 1/3: nhập thông tin (Figma: Tạo khách hàng · Thông tin). Báo lỗi ở từng ô. */
public class CreateCustomerFragment extends OfficerFragment {

    private FragmentCreateCustomerBinding binding;
    private OfficerViewModel viewModel;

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
        clearErrorOnEdit(binding.etAddress, binding.tilAddress);

        binding.btnContinue.setOnClickListener(v -> submit());
        binding.etAddress.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
    }

    private void submit() {
        hideKeyboard();
        OfficerViewModel.CustomerFormErrors errors = viewModel.submitCustomerForm(
                textOf(binding.etName), textOf(binding.etCccd), textOf(binding.etDob), textOf(binding.etPhone),
                textOf(binding.etEmail), textOf(binding.etAddress));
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
        binding.tilAddress.setError(customerFieldMessage(errors.address, R.string.customer_error_address_invalid,
                R.string.customer_error_address_invalid, R.string.customer_error_address_invalid));
        if (!errors.hasErrors()) {
            NavHostFragment.findNavController(this).navigate(R.id.action_create_customer_to_ekyc);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
