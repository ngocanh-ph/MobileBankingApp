package com.example.mobilebanking.feature.authstep;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.security.SmartOtpBiometrics;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.security.SecretStore;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentSmartOtpBinding;
import com.example.mobilebanking.data.MockOtpVerifier;
import com.example.mobilebanking.ui.components.PinKeypadView;
import com.google.android.material.snackbar.Snackbar;

/**
 * Nhập PIN Smart OTP 6 số để xác nhận một giao dịch (chuyển tiền hoặc thanh toán tiện ích, qua {@link AuthStepHost}).
 * Đúng thì gửi giao dịch (hiện loading, khóa Back); sai quá số lần cho phép thì sang màn Thất bại.
 */
public class SmartOtpFragment extends AuthStepFragment {

    private static final int PIN_LENGTH = 6;

    private FragmentSmartOtpBinding binding;
    private AuthStepHost viewModel;
    private final StringBuilder pin = new StringBuilder();
    private boolean processing;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSmartOtpBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authHost();
        if (!viewModel.isReadyForAuthentication()) {
            int fallback = viewModel.fallbackDestination();
            view.post(() -> NavHostFragment.findNavController(this).popBackStack(fallback, false));
            return;
        }
        binding.tvOtpBody.setText(viewModel.otpPrompt(requireContext()));

        // Đang xử lý thì chặn Back để tránh bỏ dở giữa chừng
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(),
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (!processing) {
                            setEnabled(false);
                            requireActivity().getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                });

        binding.pinKeypad.setOnPinKeyListener(new PinKeypadView.OnKeyListener() {
            @Override
            public void onDigit(int digit) {
                if (!processing && pin.length() < PIN_LENGTH) {
                    pin.append(digit);
                    binding.tvOtpError.setVisibility(View.INVISIBLE);
                    binding.pinDots.setFilledCount(pin.length());
                    if (pin.length() == PIN_LENGTH) {
                        submit();
                    }
                }
            }

            @Override
            public void onDelete() {
                if (!processing && pin.length() > 0) {
                    pin.deleteCharAt(pin.length() - 1);
                    binding.pinDots.setFilledCount(pin.length());
                }
            }

            @Override
            public void onFingerprint() {
                if (!processing) {
                    unlockWithFingerprint();
                }
            }
        });
        setupFingerprint(savedInstanceState == null);

        viewModel.getProcessing().observe(getViewLifecycleOwner(), value -> {
            processing = Boolean.TRUE.equals(value);
            binding.processingOverlay.setVisibility(processing ? View.VISIBLE : View.GONE);
        });
        viewModel.getAuthResultEvents().observe(getViewLifecycleOwner(), event -> {
            Boolean success = event.getContentIfNotHandled();
            if (success != null) {
                NavHostFragment.findNavController(this).navigate(success
                        ? R.id.action_smart_otp_to_success : R.id.action_smart_otp_to_fail);
            }
        });

        if (BuildConfig.DEBUG && savedInstanceState == null && ServiceLocator.debugSettings().isAllowFixedOtp()) {
            Snackbar.make(binding.getRoot(),
                    getString(R.string.transfer_otp_debug_hint, MockOtpVerifier.ACCEPTED_CODE),
                    Snackbar.LENGTH_INDEFINITE).setAction(android.R.string.ok, v -> { }).show();
        }
    }

    private void submit() {
        String code = pin.toString();
        pin.setLength(0);
        AuthStepHost.OtpOutcome outcome = viewModel.onOtpEntered(code);
        binding.pinDots.setFilledCount(0);
        showOutcome(outcome);
    }

    /** Báo lỗi theo kết quả nhập: sai (còn mấy lần), đang khóa (còn bao lâu), khóa tài khoản, chưa kích hoạt. */
    private void showOutcome(@NonNull AuthStepHost.OtpOutcome outcome) {
        if (binding == null) {
            return;
        }
        if (outcome == AuthStepHost.OtpOutcome.WRONG) {
            binding.tvOtpError.setText(getString(R.string.transfer_otp_wrong, viewModel.remainingOtpAttempts()));
            binding.tvOtpError.setVisibility(View.VISIBLE);
        } else if (outcome == AuthStepHost.OtpOutcome.LOCKED) {
            OtpAttempts attempts = viewModel.otpAttempts();
            if (attempts.isAccountLocked()) {
                binding.tvOtpError.setText(R.string.transfer_otp_account_locked);
            } else if (attempts.isNotActive()) {
                binding.tvOtpError.setText(R.string.transfer_otp_not_active);
            } else {
                long seconds = Math.max(1, attempts.lockedFor().getSeconds());
                binding.tvOtpError.setText(getString(R.string.transfer_otp_locked, seconds / 60, seconds % 60));
            }
            binding.tvOtpError.setVisibility(View.VISIBLE);
        }
    }

    // ---- Mở khóa bằng vân tay (khóa Keystore gắn sinh trắc học) ----

    @Nullable
    private String currentUserId() {
        User user = ServiceLocator.authRepository().getCurrentUser();
        return user == null ? null : user.getId();
    }

    private boolean fingerprintReady() {
        String uid = currentUserId();
        return uid != null && SmartOtpBiometrics.isAvailable(requireContext())
                && ServiceLocator.securityPreferences().isOtpBiometricEnabled(uid)
                && ServiceLocator.smartOtpManager().hasBiometric(uid);
    }

    private void setupFingerprint(boolean autoPrompt) {
        boolean ready = fingerprintReady();
        binding.pinKeypad.setFingerprintVisible(ready);
        if (ready && autoPrompt) {
            binding.getRoot().post(this::unlockWithFingerprint);
        }
    }

    private void unlockWithFingerprint() {
        String uid = currentUserId();
        SecretStore.Credential credential = uid == null ? null : ServiceLocator.smartOtpManager().credentialOf(uid);
        if (uid == null || credential == null || !credential.hasBiometric()) {
            return;
        }
        SmartOtpBiometrics.unlock(requireActivity(), uid, credential.getBiometricBlob(), credential.getBiometricIv(),
                new SmartOtpBiometrics.UnlockCallback() {
                    @Override
                    public void onUnlocked(@NonNull byte[] secret) {
                        if (binding != null) {
                            showOutcome(viewModel.onBiometricUnlocked(secret));
                        }
                    }

                    @Override
                    public void onInvalidated() {
                        // Vân tay đã đổi (hoặc khóa hỏng): bỏ bản bọc sinh trắc, phải mở bằng PIN rồi bật lại
                        ServiceLocator.smartOtpManager().clearBiometric(uid);
                        ServiceLocator.securityPreferences().setOtpBiometricEnabled(uid, false);
                        if (binding != null) {
                            binding.pinKeypad.setFingerprintVisible(false);
                            Snackbar.make(binding.getRoot(), R.string.transfer_otp_bio_invalidated,
                                    Snackbar.LENGTH_LONG).show();
                        }
                    }

                    @Override
                    public void onFailure() {
                        // Hủy hoặc sai nhiều lần: người dùng vẫn nhập PIN được
                    }
                });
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
}
