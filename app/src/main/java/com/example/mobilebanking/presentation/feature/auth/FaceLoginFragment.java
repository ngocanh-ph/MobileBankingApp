package com.example.mobilebanking.presentation.feature.auth;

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

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.data.local.FaceLoginStore;
import com.example.mobilebanking.databinding.FragmentFaceVerifyBinding;
import com.example.mobilebanking.domain.service.face.FaceAttempts;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.ekyc.CameraBinder;
import com.example.mobilebanking.presentation.feature.ekyc.CameraPermissionHelper;
import com.example.mobilebanking.presentation.feature.ekyc.FaceCameraController;

/**
 * Quét mặt để đăng nhập: dùng lại bố cục và luồng của màn xác thực giao dịch. Khớp thì báo về Đăng nhập qua
 * {@link #RESULT_KEY} rồi đóng; Đăng nhập mới dùng mật khẩu đã cất để tạo phiên. Sai 3 lần thì bắt dùng mật khẩu.
 */
public class FaceLoginFragment extends Fragment {

    public static final String RESULT_KEY = "face_login";

    private FragmentFaceVerifyBinding binding;
    private FaceLoginViewModel viewModel;
    private CameraPermissionHelper permission;
    private FaceCameraController camera;
    private boolean cameraRequested;
    private boolean done;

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
        FaceLoginStore.Saved saved = ServiceLocator.faceLoginStore().load();
        if (saved == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(FaceLoginViewModel.class);
        viewModel.start(saved.record.getUid(), null, new FaceAttempts());
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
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

    private void render(@NonNull FaceLoginViewModel.State s) {
        if (binding == null) {
            return;
        }
        boolean cameraOn = s.needsCamera();
        binding.previewView.setVisibility(cameraOn ? View.VISIBLE : View.GONE);
        binding.ivScanIcon.setVisibility(cameraOn ? View.GONE : View.VISIBLE);
        if (cameraOn) {
            ensureCamera();
        } else {
            stopCamera();
        }
        for (View row : new View[]{binding.rowStep1, binding.rowStep2, binding.rowStep3, binding.tvFaceChip,
                binding.btnPrimary}) {
            row.setVisibility(View.GONE);
        }
        binding.faceProgress.setProgressCompat(0, false);
        switch (s.phase) {
            case MATCH:
                if (!done) {
                    done = true;
                    getParentFragmentManager().setFragmentResult(RESULT_KEY, new Bundle());
                    NavHostFragment.findNavController(this).popBackStack();
                }
                break;
            case LIVENESS:
                text(R.string.face_place_title, R.string.face_place_hint);
                break;
            case VERIFYING:
                text(R.string.face_verifying, R.string.face_body);
                break;
            case MISMATCH:
                text(R.string.face_mismatch_title, R.string.face_mismatch_body);
                binding.tvFaceChip.setText(getString(R.string.face_attempts_chip, s.remainingAttempts));
                binding.tvFaceChip.setVisibility(View.VISIBLE);
                binding.btnPrimary.setText(R.string.face_retry);
                binding.btnPrimary.setVisibility(View.VISIBLE);
                binding.btnPrimary.setOnClickListener(v -> viewModel.retry());
                break;
            case EXHAUSTED:
                text(R.string.face_mismatch_title, R.string.face_login_exhausted);
                break;
            case NOT_ENROLLED:
                text(R.string.face_not_enrolled_title, R.string.face_login_not_ready);
                break;
            case PROBLEM:
                text(R.string.face_problem_title, s.problem == FaceLoginViewModel.Problem.MULTIPLE_FACES
                        ? R.string.face_problem_multiple : s.problem == FaceLoginViewModel.Problem.MODEL_UNAVAILABLE
                        ? R.string.face_problem_model : R.string.face_problem_timeout);
                binding.btnPrimary.setText(R.string.face_retry);
                binding.btnPrimary.setVisibility(View.VISIBLE);
                binding.btnPrimary.setOnClickListener(v -> viewModel.retry());
                break;
            default:
                text(R.string.face_checking, R.string.face_body);
                break;
        }
    }

    private void text(@StringRes int title, @StringRes int body) {
        binding.tvStepTitle.setText(title);
        binding.tvBody.setText(body);
    }
}
