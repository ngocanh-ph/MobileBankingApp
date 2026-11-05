package com.example.mobilebanking.feature.auth;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.ButtonLoading;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentNewDeviceBinding;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.feature.settings.BiometricHelper;
import com.google.android.material.snackbar.Snackbar;

/**
 * Xác thực thiết bị mới bằng vân tay (BIOMETRIC_STRONG qua BiometricPrompt), không còn OTP 6 số vì không có dịch vụ
 * SMS miễn phí. Sau đó khách tạo PIN Smart OTP mới; thiết bị chỉ được tin cậy khi PIN đã tạo. Màn bảo mật nên bật
 * FLAG_SECURE.
 */
public class NewDeviceFragment extends AuthFragment {

    private FragmentNewDeviceBinding binding;
    private AuthViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentNewDeviceBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authViewModel();
        if (viewModel.getPendingLogin() == null) {
            // Phiên đăng nhập dở đã mất (ví dụ tiến trình bị hệ thống hủy): quay lại Login
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(R.id.loginFragment, false));
            return;
        }

        binding.btnConfirm.setOnClickListener(v -> startFingerprint());
        binding.btnCancel.setOnClickListener(v -> {
            viewModel.cancelLogin();
            NavHostFragment.findNavController(this).popBackStack(R.id.loginFragment, false);
        });

        viewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                ButtonLoading.set(binding.btnConfirm, Boolean.TRUE.equals(loading),
                        R.string.new_device_confirm, R.string.login_loading));
        viewModel.getDeviceEvents().observe(getViewLifecycleOwner(), this::onVerifyEvent);
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
    }

    @Override
    public void onStop() {
        super.onStop();
        SecureWindow.disable(requireActivity());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }

    private void startFingerprint() {
        boolean available = BiometricHelper.isFingerprintAvailable(requireContext());
        // Máy ảo chưa có vân tay: chỉ bản debug có công tắc "cho phép OTP cố định" mới được giả lập
        if (!available && BuildConfig.DEBUG && ServiceLocator.debugSettings().isAllowFixedOtp()) {
            viewModel.verifyDeviceBiometric();
            return;
        }
        if (!available) {
            showError(getString(R.string.new_device_no_fingerprint));
            return;
        }
        BiometricHelper.authenticateFingerprint(requireActivity(), R.string.bio_prompt_new_device,
                () -> {
                    if (binding != null) {
                        showError(null);
                        viewModel.verifyDeviceBiometric();
                    }
                }, () -> showError(getString(R.string.bio_failed)));
    }

    private void onVerifyEvent(Event<Resource<LoginResult>> event) {
        Resource<LoginResult> resource = event.getContentIfNotHandled();
        if (resource == null || binding == null) {
            return;
        }
        if (resource.status == Resource.Status.ERROR) {
            showError(resource.message);
        } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
            NavController nav = NavHostFragment.findNavController(this);
            nav.navigate(resource.data.requiresSmartOtpSetup()
                    ? R.id.action_new_device_to_smart_otp_setup
                    : R.id.action_new_device_to_home);
        }
    }

    /** message = null thì xóa lỗi. */
    private void showError(@Nullable String message) {
        if (binding == null) {
            return;
        }
        binding.tvDeviceError.setText(message);
        binding.tvDeviceError.setVisibility(message == null ? View.GONE : View.VISIBLE);
    }
}
