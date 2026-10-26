package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentCccdCaptureBinding;

/**
 * Tạo khách hàng, bước 2/3: chụp CCCD (Figma: eKYC · Chụp CCCD). GIẢ LẬP: nút chụp chỉ đánh dấu đã chụp mặt kế tiếp
 * và hiện khung "ảnh mô phỏng", chưa dùng camera hay ML Kit (xem BACKLOG). Có FLAG_SECURE vì màn chứa giấy tờ tùy thân.
 */
public class CccdCaptureFragment extends OfficerFragment {

    private static final long NEXT_STEP_DELAY_MS = 700;

    private FragmentCccdCaptureBinding binding;
    private OfficerViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());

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
        viewModel.getFrontCaptured().observe(getViewLifecycleOwner(), done -> render());
        viewModel.getBackCaptured().observe(getViewLifecycleOwner(), done -> render());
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
        super.onDestroyView();
        handler.removeCallbacksAndMessages(null);
        binding = null;
    }

    private void capture() {
        if (viewModel.isCccdComplete()) {
            // Quay lại từ bước khuôn mặt: bấm chụp để đi tiếp
            goToFaceEnrollment();
            return;
        }
        viewModel.captureCccd();
        if (viewModel.isCccdComplete()) {
            binding.btnShutter.setEnabled(false);
            handler.postDelayed(this::goToFaceEnrollment, NEXT_STEP_DELAY_MS);
        }
    }

    private void goToFaceEnrollment() {
        if (binding != null) {
            binding.btnShutter.setEnabled(true);
            reEnrollViewModel().startCreateFlow();
            NavHostFragment.findNavController(this).navigate(R.id.action_cccd_to_face_scan);
        }
    }

    /** Cập nhật khung hướng dẫn và hai ô Mặt trước/Mặt sau theo trạng thái đã chụp. */
    private void render() {
        if (binding == null) {
            return;
        }
        boolean front = Boolean.TRUE.equals(viewModel.getFrontCaptured().getValue());
        boolean back = Boolean.TRUE.equals(viewModel.getBackCaptured().getValue());
        bindSlot(front, binding.slotFront, binding.badgeFront, binding.ivFrontIcon, binding.tvFrontStatus);
        bindSlot(back, binding.slotBack, binding.badgeBack, binding.ivBackIcon, binding.tvBackStatus);

        int label = !front ? R.string.cccd_frame_front : !back ? R.string.cccd_frame_back : R.string.cccd_frame_done;
        binding.tvFrameLabel.setText(label);
        binding.tvSimulated.setVisibility(front ? View.VISIBLE : View.GONE);
        binding.ivFrameIcon.setImageResource(front && back ? R.drawable.ic_check : R.drawable.ic_camera);
    }

    private void bindSlot(boolean captured, View slot, View badge, android.widget.ImageView icon,
                          android.widget.TextView status) {
        slot.setBackgroundResource(captured ? R.drawable.bg_ekyc_slot_done : R.drawable.bg_ekyc_slot_idle);
        badge.setBackgroundResource(captured ? R.drawable.bg_circle_state_success : R.drawable.bg_circle_glass);
        icon.setImageResource(captured ? R.drawable.ic_check : R.drawable.ic_plus);
        status.setText(captured ? R.string.cccd_captured : R.string.cccd_not_captured);
    }
}
