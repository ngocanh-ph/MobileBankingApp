package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentReEnrollScanBinding;
import com.example.mobilebanking.domain.face.LivenessAction;
import com.example.mobilebanking.domain.model.FaceCapture;
import com.example.mobilebanking.domain.usecase.ReEnrollFaceUseCase;
import com.example.mobilebanking.feature.ekyc.CameraBinder;
import com.example.mobilebanking.feature.ekyc.CameraPermissionHelper;
import com.example.mobilebanking.feature.ekyc.FaceCameraController;
import com.google.android.material.snackbar.Snackbar;

/**
 * Quét khuôn mặt thật để đăng ký lại (Figma Section 09): camera trước trong khung tròn, liveness hai thử thách ngẫu
 * nhiên, chụp nhiều khung rồi lưu qua {@link ReEnrollFaceUseCase}. Có FLAG_SECURE vì màn chứa khuôn mặt khách.
 */
public class ReEnrollScanFragment extends OfficerFragment {

    private FragmentReEnrollScanBinding binding;
    private ReEnrollScanViewModel scan;
    private ReEnrollFaceViewModel enroll;
    private OfficerViewModel officer;
    private boolean createMode;
    private CameraPermissionHelper permission;
    private FaceCameraController camera;
    private boolean cameraRequested;
    private boolean saving;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission = new CameraPermissionHelper(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReEnrollScanBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        enroll = reEnrollViewModel();
        officer = officerViewModel();
        createMode = enroll.getMode() == ReEnrollFaceViewModel.Mode.CREATE;
        if (createMode && (!officer.hasCustomerDraft() || !officer.isCccdComplete())) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        scan = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(ReEnrollScanViewModel.class);
        binding.btnCancel.setOnClickListener(v -> cancel());
        if (createMode) {
            binding.btnSkip.setVisibility(View.GONE);
            officer.getBusy().observe(getViewLifecycleOwner(), busy -> {
                boolean working = Boolean.TRUE.equals(busy);
                binding.btnCancel.setEnabled(!working);
                binding.btnSkip.setEnabled(!working);
                if (working) {
                    binding.tvHeadline.setText(R.string.create_scan_saving);
                }
            });
            officer.getSubmitEvents().observe(getViewLifecycleOwner(), event -> {
                OfficerViewModel.SubmitResult result = event.getContentIfNotHandled();
                if (result != null) {
                    onCreated(result);
                }
            });
        }
        binding.btnRetry.setOnClickListener(v -> {
            saving = false;
            scan.restart();
        });
        scan.getState().observe(getViewLifecycleOwner(), this::render);
        enroll.getResults().observe(getViewLifecycleOwner(), event -> {
            ReEnrollFaceUseCase.Result result = event.getContentIfNotHandled();
            if (result != null) {
                onSaved(result);
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), false);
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

    private void ensureCamera() {
        if (camera != null || cameraRequested || binding == null) {
            return;
        }
        cameraRequested = true;
        permission.ensure(() -> {
            if (binding == null) {
                return;
            }
            camera = new FaceCameraController(requireContext(), true);
            camera.setFrameListener((bitmap, timestampMs) -> scan.onCameraFrame(bitmap, timestampMs));
            camera.start(getViewLifecycleOwner(), binding.previewView, message -> {
                if (binding != null) {
                    CameraBinder.showError(binding.getRoot(), getString(R.string.face_camera_error, message), () -> {
                        stopCamera();
                        ensureCamera();
                    });
                }
            });
        }, () -> {
            cameraRequested = false;
            if (isAdded()) {
                NavHostFragment.findNavController(this).popBackStack();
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

    /** Hủy: luồng tạo khách thì bỏ nháp và về Tổng quan; đăng ký lại thì quay về màn lý do. */
    private void cancel() {
        if (createMode) {
            officer.resetCustomerFlow();
            NavHostFragment.findNavController(this).popBackStack(R.id.officerHomeFragment, false);
        } else {
            NavHostFragment.findNavController(this).popBackStack();
        }
    }

    /** "Bỏ qua, đăng ký sau": tạo khách chưa có khuôn mặt (kyc giữ chỗ). */
    private void skip() {
        stopCamera();
        saving = true;
        officer.finishFaceEnrollment(null);
    }

    private void onCreated(@NonNull OfficerViewModel.SubmitResult result) {
        if (binding == null) {
            return;
        }
        if (result.summary != null) {
            officer.resetCustomerFlow();
            NavHostFragment.findNavController(this).navigate(R.id.action_face_scan_to_success);
        } else if (result.error != null) {
            // Trùng số điện thoại hoặc CCCD: quay lại sửa thông tin
            Snackbar.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).popBackStack(R.id.createCustomerFragment, false);
        }
    }

    private void render(@NonNull ReEnrollScanViewModel.State s) {
        if (binding == null || saving && createMode) {
            return;
        }
        boolean running = s.phase == ReEnrollScanViewModel.Phase.LIVENESS
                || s.phase == ReEnrollScanViewModel.Phase.CAPTURING;
        binding.previewView.setVisibility(running ? View.VISIBLE : View.GONE);
        binding.ivScanIcon.setVisibility(running ? View.GONE : View.VISIBLE);
        if (running) {
            ensureCamera();
        } else {
            stopCamera();
        }
        binding.btnRetry.setVisibility(View.GONE);
        binding.tvBody.setText(R.string.re_enroll_scan_body);
        binding.tvStep.setVisibility(View.VISIBLE);

        switch (s.phase) {
            case LIVENESS:
                renderLiveness(s);
                break;
            case CAPTURING:
                binding.tvHeadline.setText(R.string.re_enroll_scan_headline_hold);
                binding.tvStep.setText(getString(R.string.re_enroll_scan_progress, s.framesCaptured,
                        ReEnrollScanViewModel.FRAMES_TO_AVERAGE));
                binding.scanProgress.setProgressCompat(66 + s.framesCaptured * 34 / ReEnrollScanViewModel.FRAMES_TO_AVERAGE,
                        true);
                break;
            case DONE:
                binding.tvHeadline.setText(R.string.re_enroll_scan_headline_saving);
                binding.tvStep.setVisibility(View.GONE);
                binding.scanProgress.setProgressCompat(100, true);
                save();
                break;
            default:
                renderProblem(s);
                break;
        }
    }

    private void renderLiveness(@NonNull ReEnrollScanViewModel.State s) {
        int title = R.string.re_enroll_scan_headline_look;
        int step = R.string.face_step_look;
        if (s.rowsDone >= 1 && s.challenges.size() >= s.rowsDone && s.rowsDone <= s.challenges.size()) {
            LivenessAction action = s.challenges.get(s.rowsDone - 1);
            title = titleOf(action);
            step = rowLabel(action);
        }
        binding.tvHeadline.setText(title);
        binding.tvStep.setText(step);
        binding.scanProgress.setProgressCompat(s.rowsDone * 66 / 3, true);
    }

    private void renderProblem(@NonNull ReEnrollScanViewModel.State s) {
        binding.tvHeadline.setText(R.string.face_problem_title);
        int body;
        switch (s.problem) {
            case MULTIPLE_FACES:
                body = R.string.face_problem_multiple;
                break;
            case NO_FACE:
                body = R.string.face_problem_no_face;
                break;
            case MODEL_UNAVAILABLE:
                body = R.string.re_enroll_problem_model;
                break;
            default:
                body = R.string.face_problem_timeout;
                break;
        }
        binding.tvBody.setText(body);
        binding.tvStep.setVisibility(View.GONE);
        binding.scanProgress.setProgressCompat(0, false);
        binding.btnRetry.setVisibility(View.VISIBLE);
    }

    /** Lưu kết quả quét đúng một lần (render có thể chạy lại khi xoay màn hình). */
    private void save() {
        FaceCapture captured = scan.consumeCaptured();
        if (captured == null || saving) {
            return;
        }
        saving = true;
        if (createMode) {
            officer.setPendingFace(captured);
            stopCamera();
            NavHostFragment.findNavController(this).popBackStack();
        } else {
            enroll.submit(captured.getEmbedding(), captured.getFaceJpegBase64(), captured.getModelVersion());
        }
    }

    private void onSaved(@NonNull ReEnrollFaceUseCase.Result result) {
        if (binding == null) {
            return;
        }
        if (result.isSuccess()) {
            Toast.makeText(requireContext(), R.string.re_enroll_done, Toast.LENGTH_SHORT).show();
            NavHostFragment.findNavController(this).popBackStack(R.id.editCustomerFragment, false);
            return;
        }
        saving = false;
        ReEnrollFaceUseCase.Error error = result.getError();
        int message;
        if (error == ReEnrollFaceUseCase.Error.INVALID_FACE) {
            message = R.string.re_enroll_error_face;
        } else if (error == ReEnrollFaceUseCase.Error.SERVICE_UNAVAILABLE) {
            message = R.string.officer_error_service_unavailable;
        } else if (error == ReEnrollFaceUseCase.Error.FORBIDDEN) {
            message = R.string.officer_error_forbidden;
        } else if (error == ReEnrollFaceUseCase.Error.NOT_FOUND) {
            message = R.string.officer_error_customer_not_found;
        } else {
            // Lý do bị từ chối (không xảy ra vì đã kiểm ở màn trước): quay lại sửa
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        binding.btnRetry.setVisibility(View.VISIBLE);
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
