package com.example.mobilebanking.feature.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentEditProfileBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.usecase.SelfEditProfileUseCase;
import com.google.android.material.snackbar.Snackbar;

/**
 * Sửa thông tin cá nhân (Figma: Sửa thông tin cá nhân): khách chỉ sửa email và địa chỉ; số điện thoại, họ tên, CCCD, ngày
 * sinh do cán bộ. Kiểm tra form ở đây (email đúng định dạng, địa chỉ không rỗng) rồi sang Smart OTP; việc lưu nằm ở
 * {@link SelfEditProfileUseCase}.
 */
public class EditProfileFragment extends Fragment {

    private FragmentEditProfileBinding binding;
    private SelfEditViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEditProfileBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.profile_edit_graph), ServiceLocator.viewModelFactory())
                .get(SelfEditViewModel.class);
        Customer customer = viewModel.currentCustomer();
        if (customer == null || viewModel.getUser() == null) {
            view.post(() -> NavHostFragment.findNavController(this).popBackStack());
            return;
        }
        binding.tvInitial.setText(viewModel.getUser().getInitial());
        binding.tvName.setText(viewModel.getUser().getDisplayName());
        binding.tvCif.setText(getString(R.string.pe_cif, customer.getCif()));
        if (savedInstanceState == null) {
            binding.etEmail.setText(customer.getEmail());
            binding.etAddress.setText(customer.getAddress());
        }
        binding.btnSubmit.setOnClickListener(v -> submit(customer));
        viewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            SelfEditProfileUseCase.Error error = event.getContentIfNotHandled();
            if (error != null) {
                Snackbar.make(binding.getRoot(), messageFor(error), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    private void submit(@NonNull Customer customer) {
        FormUtils.hideKeyboard(requireActivity());
        String email = CustomerValidator.normalizeDigits(textOf(binding.etEmail.getText()));
        String address = CustomerValidator.normalizeName(textOf(binding.etAddress.getText()));
        binding.tilEmail.setError(null);
        binding.tilAddress.setError(null);
        boolean ok = true;
        if (email.isEmpty()) {
            binding.tilEmail.setError(getString(R.string.pe_err_email_empty));
            ok = false;
        } else if (CustomerValidator.validateEmail(email) != null) {
            binding.tilEmail.setError(getString(R.string.pe_err_email_format));
            ok = false;
        }
        if (address.isEmpty()) {
            binding.tilAddress.setError(getString(R.string.pe_err_address_empty));
            ok = false;
        } else if (CustomerValidator.validateAddress(address) != null) {
            binding.tilAddress.setError(getString(R.string.pe_err_address_long, CustomerValidator.MAX_ADDRESS_LENGTH));
            ok = false;
        }
        if (!ok) {
            return;
        }
        if (email.equals(customer.getEmail()) && address.equals(customer.getAddress())) {
            Snackbar.make(binding.getRoot(), R.string.pe_err_no_change, Snackbar.LENGTH_LONG).show();
            return;
        }
        viewModel.prepare(email, address);
        NavHostFragment.findNavController(this).navigate(R.id.action_edit_profile_to_smart_otp);
    }

    @NonNull
    private static String textOf(@Nullable CharSequence text) {
        return text == null ? "" : text.toString();
    }

    @NonNull
    private String messageFor(@NonNull SelfEditProfileUseCase.Error error) {
        switch (error) {
            case OTP_REQUIRED:
                return getString(R.string.pe_failed_otp);
            case SERVICE_UNAVAILABLE:
                return getString(R.string.pe_failed_unavailable);
            case NO_CHANGE:
                return getString(R.string.pe_err_no_change);
            default:
                return getString(R.string.pe_failed_generic);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
