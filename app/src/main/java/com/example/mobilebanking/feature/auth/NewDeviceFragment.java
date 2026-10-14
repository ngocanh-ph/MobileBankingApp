package com.example.mobilebanking.feature.auth;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ui.ButtonLoading;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.data.MockAuthRepository;
import com.example.mobilebanking.databinding.FragmentNewDeviceBinding;
import com.example.mobilebanking.domain.model.LoginResult;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

/** Xác thực thiết bị mới bằng OTP 6 số. Màn có OTP nên bật FLAG_SECURE. */
public class NewDeviceFragment extends AuthFragment {

    private static final long RESEND_SECONDS = 45;

    private FragmentNewDeviceBinding binding;
    private AuthViewModel viewModel;
    private CountDownTimer resendTimer;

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

        binding.tvNewDeviceBody.setText(getString(R.string.new_device_body, viewModel.getPendingPhoneSuffix()));
        binding.otpInput.setOnCodeChangedListener((code, complete) -> showOtpError(null));
        binding.btnConfirm.setOnClickListener(v -> viewModel.verifyOtp(binding.otpInput.getCode()));
        binding.btnCancel.setOnClickListener(v -> {
            viewModel.cancelLogin();
            NavHostFragment.findNavController(this).popBackStack(R.id.loginFragment, false);
        });
        binding.tvResend.setOnClickListener(v -> viewModel.resendOtp());

        viewModel.getOtpError().observe(getViewLifecycleOwner(), error ->
                showOtpError(message(error, R.string.error_otp_incomplete)));
        viewModel.getLoading().observe(getViewLifecycleOwner(), loading ->
                ButtonLoading.set(binding.btnConfirm, Boolean.TRUE.equals(loading),
                        R.string.new_device_confirm, R.string.login_loading));
        viewModel.getOtpEvents().observe(getViewLifecycleOwner(), this::onOtpEvent);
        viewModel.getResendEvents().observe(getViewLifecycleOwner(), this::onResendEvent);

        startResendCountdown();
        binding.otpInput.requestInputFocus();
        showDebugOtpHint();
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
        if (resendTimer != null) {
            resendTimer.cancel();
            resendTimer = null;
        }
        binding = null;
    }

    private void onOtpEvent(Event<Resource<LoginResult>> event) {
        Resource<LoginResult> resource = event.getContentIfNotHandled();
        if (resource == null) {
            return;
        }
        if (resource.status == Resource.Status.ERROR) {
            binding.otpInput.clear();
            showOtpError(resource.message);
        } else if (resource.status == Resource.Status.SUCCESS && resource.data != null) {
            NavController nav = NavHostFragment.findNavController(this);
            nav.navigate(resource.data.requiresSmartOtpSetup()
                    ? R.id.action_new_device_to_smart_otp_setup
                    : R.id.action_new_device_to_home);
        }
    }

    private void onResendEvent(Event<Resource<Boolean>> event) {
        Resource<Boolean> resource = event.getContentIfNotHandled();
        if (resource != null && resource.status == Resource.Status.SUCCESS) {
            binding.otpInput.clear();
            Snackbar.make(binding.getRoot(), R.string.new_device_resent, Snackbar.LENGTH_SHORT).show();
            startResendCountdown();
        }
    }

    /** Chỉ bản debug: nhắc mã OTP của MockAuthRepository. Bản release không hiện. */
    private void showDebugOtpHint() {
        if (!BuildConfig.DEBUG) {
            return;
        }
        Snackbar.make(binding.getRoot(),
                getString(R.string.new_device_debug_otp, MockAuthRepository.MOCK_OTP),
                Snackbar.LENGTH_LONG).show();
    }

    /** message = null thì xóa lỗi. */
    private void showOtpError(@Nullable String message) {
        if (binding == null) {
            return;
        }
        binding.tvOtpError.setText(message);
        binding.tvOtpError.setVisibility(message == null ? View.GONE : View.VISIBLE);
        binding.otpInput.setError(message != null);
    }

    private void startResendCountdown() {
        if (resendTimer != null) {
            resendTimer.cancel();
        }
        binding.tvResend.setEnabled(false);
        binding.tvResend.setTextColor(ContextCompat.getColor(requireContext(), R.color.mav_text_secondary));
        resendTimer = new CountDownTimer(RESEND_SECONDS * 1000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (binding == null) {
                    return;
                }
                long seconds = (millisUntilFinished + 999) / 1000;
                String time = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
                binding.tvResend.setText(getString(R.string.new_device_resend_countdown, time));
            }

            @Override
            public void onFinish() {
                if (binding == null) {
                    return;
                }
                binding.tvResend.setText(R.string.new_device_resend);
                binding.tvResend.setTextColor(ContextCompat.getColor(requireContext(), R.color.mav_text_brand));
                binding.tvResend.setEnabled(true);
            }
        }.start();
    }
}
