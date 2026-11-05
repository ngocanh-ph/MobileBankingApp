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
import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.security.SmartOtpBiometrics;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.security.OtpCheck;
import com.example.mobilebanking.domain.security.SecretStore;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentSmartOtpBinding;
import com.example.mobilebanking.data.MockOtpVerifier;
import com.google.android.material.snackbar.Snackbar;

/**
 * Nhập PIN Smart OTP 6 số để xác nhận một giao dịch (chuyển tiền hoặc thanh toán tiện ích, qua {@link AuthStepHost}).
 * Đúng thì gửi giao dịch (hiện loading, khóa Back); sai quá số lần cho phép thì sang màn Thất bại.
 */
public class SmartOtpFragment extends AuthStepFragment {

    private static final int PIN_LENGTH = 6;
    /**
     * Đối số bật chế độ "chỉ mặt" (FaceID): màn này không đòi nhập mã mà tự xác nhận giao dịch ngay khi mở, chỉ hiện
     * lớp "Đang xử lý". Màn khuôn mặt truyền khi khách chọn "Xác nhận bằng khuôn mặt".
     */
    public static final String ARG_FACE_ONLY = "faceOnly";

    private FragmentSmartOtpBinding binding;
    private AuthStepHost viewModel;
    private boolean processing;
    /** Đang bị khóa tạm hoặc khóa tài khoản (hoặc chưa kích hoạt): bàn phím không nhận số cho tới khi hết khóa. */
    private boolean inputBlocked;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable tick = () -> refreshLockState(true);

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

        binding.otpInput.setOnCodeChangedListener((code, complete) -> {
            if (inputBlocked && !processing) {
                refreshLockState(true);
            }
            if (!processing && !inputBlocked && code.length() > 0) {
                binding.tvOtpError.setVisibility(View.INVISIBLE);
                binding.otpInput.setError(false);
            }
            binding.btnConfirm.setEnabled(complete && !inputBlocked);
        });
        binding.btnConfirm.setOnClickListener(v -> {
            if (!processing && !inputBlocked && binding.otpInput.getCode().length() == PIN_LENGTH) {
                submit();
            }
        });
        binding.otpInput.setMasked(true);
        binding.otpInput.requestInputFocus();
        setupFingerprint(savedInstanceState == null);
        refreshLockState(true);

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

        boolean faceOnly = savedInstanceState == null && getArguments() != null
                && getArguments().getBoolean(ARG_FACE_ONLY, false);
        if (faceOnly) {
            binding.processingOverlay.setVisibility(View.VISIBLE);
            binding.getRoot().post(() -> {
                if (binding == null) {
                    return;
                }
                viewModel.onFaceOnlyConfirmed();
                if (!processing) {
                    binding.processingOverlay.setVisibility(View.GONE);
                }
            });
        }
        if (BuildConfig.DEBUG && savedInstanceState == null && !faceOnly
                && ServiceLocator.debugSettings().isAllowFixedOtp()) {
            Snackbar.make(binding.getRoot(),
                    getString(R.string.transfer_otp_debug_hint, MockOtpVerifier.ACCEPTED_CODE),
                    Snackbar.LENGTH_INDEFINITE).setAction(android.R.string.ok, v -> { }).show();
        }
    }

    private void submit() {
        String code = binding.otpInput.getCode();
        binding.otpInput.clear();
        MavLock.screen("SmartOtpFragment[" + viewModel.getClass().getSimpleName() + "]");
        AuthStepHost.OtpOutcome outcome = viewModel.onOtpEntered(code);
        MavLock.d("[ui] SmartOtpFragment[" + viewModel.getClass().getSimpleName() + "] nhận outcome=" + outcome);
        showOutcome(outcome);
        refreshLockState(outcome == AuthStepHost.OtpOutcome.TOO_MANY);
    }

    /**
     * Đọc trạng thái khóa (không đếm) để chặn bàn phím khi đang khóa, và cập nhật dòng chẩn đoán ở build debug.
     * {@code showMessage} true thì hiện lại lý do chặn (khi vừa vào màn hoặc khi chạm phím lúc đang khóa).
     */
    private void refreshLockState(boolean showMessage) {
        String uid = currentUserId();
        if (binding == null || uid == null) {
            return;
        }
        SmartOtpManager manager = ServiceLocator.smartOtpManager();
        OtpCheck lock = manager.lockStatus(uid);
        boolean wasBlocked = inputBlocked;
        inputBlocked = !lock.isOk();
        if (inputBlocked && showMessage) {
            showLockMessage(lock);
        } else if (wasBlocked && !inputBlocked) {
            binding.tvOtpError.setVisibility(View.INVISIBLE); // hết khóa: cho nhập lại
        }
        handler.removeCallbacks(tick);
        if (inputBlocked && lock.getStatus() == OtpCheck.Status.LOCKED) {
            handler.postDelayed(tick, 1000); // đếm ngược từng giây tới khi hết khóa
        }
        if (BuildConfig.DEBUG) {
            SmartOtpManager.Diagnostics d = manager.diagnostics(uid);
            String until = d.lockedUntil == null ? getString(R.string.debug_lock_none)
                    : getString(R.string.debug_lock_until, java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                            .format(d.lockedUntil.atZone(java.time.ZoneId.systemDefault())));
            binding.tvOtpDiag.setText(getString(R.string.debug_lock_diag, d.failedCount, d.maxAttempts, d.source, until));
            binding.tvOtpDiag.setVisibility(View.VISIBLE);
        }
    }

    private void showLockMessage(@NonNull OtpCheck lock) {
        if (lock.getStatus() == OtpCheck.Status.ACCOUNT_LOCKED) {
            binding.tvOtpError.setText(R.string.transfer_otp_account_locked);
        } else if (lock.getStatus() == OtpCheck.Status.NOT_ACTIVE) {
            binding.tvOtpError.setText(R.string.transfer_otp_not_active);
        } else {
            long seconds = Math.max(1, lock.getLockedFor() == null ? 1 : lock.getLockedFor().getSeconds());
            binding.tvOtpError.setText(getString(R.string.transfer_otp_locked, seconds / 60, seconds % 60));
        }
        binding.tvOtpError.setVisibility(View.VISIBLE);
    }

    /** Báo lỗi theo kết quả nhập: sai (còn mấy lần), đang khóa (còn bao lâu), khóa tài khoản, chưa kích hoạt. */
    private void showOutcome(@NonNull AuthStepHost.OtpOutcome outcome) {
        if (binding == null) {
            return;
        }
        if (outcome == AuthStepHost.OtpOutcome.WRONG) {
            binding.tvOtpError.setText(getString(R.string.transfer_otp_wrong, viewModel.remainingOtpAttempts()));
            binding.tvOtpError.setVisibility(View.VISIBLE);
            binding.otpInput.setError(true);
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
                            MavLock.screen("SmartOtpFragment[" + viewModel.getClass().getSimpleName() + "](vân tay)");
                            showOutcome(viewModel.onBiometricUnlocked(secret));
                            refreshLockState(false);
                        }
                    }

                    @Override
                    public void onInvalidated() {
                        // Vân tay đã đổi (hoặc khóa hỏng): bỏ bản bọc sinh trắc, phải mở bằng PIN rồi bật lại
                        ServiceLocator.smartOtpManager().clearBiometric(uid);
                        ServiceLocator.securityPreferences().setOtpBiometricEnabled(uid, false);
                        if (binding != null) {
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
        handler.removeCallbacks(tick);
        binding = null;
    }
}
