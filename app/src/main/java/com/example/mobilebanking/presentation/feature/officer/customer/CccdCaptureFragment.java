package com.example.mobilebanking.presentation.feature.officer.customer;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentCccdCaptureBinding;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.ekyc.CameraBinder;
import com.example.mobilebanking.presentation.feature.ekyc.CameraPermissionHelper;
import com.example.mobilebanking.presentation.feature.ekyc.DocumentCameraController;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Tạo khách hàng, bước 2/3: chụp CCCD (Figma: eKYC · Chụp CCCD). Chụp THẬT hai mặt bằng CameraX (camera sau), nén JPEG
 * Base64 và giữ trong bộ nhớ tới khi tạo khách xong rồi lưu vào kyc/{uid}. Không OCR, không so mặt với ảnh CCCD. Chạm vào
 * ô mặt đã chụp để chụp lại. Có FLAG_SECURE vì màn chứa giấy tờ tùy thân.
 */
public class CccdCaptureFragment extends OfficerFragment {

    private static final long NEXT_STEP_DELAY_MS = 700;

    private FragmentCccdCaptureBinding binding;
    private OfficerViewModel viewModel;
    private CameraPermissionHelper permission;
    private DocumentCameraController camera;
    private boolean cameraRequested;
    private boolean capturing;
    /** Mặt đang được chụp lại (người dùng chạm vào ô đã chụp); null thì chụp mặt kế tiếp còn thiếu. */
    @Nullable
    private OfficerViewModel.CccdSide retakeSide;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission = new CameraPermissionHelper(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentCccdCaptureBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();
        if (!viewModel.hasCustomerDraft()) {
            // Tiến trình bị hệ thống hủy làm mất nháp: quay về bước nhập thông tin
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.btnShutter.setOnClickListener(v -> capture());
        binding.slotFront.setOnClickListener(v -> retake(OfficerViewModel.CccdSide.FRONT));
        binding.slotBack.setOnClickListener(v -> retake(OfficerViewModel.CccdSide.BACK));
        viewModel.getFrontCaptured().observe(getViewLifecycleOwner(), done -> render());
        viewModel.getBackCaptured().observe(getViewLifecycleOwner(), done -> render());
        ensureCamera();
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
        handler.removeCallbacksAndMessages(null);
        SecureWindow.disable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        stopCamera();
        super.onDestroyView();
        binding = null;
    }

    private void stopCamera() {
        if (camera != null) {
            camera.stop();
            camera = null;
        }
        cameraRequested = false;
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
            camera = new DocumentCameraController(requireContext());
            camera.start(getViewLifecycleOwner(), binding.previewView, new DocumentCameraController.CaptureListener() {
                @Override
                public void onCaptured(@NonNull String jpegBase64) {
                }

                @Override
                public void onError(@NonNull String message) {
                    if (binding != null) {
                        CameraBinder.showError(binding.getRoot(), getString(R.string.cccd_camera_error, message), () -> {
                            stopCamera();
                            ensureCamera();
                        });
                    }
                }
            });
        }, () -> {
            cameraRequested = false;
            showError(getString(R.string.cccd_camera_denied));
        });
    }

    private void showError(@NonNull String message) {
        if (binding != null) {
            MavToast.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
        }
    }

    private void retake(@NonNull OfficerViewModel.CccdSide side) {
        boolean has = side == OfficerViewModel.CccdSide.FRONT
                ? Boolean.TRUE.equals(viewModel.getFrontCaptured().getValue())
                : Boolean.TRUE.equals(viewModel.getBackCaptured().getValue());
        if (!has || capturing) {
            return;
        }
        retakeSide = side;
        render();
    }

    private void capture() {
        if (capturing) {
            return;
        }
        OfficerViewModel.CccdSide target = retakeSide != null ? retakeSide : viewModel.nextCccdSide();
        if (target == null) {
            // Đã đủ hai mặt (quay lại từ bước khuôn mặt): bấm nút chụp để đi tiếp
            goToFaceEnrollment();
            return;
        }
        if (camera == null || !camera.isReady()) {
            ensureCamera();
            return;
        }
        capturing = true;
        binding.btnShutter.setEnabled(false);
        final boolean wasRetake = retakeSide != null;
        camera.capture(new DocumentCameraController.CaptureListener() {
            @Override
            public void onCaptured(@NonNull String jpegBase64) {
                capturing = false;
                if (binding == null) {
                    return;
                }
                binding.btnShutter.setEnabled(true);
                viewModel.setCccdPhoto(target, jpegBase64);
                retakeSide = null;
                if (!wasRetake && viewModel.isCccdComplete()) {
                    binding.btnShutter.setEnabled(false);
                    handler.postDelayed(CccdCaptureFragment.this::goToFaceEnrollment, NEXT_STEP_DELAY_MS);
                }
            }

            @Override
            public void onError(@NonNull String message) {
                capturing = false;
                if (binding != null) {
                    binding.btnShutter.setEnabled(true);
                }
                showError(getString(R.string.cccd_camera_error, message));
            }
        });
    }

    private void goToFaceEnrollment() {
        if (binding != null) {
            binding.btnShutter.setEnabled(true);
            NavHostFragment.findNavController(this).popBackStack();
        }
    }

    /** Cập nhật nhãn khung và hai ô Mặt trước/Mặt sau theo trạng thái đã chụp. */
    private void render() {
        if (binding == null) {
            return;
        }
        boolean front = Boolean.TRUE.equals(viewModel.getFrontCaptured().getValue());
        boolean back = Boolean.TRUE.equals(viewModel.getBackCaptured().getValue());
        bindSlot(front, binding.slotFront, binding.badgeFront, binding.ivFrontIcon, binding.tvFrontStatus);
        bindSlot(back, binding.slotBack, binding.badgeBack, binding.ivBackIcon, binding.tvBackStatus);

        int label;
        if (retakeSide != null) {
            label = retakeSide == OfficerViewModel.CccdSide.FRONT ? R.string.cccd_frame_retake_front
                    : R.string.cccd_frame_retake_back;
        } else {
            label = !front ? R.string.cccd_frame_front : !back ? R.string.cccd_frame_back : R.string.cccd_frame_done;
        }
        binding.tvFrameLabel.setText(label);
    }

    private void bindSlot(boolean captured, View slot, View badge, android.widget.ImageView icon,
                          android.widget.TextView status) {
        slot.setBackgroundResource(captured ? R.drawable.bg_ekyc_slot_done : R.drawable.bg_ekyc_slot_idle);
        badge.setBackgroundResource(captured ? R.drawable.bg_circle_state_success : R.drawable.bg_circle_glass);
        icon.setImageResource(captured ? R.drawable.ic_check : R.drawable.ic_plus);
        status.setText(captured ? R.string.cccd_captured : R.string.cccd_not_captured);
    }
}
