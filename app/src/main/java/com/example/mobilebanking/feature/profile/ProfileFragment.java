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

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.data.DebugSettings;
import com.example.mobilebanking.databinding.FragmentProfileBinding;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.core.security.LoginGate;
import com.google.android.material.snackbar.Snackbar;
import com.example.mobilebanking.ui.dialog.LogoutConfirmDialog;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Cá nhân: thẻ người dùng và các nhóm cài đặt (thông tin cá nhân, đổi mật khẩu, Smart OTP, danh bạ, hạn mức, thiết bị).
 * "Đăng xuất" xóa phiên và quay về Login, xóa toàn bộ back stack.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private ProfileViewModel viewModel;
    private boolean updatingBiometric;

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

        open(binding.btnEditProfile, R.id.personalInfoFragment);
        open(binding.rowPersonalInfo, R.id.personalInfoFragment);
        open(binding.rowChangePassword, R.id.changePasswordFragment);
        open(binding.rowSmartOtp, R.id.smartOtpManageFragment);
        open(binding.rowBeneficiaries, R.id.beneficiaryListFragment);
        open(binding.rowLimits, R.id.settings_graph);
        open(binding.rowDevices, R.id.devicesFragment);
        setupBiometricLogin(user);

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

        MaterialSwitch fixedOtpToggle = binding.rowAllowFixedOtp.getSwitch();
        fixedOtpToggle.setChecked(settings.isAllowFixedOtp());
        fixedOtpToggle.setOnCheckedChangeListener((button, checked) -> settings.setAllowFixedOtp(checked));
        binding.rowAllowFixedOtp.setOnClickListener(v -> fixedOtpToggle.toggle());

        open(binding.rowEkycLab, R.id.ekycLabFragment);
    }

    private void open(@NonNull View row, int destination) {
        row.setOnClickListener(v -> NavHostFragment.findNavController(this).navigate(destination));
    }

    /**
     * "Đăng nhập sinh trắc học": bật thì phải qua BiometricPrompt thật; trạng thái lưu trong SharedPreferences theo số
     * điện thoại. Màn Login chỉ cho đăng nhập sinh trắc khi đã bật ở đây và thiết bị còn tin cậy.
     */
    private void setupBiometricLogin(@NonNull User user) {
        String phone = user.getPhone();
        if (phone == null) {
            binding.rowBiometric.setVisibility(View.GONE);
            return;
        }
        MaterialSwitch toggle = binding.rowBiometric.getSwitch();
        toggle.setChecked(ServiceLocator.securityPreferences().isBiometricLoginEnabled(phone)
                && LoginGate.isEnrolled(requireContext(), phone));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (updatingBiometric) {
                return;
            }
            if (!checked) {
                // Tắt: xóa khóa Keystore; token Firebase bị hủy ở lần đăng xuất kế tiếp (logout() không giữ token nữa)
                LoginGate.disable(requireContext(), phone);
                ServiceLocator.securityPreferences().setBiometricLoginEnabled(phone, false);
                return;
            }
            LoginGate.enable(requireActivity(), phone, new LoginGate.EnableCallback() {
                @Override
                public void onEnabled() {
                    ServiceLocator.securityPreferences().setBiometricLoginEnabled(phone, true);
                }

                @Override
                public void onFailure() {
                    if (binding == null) {
                        return;
                    }
                    Snackbar.make(binding.getRoot(), R.string.login_bio_enable_failed, Snackbar.LENGTH_LONG).show();
                    updatingBiometric = true;
                    toggle.setChecked(false);
                    updatingBiometric = false;
                }
            });
        });
        binding.rowBiometric.setOnClickListener(v -> toggle.toggle());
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
