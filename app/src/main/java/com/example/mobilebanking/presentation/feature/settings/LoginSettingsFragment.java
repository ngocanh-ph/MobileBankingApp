package com.example.mobilebanking.presentation.feature.settings;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentLoginSettingsBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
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
 * Cài đặt đăng nhập (Figma V3 · 07): ghi nhớ số điện thoại ở màn Đăng nhập. Không lưu mật khẩu.
 */
public class LoginSettingsFragment extends Fragment {

    private FragmentLoginSettingsBinding binding;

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
        setupRemember(user);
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
