package com.example.mobilebanking.presentation.feature.auth.step;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Money;
import com.example.mobilebanking.databinding.FragmentFaceVerifyBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.domain.service.face.LivenessAction;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.ekyc.CameraBinder;
import com.example.mobilebanking.presentation.feature.ekyc.CameraPermissionHelper;
import com.example.mobilebanking.presentation.feature.ekyc.FaceCameraController;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

import java.util.List;

/**
 * Xác thực khuôn mặt thật, dùng chung cho chuyển tiền và thanh toán tiện ích (chỉ khi BiometricRule yêu cầu). Camera
 * trước chạy trong khung tròn; kết quả theo Figma Section 03 và 09: đang làm liveness, Khớp (sang Smart OTP), Không
 * khớp (Thử lại hoặc Hủy giao dịch, tối đa 3 lần cho mỗi giao dịch), Chưa đăng ký (không cho giao dịch lớn). Có FLAG_SECURE.
 */
public class FaceVerifyFragment extends AuthStepFragment {

    private FragmentFaceVerifyBinding binding;
    private AuthStepHost host;
    private FaceVerifyViewModel viewModel;
    private CameraPermissionHelper permission;
    private FaceCameraController camera;
    private boolean cameraRequested;

    private View[] rows;
    private View[] dots;
    private android.widget.ImageView[] checks;
    private android.widget.TextView[] labels;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission = new CameraPermissionHelper(this);
    }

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
        host = authHost();
        rows = new View[]{binding.rowStep1, binding.rowStep2, binding.rowStep3};
        dots = new View[]{binding.dot1, binding.dot2, binding.dot3};
        checks = new android.widget.ImageView[]{binding.check1, binding.check2, binding.check3};
        labels = new android.widget.TextView[]{binding.label1, binding.label2, binding.label3};

        User user = ServiceLocator.authRepository().getCurrentUser();
        if (user == null || !host.isReadyForAuthentication()) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(FaceVerifyViewModel.class);
        viewModel.start(user.getId(), host.currentTransactionId(), host.faceAttempts());
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        host.getAuthResultEvents().observe(getViewLifecycleOwner(), event -> {
            Boolean success = event.getContentIfNotHandled();
            if (success != null && !success) {
                NavHostFragment.findNavController(this).navigate(R.id.action_face_to_fail);
            }
        });
        binding.btnCancel.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    @Override
    public void onStop() {
        super.onStop();
        SecureWindow.disable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    @Override
    public void onDestroyView() {
        stopCamera();
        super.onDestroyView();
        binding = null;
    }

    // ---- Camera ----

    private void ensureCamera() {
        if (camera != null || cameraRequested || binding == null) {
            return;
        }
        cameraRequested = true;
        permission.ensure(this::startCamera, () -> {
            cameraRequested = false;
            if (isAdded()) {
                NavHostFragment.findNavController(this).popBackStack();
            }
        });
    }

    private void startCamera() {
        if (binding == null) {
            return;
        }
        stopCamera();
        camera = new FaceCameraController(requireContext(), true);
        camera.setFrameListener((bitmap, timestampMs) -> viewModel.onCameraFrame(bitmap, timestampMs));
        camera.start(getViewLifecycleOwner(), binding.previewView, message -> {
            if (binding != null) {
                CameraBinder.showError(binding.getRoot(), getString(R.string.face_camera_error, message),
                        this::startCamera);
            }
        });
    }

    private void stopCamera() {
        if (camera != null) {
            camera.stop();
            camera = null;
        }
        cameraRequested = false;
    }

    // ---- Vẽ trạng thái ----

    private void render(@NonNull FaceVerifyViewModel.State s) {
        if (binding == null) {
            return;
        }
        boolean camera = s.needsCamera();
        binding.previewView.setVisibility(camera ? View.VISIBLE : View.GONE);
        binding.ivScanIcon.setVisibility(camera ? View.GONE : View.VISIBLE);
        if (camera) {
            ensureCamera();
        } else {
            stopCamera();
        }
        binding.btnPrimary.setVisibility(View.GONE);
        binding.btnCancel.setVisibility(View.VISIBLE);
        binding.btnCancel.setEnabled(true);
        binding.btnCancel.setText(R.string.face_cancel);
        setRingColor(R.color.mav_bg_brand);
        binding.tvBody.setText(R.string.face_body);
        binding.tvFaceChip.setVisibility(View.GONE);
        binding.ivScanIcon.setImageResource(R.drawable.ic_scan_face);

        switch (s.phase) {
            case CHECKING:
                renderBare(R.string.face_checking);
                break;
            case LIVENESS:
                renderLiveness(s);
                break;
            case VERIFYING:
                renderBare(R.string.face_verifying);
                break;
            case MATCH:
                renderMatch();
                break;
            case MISMATCH:
            case EXHAUSTED:
                renderMismatch(s);
                break;
            case NOT_ENROLLED:
                renderNotEnrolled(s);
                break;
            case PROBLEM:
                renderProblem(s);
                break;
            default:
                break;
        }
    }

    /** Chỉ tiêu đề, không có hàng bước (đang đọc hồ sơ hoặc đang so khớp). */
    private void renderBare(@StringRes int title) {
        binding.tvStepTitle.setText(title);
        binding.tvBody.setText(R.string.face_body);
        for (View row : rows) {
            row.setVisibility(View.GONE);
        }
        binding.faceProgress.setProgressCompat(0, false);
    }

    private void renderLiveness(@NonNull FaceVerifyViewModel.State s) {
        List<LivenessAction> actions = s.challenges;
        if (actions.size() < 2) {
            renderBare(R.string.face_checking);
            return;
        }
        setRow(0, R.string.face_step_look, rowState(0, s.rowsDone));
        setRow(1, rowLabel(actions.get(0)), rowState(1, s.rowsDone));
        setRow(2, rowLabel(actions.get(1)), rowState(2, s.rowsDone));
        int title;
        if (s.waitingForStillFace || s.rowsDone >= 3) {
            title = R.string.face_hold_still;
        } else if (s.rowsDone == 0) {
            title = R.string.face_step_title_look;
        } else {
            title = titleOf(actions.get(s.rowsDone - 1));
        }
        binding.tvStepTitle.setText(R.string.face_place_title);
        binding.tvBody.setText(title);
        int percent = s.rowsDone * 100 / 3;
        binding.tvFaceChip.setText(getString(R.string.face_scanning, percent));
        binding.tvFaceChip.setVisibility(View.VISIBLE);
        binding.faceProgress.setProgressCompat(percent, true);
    }

    private void renderMatch() {
        binding.tvStepTitle.setText(R.string.face_match_title);
        binding.tvBody.setText(R.string.face_match_body);
        binding.ivScanIcon.setImageResource(R.drawable.ic_check);
        binding.ivScanIcon.setVisibility(View.VISIBLE);
        binding.previewView.setVisibility(View.GONE);
        setRow(0, R.string.face_step_look, RowState.DONE);
        List<LivenessAction> actions = viewModel.getState().getValue() == null ? null
                : viewModel.getState().getValue().challenges;
        setRow(1, actions == null || actions.size() < 2 ? R.string.face_row_blink : rowLabel(actions.get(0)),
                RowState.DONE);
        setRow(2, actions == null || actions.size() < 2 ? R.string.face_row_turn_left : rowLabel(actions.get(1)),
                RowState.DONE);
        setRingColor(R.color.mav_state_success);
        binding.faceProgress.setProgressCompat(100, false);
        binding.btnPrimary.setVisibility(View.VISIBLE);
        if (host.isFaceSufficient()) {
            // FaceID bật, giao dịch nhỏ: xác nhận ngay bằng khuôn mặt, hoặc chuyển sang nhập Smart OTP
            binding.btnPrimary.setText(R.string.face_confirm_only);
            binding.btnPrimary.setOnClickListener(v -> continueAfterMatch(true));
            binding.btnCancel.setText(R.string.face_use_smart_otp);
            binding.btnCancel.setVisibility(View.VISIBLE);
            binding.btnCancel.setOnClickListener(v -> continueAfterMatch(false));
        } else {
            binding.btnPrimary.setText(R.string.face_continue);
            binding.btnPrimary.setOnClickListener(v -> continueAfterMatch(false));
            binding.btnCancel.setVisibility(View.GONE);
        }
    }

    /**
     * Sau khi khuôn mặt khớp: {@code faceOnly} true thì sang màn Smart OTP ở chế độ "chỉ mặt" (màn đó tự xác nhận giao
     * dịch, không đòi nhập mã), ngược lại sang nhập Smart OTP như thường.
     */
    private void continueAfterMatch(boolean faceOnly) {
        if (!host.completeFaceVerification()) {
            MavToast.make(binding.getRoot(), R.string.face_failed, Snackbar.LENGTH_LONG).show();
            return;
        }
        android.os.Bundle args = new android.os.Bundle();
        args.putBoolean(SmartOtpFragment.ARG_FACE_ONLY, faceOnly);
        NavHostFragment.findNavController(this).navigate(R.id.action_face_to_smart_otp, args);
    }

    private void renderMismatch(@NonNull FaceVerifyViewModel.State s) {
        binding.tvStepTitle.setText(R.string.face_mismatch_title);
        binding.tvBody.setText(R.string.face_mismatch_body);
        binding.ivScanIcon.setImageResource(R.drawable.ic_x);
        binding.ivScanIcon.setVisibility(View.VISIBLE);
        binding.previewView.setVisibility(View.GONE);
        binding.tvFaceChip.setText(getString(R.string.face_attempts_chip, s.remainingAttempts));
        binding.tvFaceChip.setVisibility(View.VISIBLE);
        setRow(0, R.string.face_row_live, RowState.DONE);
        setRow(1, R.string.face_row_match, RowState.FAILED);
        setRow(2, 0, RowState.PENDING);
        labels[2].setText(getString(R.string.face_row_attempts_left, s.remainingAttempts));
        setRingColor(R.color.mav_state_danger);
        binding.faceProgress.setProgressCompat(100, false);
        binding.btnCancel.setVisibility(View.VISIBLE);
        binding.btnCancel.setText(R.string.face_cancel_transaction);
        if (s.phase == FaceVerifyViewModel.Phase.EXHAUSTED) {
            // Hết lượt: luồng nghiệp vụ hủy giao dịch rồi tự chuyển sang màn thất bại
            binding.btnCancel.setEnabled(false);
            if (viewModel.consumeExhausted()) {
                host.onFaceExhausted();
            }
            return;
        }
        binding.btnPrimary.setText(R.string.face_retry);
        binding.btnPrimary.setVisibility(View.VISIBLE);
        binding.btnPrimary.setOnClickListener(v -> viewModel.retry());
    }

    private void renderNotEnrolled(@NonNull FaceVerifyViewModel.State s) {
        String threshold = Money.format(ServiceLocator.biometricPerTxnThreshold());
        binding.tvStepTitle.setText(R.string.face_not_enrolled_title);
        binding.tvBody.setText(s.staleEnrollment ? getString(R.string.face_problem_stale)
                : getString(R.string.face_not_enrolled_body, threshold));
        setRow(0, 0, RowState.DONE);
        labels[0].setText(getString(R.string.face_not_enrolled_small_ok, threshold));
        rows[1].setVisibility(View.GONE);
        rows[2].setVisibility(View.GONE);
        binding.faceProgress.setProgressCompat(100, false);
        binding.btnPrimary.setVisibility(View.VISIBLE);
        if (host.isFaceSufficient()) {
            // Khách bật FaceID nhưng chưa có khuôn mặt dùng được: giao dịch nhỏ vẫn xác nhận được bằng Smart OTP
            binding.btnPrimary.setText(R.string.face_use_smart_otp);
            binding.btnPrimary.setOnClickListener(v -> NavHostFragment.findNavController(this)
                    .navigate(R.id.action_face_to_smart_otp));
        } else {
            binding.btnPrimary.setText(R.string.face_understood);
            binding.btnPrimary.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        }
        binding.btnCancel.setVisibility(View.GONE);
    }

    private void renderProblem(@NonNull FaceVerifyViewModel.State s) {
        binding.tvStepTitle.setText(R.string.face_problem_title);
        int body;
        switch (s.problem) {
            case MULTIPLE_FACES:
                body = R.string.face_problem_multiple;
                break;
            case NO_FACE:
                body = R.string.face_problem_no_face;
                break;
            case MODEL_UNAVAILABLE:
                body = R.string.face_problem_model;
                break;
            default:
                body = R.string.face_problem_timeout;
                break;
        }
        binding.tvBody.setText(body);
        for (View row : rows) {
            row.setVisibility(View.GONE);
        }
        binding.faceProgress.setProgressCompat(0, false);
        binding.btnPrimary.setText(R.string.face_retry);
        binding.btnPrimary.setVisibility(View.VISIBLE);
        binding.btnPrimary.setOnClickListener(v -> viewModel.retry());
        binding.btnCancel.setVisibility(View.VISIBLE);
    }

    private enum RowState { DONE, ACTIVE, PENDING, FAILED }

    private static RowState rowState(int row, int rowsDone) {
        return row < rowsDone ? RowState.DONE : row == rowsDone ? RowState.ACTIVE : RowState.PENDING;
    }

    /** Tô một hàng bước; {@code label} bằng 0 thì giữ nguyên chữ hiện có. */
    private void setRow(int index, @StringRes int label, @NonNull RowState state) {
        rows[index].setVisibility(View.VISIBLE);
        if (label != 0) {
            labels[index].setText(label);
        }
        rows[index].setBackgroundResource(state == RowState.ACTIVE ? R.drawable.bg_face_light_step_active
                : R.drawable.bg_face_light_step_idle);
        labels[index].setAlpha(state == RowState.PENDING ? 0.6f : 1f);
        switch (state) {
            case DONE:
                dots[index].setBackgroundResource(R.drawable.bg_circle_state_success);
                checks[index].setImageResource(R.drawable.ic_check);
                checks[index].setVisibility(View.VISIBLE);
                break;
            case FAILED:
                dots[index].setBackgroundResource(R.drawable.bg_circle_state_danger);
                checks[index].setImageResource(R.drawable.ic_x);
                checks[index].setVisibility(View.VISIBLE);
                break;
            case ACTIVE:
                dots[index].setBackgroundResource(R.drawable.bg_step_dot_active);
                checks[index].setVisibility(View.GONE);
                break;
            default:
                dots[index].setBackgroundResource(R.drawable.bg_step_dot_light_pending);
                checks[index].setVisibility(View.GONE);
                break;
        }
    }

    private void setRingColor(int colorRes) {
        binding.faceProgress.setIndicatorColor(ContextCompat.getColor(requireContext(), colorRes));
    }

    @StringRes
    private static int rowLabel(@NonNull LivenessAction action) {
        switch (action) {
            case TURN_LEFT:
                return R.string.face_row_turn_left;
            case TURN_RIGHT:
                return R.string.face_row_turn_right;
            case SMILE:
                return R.string.face_row_smile;
            default:
                return R.string.face_row_blink;
        }
    }

    @StringRes
    private static int titleOf(@NonNull LivenessAction action) {
        switch (action) {
            case TURN_LEFT:
                return R.string.face_title_turn_left;
            case TURN_RIGHT:
                return R.string.face_title_turn_right;
            case SMILE:
                return R.string.face_title_smile;
            default:
                return R.string.face_title_blink;
        }
    }
}
