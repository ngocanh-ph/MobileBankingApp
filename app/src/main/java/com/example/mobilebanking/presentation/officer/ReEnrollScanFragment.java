package com.example.mobilebanking.presentation.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentReEnrollScanBinding;
import com.example.mobilebanking.domain.model.identity.LivenessAction;
import com.example.mobilebanking.domain.model.identity.FaceCapture;
import com.example.mobilebanking.presentation.identity.face.CameraBinder;
import com.example.mobilebanking.presentation.identity.face.CameraPermissionHelper;
import com.example.mobilebanking.presentation.identity.face.FaceCameraController;

/**
 * Quét khuôn mặt thật của khách ở bước eKYC: camera trước trong khung tròn, liveness hai thử thách ngẫu
 * nhiên, chụp nhiều khung rồi lưu qua trong bộ nhớ cho bước eKYC. Có FLAG_SECURE vì màn chứa khuôn mặt khách.
 */
public class ReEnrollScanFragment extends OfficerFragment {

    private FragmentReEnrollScanBinding binding;
    private ReEnrollScanViewModel scan;
    private OfficerViewModel officer;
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
        officer = officerViewModel();
        if (!officer.hasCustomerDraft() || !officer.isCccdComplete()) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        scan = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(ReEnrollScanViewModel.class);
        binding.btnCancel.setOnClickListener(v -> cancel());
        officer.getBusy().observe(getViewLifecycleOwner(),
                busy -> binding.btnCancel.setEnabled(!Boolean.TRUE.equals(busy)));
        binding.btnRetry.setOnClickListener(v -> {
            saving = false;
            scan.restart();
        });
        scan.getState().observe(getViewLifecycleOwner(), this::render);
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

    /** Hủy: bỏ nháp tạo khách và về Tổng quan. */
    private void cancel() {
        officer.resetCustomerFlow();
        NavHostFragment.findNavController(this).popBackStack(R.id.officerHomeFragment, false);
    }

    private void render(@NonNull ReEnrollScanViewModel.State s) {
        if (binding == null || saving) {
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
        officer.setPendingFace(captured);
        stopCamera();
        NavHostFragment.findNavController(this).popBackStack();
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
