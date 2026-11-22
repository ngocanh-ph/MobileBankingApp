package com.example.mobilebanking.presentation.feature.officer.face;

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
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentCounterFaceScanBinding;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.FaceCapture;
import com.example.mobilebanking.domain.service.face.LivenessAction;
import com.example.mobilebanking.domain.usecase.face.EnrollFaceAtCounterUseCase;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.ekyc.CameraBinder;
import com.example.mobilebanking.presentation.feature.ekyc.CameraPermissionHelper;
import com.example.mobilebanking.presentation.feature.ekyc.FaceCameraController;
import com.example.mobilebanking.presentation.feature.face.FaceEnrollScanViewModel;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;

/**
 * Cán bộ hỗ trợ quét khuôn mặt cho khách tại quầy (Figma: officer Quét khuôn mặt). Khách phải đồng ý (tích ô đồng ý) trước
 * khi camera mở. Dùng chung bộ quét và kiểm tra người thật với màn khách tự đăng ký ({@link FaceEnrollScanViewModel}); chỉ
 * lưu vector, ảnh không được giữ lại. Có FLAG_SECURE vì màn chứa khuôn mặt.
 */
public class CounterFaceScanFragment extends OfficerFragment {

    private FragmentCounterFaceScanBinding binding;
    private FaceEnrollScanViewModel scan;
    private CounterFaceViewModel viewModel;
    private CameraPermissionHelper permission;
    private FaceCameraController camera;
    private Customer customer;
    private boolean cameraRequested;
    private boolean started;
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
        binding = FragmentCounterFaceScanBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        customer = officerViewModel().getSelectedCustomer().getValue();
        if (customer == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        ViewModelProvider provider = new ViewModelProvider(this, ServiceLocator.viewModelFactory());
        scan = provider.get(FaceEnrollScanViewModel.class);
        viewModel = provider.get(CounterFaceViewModel.class);
        binding.tvCustomer.setText(getString(R.string.cf_scan_customer, customer.getFullName()));
        binding.btnStart.setEnabled(binding.cbConsent.isChecked());
        binding.cbConsent.setOnCheckedChangeListener((b, checked) -> {
            if (!started) {
                binding.btnStart.setEnabled(checked);
            }
        });
        binding.btnStart.setOnClickListener(v -> start());
        binding.btnRetry.setOnClickListener(v -> {
            saving = false;
            scan.restart();
        });
        scan.getState().observe(getViewLifecycleOwner(), this::render);
        viewModel.getOutcomes().observe(getViewLifecycleOwner(), event -> {
            CounterFaceViewModel.Outcome outcome = event.getContentIfNotHandled();
            if (outcome != null && binding != null) {
                onOutcome(outcome);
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
        stopCamera();
        super.onDestroyView();
        binding = null;
    }

    /** Khách đã đồng ý: mở camera và bắt đầu kiểm tra người thật. */
    private void start() {
        if (!binding.cbConsent.isChecked()) {
            MavToast.show(requireContext(), R.string.cf_scan_err_consent);
            return;
        }
        started = true;
        saving = false;
        binding.cbConsent.setEnabled(false);
        binding.btnStart.setEnabled(false);
        scan.restart();
        FaceEnrollScanViewModel.State state = scan.getState().getValue();
        if (state != null) {
            render(state);
        }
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
            started = false;
            if (binding != null) {
                binding.cbConsent.setEnabled(true);
                binding.btnStart.setEnabled(binding.cbConsent.isChecked());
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
        if (binding == null || !started || saving) {
            return;
        }
        boolean running = s.phase == FaceEnrollScanViewModel.Phase.LIVENESS
                || s.phase == FaceEnrollScanViewModel.Phase.CAPTURING;
        // INVISIBLE (không GONE) để PreviewView đã có kích thước trước khi camera gắn vào, tránh khung bị lệch tỉ lệ
        binding.previewView.setVisibility(running ? View.VISIBLE : View.INVISIBLE);
        binding.groupIdle.setVisibility(running ? View.GONE : View.VISIBLE);
        binding.tvHeadline.setVisibility(View.VISIBLE);
        binding.tvStep.setVisibility(View.VISIBLE);
        binding.btnRetry.setVisibility(View.GONE);
        if (running) {
            ensureCamera();
        } else {
            stopCamera();
        }
        switch (s.phase) {
            case LIVENESS:
                renderLiveness(s);
                break;
            case CAPTURING:
                binding.tvHeadline.setText(R.string.face_enroll_scan_headline_hold);
                binding.tvStep.setText(getString(R.string.face_enroll_scan_progress, s.framesCaptured,
                        FaceEnrollScanViewModel.FRAMES_TO_AVERAGE));
                break;
            case DONE:
                binding.tvHeadline.setText(R.string.cf_scan_saving);
                binding.tvStep.setVisibility(View.GONE);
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
        binding.tvStep.setText(body);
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
        viewModel.enroll(customer.getUid(), captured, binding.cbConsent.isChecked());
    }

    private void onOutcome(@NonNull CounterFaceViewModel.Outcome outcome) {
        if (outcome.error == null) {
            MavToast.show(requireContext(), R.string.cf_scan_done);
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        if (outcome.error == EnrollFaceAtCounterUseCase.Error.ALREADY_ENROLLED) {
            MavToast.show(requireContext(), R.string.cf_scan_err_enrolled);
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        if (outcome.error == EnrollFaceAtCounterUseCase.Error.FORBIDDEN) {
            MavToast.show(requireContext(), R.string.officer_error_forbidden);
        } else {
            MavToast.show(requireContext(), R.string.cf_scan_err_save);
        }
        // Lưu lỗi: cho quét lại
        saving = false;
        scan.restart();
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
