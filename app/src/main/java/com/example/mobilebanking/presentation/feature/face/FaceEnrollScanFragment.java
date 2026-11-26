package com.example.mobilebanking.presentation.feature.face;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentFaceEnrollScanBinding;
import com.example.mobilebanking.domain.model.customer.FaceCapture;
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
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Khách tự quét khuôn mặt của mình (Figma V3, Đăng ký khuôn mặt): camera trước trong khung tròn, liveness hai thử thách
 * ngẫu nhiên, chụp nhiều khung rồi lưu qua {@link FaceEnrollViewModel}. Vào từ đăng ký lần đầu hoặc từ "Quét lại khuôn mặt" (đã nhập PIN). Có FLAG_SECURE
 * vì màn chứa khuôn mặt.
 */
public class FaceEnrollScanFragment extends Fragment {

    private FragmentFaceEnrollScanBinding binding;
    private FaceEnrollScanViewModel scan;
    private FaceEnrollViewModel enroll;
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
        binding = FragmentFaceEnrollScanBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        ViewModelProvider provider = new ViewModelProvider(this, ServiceLocator.viewModelFactory());
        scan = provider.get(FaceEnrollScanViewModel.class);
        enroll = provider.get(FaceEnrollViewModel.class);
        binding.btnCancel.setOnClickListener(v -> NavHostFragment.findNavController(this).popBackStack());
        enroll.getSaving().observe(getViewLifecycleOwner(),
                saving -> binding.btnCancel.setEnabled(!Boolean.TRUE.equals(saving)));
        enroll.getEnrollEvents().observe(getViewLifecycleOwner(), event -> {
            Boolean ok = event.getContentIfNotHandled();
            if (ok == null || binding == null) {
                return;
            }
            if (ok) {
                NavHostFragment.findNavController(this).navigate(R.id.action_face_scan_to_status);
            } else {
                // Lưu lỗi (mất mạng hoặc quyền vừa bị đóng): cho quét lại
                MavToast.make(binding.getRoot(), R.string.face_enroll_save_failed, Snackbar.LENGTH_LONG).show();
                saving = false;
                scan.restart();
            }
        });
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

    private void render(@NonNull FaceEnrollScanViewModel.State s) {
        if (binding == null || saving) {
            return;
        }
        boolean running = s.phase == FaceEnrollScanViewModel.Phase.LIVENESS
                || s.phase == FaceEnrollScanViewModel.Phase.CAPTURING;
        binding.previewView.setVisibility(running ? View.VISIBLE : View.GONE);
        binding.ivScanIcon.setVisibility(running ? View.GONE : View.VISIBLE);
        if (running) {
            ensureCamera();
        } else {
            stopCamera();
        }
        binding.btnRetry.setVisibility(View.GONE);
        binding.tvBody.setText(R.string.face_enroll_scan_body);
        binding.tvStep.setVisibility(View.VISIBLE);

        switch (s.phase) {
            case LIVENESS:
                renderLiveness(s);
                break;
            case CAPTURING:
                binding.tvHeadline.setText(R.string.face_enroll_scan_headline_hold);
                binding.tvStep.setText(getString(R.string.face_enroll_scan_progress, s.framesCaptured,
                        FaceEnrollScanViewModel.FRAMES_TO_AVERAGE));
                binding.scanProgress.setProgressCompat(66 + s.framesCaptured * 34 / FaceEnrollScanViewModel.FRAMES_TO_AVERAGE,
                        true);
                break;
            case DONE:
                binding.tvHeadline.setText(R.string.face_enroll_scan_headline_saving);
                binding.tvStep.setVisibility(View.GONE);
                binding.scanProgress.setProgressCompat(100, true);
                save();
                break;
            default:
                renderProblem(s);
                break;
        }
    }

    private void renderLiveness(@NonNull FaceEnrollScanViewModel.State s) {
        int title = R.string.face_enroll_scan_headline_look;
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

    private void renderProblem(@NonNull FaceEnrollScanViewModel.State s) {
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
                body = R.string.face_enroll_problem_model;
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
        stopCamera();
        enroll.enroll(captured);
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
