package com.example.mobilebanking.feature.authstep;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.feature.settings.BiometricHelper;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentFaceVerifyBinding;
import com.google.android.material.snackbar.Snackbar;

/**
 * Xác thực khuôn mặt dùng chung cho chuyển tiền và thanh toán tiện ích (chỉ khi BiometricRule yêu cầu). Hiện chỉ mô phỏng liveness: lần lượt "nhìn thẳng", "chớp mắt",
 * "quay đầu" rồi tự chuyển sang Smart OTP. Camera và model thật làm sau (xem BACKLOG).
 */
public class FaceVerifyFragment extends AuthStepFragment {

    private static final long[] STEP_DELAYS_MS = {900, 1100, 1000};
    private static final long FINISH_DELAY_MS = 400;

    private FragmentFaceVerifyBinding binding;
    private AuthStepHost viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private int step;

    private View[] rows;
    private View[] dots;
    private View[] checks;
    private int[] titles;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFaceVerifyBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = authHost();
        rows = new View[]{binding.rowStep1, binding.rowStep2, binding.rowStep3};
        dots = new View[]{binding.dot1, binding.dot2, binding.dot3};
        checks = new View[]{binding.check1, binding.check2, binding.check3};
        titles = new int[]{R.string.face_step_title_look, R.string.face_step_title_blink,
                R.string.face_step_title_turn};

        binding.btnCancel.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        binding.tvFingerprint.setOnClickListener(v -> useFingerprint());
        renderStep();
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), false);
        scheduleNext();
    }

    @Override
    public void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        SecureWindow.disable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        handler.removeCallbacksAndMessages(null);
        binding = null;
    }

    private void scheduleNext() {
        handler.removeCallbacksAndMessages(null);
        if (step < STEP_DELAYS_MS.length) {
            handler.postDelayed(() -> {
                step++;
                renderStep();
                scheduleNext();
            }, STEP_DELAYS_MS[step]);
        } else {
            handler.postDelayed(this::finish, FINISH_DELAY_MS);
        }
    }

    /** Tô lại ba hàng bước: đã xong (dấu tick), đang làm (chấm sáng), chưa tới (chấm mờ) và vòng tiến độ. */
    private void renderStep() {
        for (int i = 0; i < rows.length; i++) {
            boolean done = i < step;
            boolean active = i == step;
            rows[i].setBackgroundResource(active ? R.drawable.bg_face_step_active : R.drawable.bg_face_step_idle);
            dots[i].setBackgroundResource(done ? R.drawable.bg_circle_state_success
                    : active ? R.drawable.bg_step_dot_active : R.drawable.bg_step_dot_pending);
            checks[i].setVisibility(done ? View.VISIBLE : View.GONE);
        }
        binding.tvStepTitle.setText(titles[Math.min(step, titles.length - 1)]);
        binding.faceProgress.setProgressCompat(step * 100 / rows.length, true);
    }

    /**
     * "Dùng vân tay thay thế": BiometricPrompt thật (sinh trắc mạnh). Đạt thì thay bước khuôn mặt và sang Smart OTP với
     * authMethod OTP_FINGERPRINT. Máy chưa đăng ký vân tay thì báo rõ (chỉ build debug có công tắc cho máy ảo).
     */
    private void useFingerprint() {
        handler.removeCallbacksAndMessages(null);
        boolean simulated = BuildConfig.DEBUG && ServiceLocator.debugSettings().isAllowFixedOtp()
                && !BiometricHelper.isFingerprintAvailable(requireContext());
        if (simulated) {
            onFingerprintVerified();
            return;
        }
        if (!BiometricHelper.isFingerprintAvailable(requireContext())) {
            Snackbar.make(binding.getRoot(), R.string.face_fingerprint_unavailable, Snackbar.LENGTH_LONG).show();
            scheduleNext();
            return;
        }
        BiometricHelper.authenticateFingerprint(requireActivity(), R.string.bio_prompt_transaction,
                this::onFingerprintVerified, () -> {
                    if (binding != null) {
                        Snackbar.make(binding.getRoot(), R.string.bio_failed, Snackbar.LENGTH_SHORT).show();
                        scheduleNext();
                    }
                });
    }

    private void onFingerprintVerified() {
        if (binding == null) {
            return;
        }
        if (viewModel.completeFingerprintVerification()) {
            NavHostFragment.findNavController(this).navigate(R.id.action_face_to_smart_otp);
        } else {
            Snackbar.make(binding.getRoot(), R.string.face_failed, Snackbar.LENGTH_LONG).show();
        }
    }

    private void finish() {
        if (binding == null) {
            return;
        }
        binding.faceProgress.setProgressCompat(100, true);
        if (viewModel.completeFaceVerification()) {
            NavHostFragment.findNavController(this).navigate(R.id.action_face_to_smart_otp);
        } else {
            Snackbar.make(binding.getRoot(), R.string.face_failed, Snackbar.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).popBackStack();
        }
    }
}
