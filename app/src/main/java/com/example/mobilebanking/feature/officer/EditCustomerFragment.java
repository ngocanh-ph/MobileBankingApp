package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentEditCustomerBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.usecase.UpdateProfileUseCase;

/**
 * Sửa thông tin khách (Figma: Officer · Sửa thông tin khách): chỉ sửa số điện thoại, email, địa chỉ; họ tên, CCCD,
 * ngày sinh khớp eKYC nên không có ô nhập. Bắt buộc nhập lý do; lưu qua {@link UpdateProfileUseCase} (ghi audit
 * EDIT_CUSTOMER với giá trị trước và sau).
 */
public class EditCustomerFragment extends OfficerFragment {

    private FragmentEditCustomerBinding binding;
    private OfficerViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEditCustomerBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();

        Customer customer = viewModel.getSelectedCustomer().getValue();
        if (customer == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.customerCard.bind(customer);
        binding.customerCard.setClickable(false);
        if (savedInstanceState == null) {
            binding.etPhone.setText(customer.getPhone());
            binding.etEmail.setText(customer.getEmail());
            binding.etAddress.setText(customer.getAddress());
        }
        clearErrorOnEdit(binding.etPhone, binding.tilPhone);
        clearErrorOnEdit(binding.etEmail, binding.tilEmail);
        clearErrorOnEdit(binding.etAddress, binding.tilAddress);
        clearErrorOnEdit(binding.etReason, binding.tilReason);

        binding.btnSave.setOnClickListener(v -> save());
        binding.etReason.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                save();
                return true;
            }
            return false;
        });
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> binding.btnSave.setEnabled(!Boolean.TRUE.equals(busy)));
        viewModel.getEditEvents().observe(getViewLifecycleOwner(), event -> {
            UpdateProfileUseCase.Result result = event.getContentIfNotHandled();
            if (result != null) {
                onResult(result);
            }
        });
    }

    private void save() {
        hideKeyboard();
        viewModel.saveCustomerEdits(textOf(binding.etPhone), textOf(binding.etEmail), textOf(binding.etAddress),
                textOf(binding.etReason));
    }

    private void onResult(@NonNull UpdateProfileUseCase.Result result) {
        if (result.isSuccess()) {
            Toast.makeText(requireContext(), R.string.edit_customer_saved, Toast.LENGTH_SHORT).show();
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        UpdateProfileUseCase.Error error = result.getError();
        if (error == null) {
            return;
        }
        switch (error) {
            case INVALID_PHONE:
                binding.tilPhone.setError(customerFieldMessage(result.getDetail(),
                        R.string.customer_error_phone_empty, R.string.customer_error_phone_invalid,
                        R.string.customer_error_phone_invalid));
                break;
            case DUPLICATE_PHONE:
                binding.tilPhone.setError(getString(R.string.edit_customer_error_duplicate_phone));
                break;
            case INVALID_EMAIL:
                binding.tilEmail.setError(getString(R.string.customer_error_email_invalid));
                break;
            case INVALID_ADDRESS:
                binding.tilAddress.setError(getString(R.string.customer_error_address_invalid));
                break;
            case REASON_REQUIRED:
                binding.tilReason.setError(getString(R.string.edit_customer_error_reason_empty));
                break;
            case REASON_TOO_LONG:
                binding.tilReason.setError(getString(R.string.edit_customer_error_reason_long));
                break;
            case NO_CHANGE:
                Toast.makeText(requireContext(), R.string.edit_customer_error_no_change, Toast.LENGTH_SHORT).show();
                break;
            case FORBIDDEN:
                Toast.makeText(requireContext(), R.string.officer_error_forbidden, Toast.LENGTH_SHORT).show();
                break;
            case SERVICE_UNAVAILABLE:
                Toast.makeText(requireContext(), R.string.officer_error_service_unavailable, Toast.LENGTH_SHORT)
                        .show();
                break;
            default:
                Toast.makeText(requireContext(), R.string.officer_error_customer_not_found, Toast.LENGTH_SHORT)
                        .show();
                break;
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
