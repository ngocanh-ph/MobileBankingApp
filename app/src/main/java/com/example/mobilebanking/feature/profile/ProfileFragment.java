package com.example.mobilebanking.feature.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.data.DebugSettings;
import com.example.mobilebanking.databinding.FragmentProfileBinding;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.feature.placeholder.PlaceholderFragment;
import com.example.mobilebanking.ui.dialog.LogoutConfirmDialog;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Cá nhân: thẻ người dùng và các nhóm cài đặt (Section 08 chưa làm nên dẫn tới màn tạm).
 * "Đăng xuất" xóa phiên và quay về Login, xóa toàn bộ back stack.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private ProfileViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(ProfileViewModel.class);
        User user = viewModel.getUser();
        if (user == null) {
            logoutToLogin();
            return;
        }
        binding.tvAvatar.setText(user.getInitial());
        binding.tvName.setText(user.getDisplayName());
        binding.tvRole.setText(roleLabel(user));

        open(binding.btnEditProfile, R.string.placeholder_title_personal_info);
        open(binding.rowPersonalInfo, R.string.placeholder_title_personal_info);
        open(binding.rowChangePassword, R.string.placeholder_title_change_password);
        open(binding.rowSmartOtp, R.string.placeholder_title_smart_otp);
        open(binding.rowBeneficiaries, R.string.placeholder_title_beneficiaries);
        open(binding.rowLimits, R.string.placeholder_title_transaction_limits);
        open(binding.rowDevices, R.string.placeholder_title_devices);
        // Công tắc sinh trắc chỉ đổi trạng thái hiển thị; đăng nhập sinh trắc nằm trong backlog
        binding.rowBiometric.setOnClickListener(v -> binding.rowBiometric.getSwitch().toggle());

        setupDebugSettings();

        binding.rowLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            viewModel.logout();
            logoutToLogin();
        }));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    /** "Giả lập thiết bị mới" chỉ có ở bản debug; bản release giữ nguyên ẩn. */
    private void setupDebugSettings() {
        if (!BuildConfig.DEBUG) {
            return;
        }
        binding.tvDebugLabel.setVisibility(View.VISIBLE);
        binding.cardDebug.setVisibility(View.VISIBLE);
        DebugSettings settings = ServiceLocator.debugSettings();
        MaterialSwitch toggle = binding.rowSimulateNewDevice.getSwitch();
        toggle.setChecked(settings.isSimulateNewDevice());
        toggle.setOnCheckedChangeListener((button, checked) -> settings.setSimulateNewDevice(checked));
        binding.rowSimulateNewDevice.setOnClickListener(v -> toggle.toggle());

        MaterialSwitch errorToggle = binding.rowSimulateTransferError.getSwitch();
        errorToggle.setChecked(settings.isSimulateTransferError());
        errorToggle.setOnCheckedChangeListener((button, checked) -> settings.setSimulateTransferError(checked));
        binding.rowSimulateTransferError.setOnClickListener(v -> errorToggle.toggle());
    }

    private void open(@NonNull View row, @StringRes int titleRes) {
        row.setOnClickListener(v -> PlaceholderFragment.open(this, titleRes));
    }

    private String roleLabel(@NonNull User user) {
        if (user.getRole() == Role.OFFICER) {
            return getString(R.string.role_officer);
        }
        String cif = user.getCustomerCode();
        return cif == null ? getString(R.string.role_customer)
                : getString(R.string.profile_role_customer_cif, cif);
    }

    private void logoutToLogin() {
        NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
    }
}
