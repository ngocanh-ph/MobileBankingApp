package com.example.mobilebanking.presentation.feature.settings;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentLoginSettingsBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.auth.LoginGate;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;

/**
 * Cài đặt đăng nhập (Figma V3 · 07): đăng nhập bằng sinh trắc học của thiết bị và ghi nhớ số điện thoại. Không lưu mật
 * khẩu. Bật sinh trắc phải qua BiometricPrompt thật; trạng thái lưu theo số điện thoại, màn Đăng nhập chỉ cho dùng khi đã
 * bật ở đây và thiết bị còn tin cậy.
 */
public class LoginSettingsFragment extends Fragment {

    private FragmentLoginSettingsBinding binding;
    private boolean updatingBiometric;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentLoginSettingsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = ServiceLocator.authRepository().getCurrentUser();
        if (user == null || user.getPhone() == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        setupBiometricLogin(user.getPhone());
        setupRemember(user);
    }

    private void setupBiometricLogin(@NonNull String phone) {
        MaterialSwitch toggle = binding.rowBiometricLogin.getSwitch();
        toggle.setChecked(ServiceLocator.securityPreferences().isBiometricLoginEnabled(phone)
                && LoginGate.isEnrolled(requireContext(), phone));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (updatingBiometric) {
                return;
            }
            if (!checked) {
                // Tắt: xóa khóa Keystore; token Firebase bị hủy ở lần đăng xuất kế tiếp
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
                    MavToast.make(binding.getRoot(), R.string.login_bio_enable_failed, Snackbar.LENGTH_LONG).show();
                    updatingBiometric = true;
                    toggle.setChecked(false);
                    updatingBiometric = false;
                }
            });
        });
        binding.rowBiometricLogin.setOnClickListener(v -> toggle.toggle());
    }

    private void setupRemember(@NonNull User user) {
        MaterialSwitch toggle = binding.rowRememberPhone.getSwitch();
        toggle.setChecked(ServiceLocator.loginPreferences().isRememberEnabled());
        toggle.setOnCheckedChangeListener((button, checked) ->
                ServiceLocator.loginPreferences().setRememberEnabled(checked, user.getPhone(), user.getDisplayName(), user.getId()));
        binding.rowRememberPhone.setOnClickListener(v -> toggle.toggle());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
