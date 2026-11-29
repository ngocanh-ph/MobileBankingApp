package com.example.mobilebanking.presentation.feature.officer.customer;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentCccdCaptureBinding;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.util.Base64;
import android.view.ViewGroup;

import java.io.IOException;
import java.io.InputStream;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.snackbar.Snackbar;

/**
 * Tạo khách hàng, bước 2/3: chụp CCCD (Figma: eKYC · Chụp CCCD). Chế độ GIẢ LẬP: khung hiện ảnh CCCD mẫu trong assets/cccd
 * (mặt trước rồi mặt sau) và nút chụp ghi đúng ảnh mẫu đó, vì camera laptop của máy ảo không đặt được thẻ vào khung như camera
 * sau điện thoại. Ảnh nén JPEG Base64 và giữ trong bộ nhớ tới khi tạo khách xong rồi lưu vào kyc/{uid}. Không OCR, không so
 * mặt với ảnh CCCD. Chạm vào ô mặt đã chụp để chụp lại. Có FLAG_SECURE vì màn chứa giấy tờ tùy thân.
 */
public class CccdCaptureFragment extends OfficerFragment {

    private static final long NEXT_STEP_DELAY_MS = 700;

    private FragmentCccdCaptureBinding binding;
    private OfficerViewModel viewModel;
    /** Mặt đang được chụp lại (người dùng chạm vào ô đã chụp); null thì chụp mặt kế tiếp còn thiếu. */
    @Nullable
    private OfficerViewModel.CccdSide retakeSide;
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
        binding.slotFront.setOnClickListener(v -> retake(OfficerViewModel.CccdSide.FRONT));
        binding.slotBack.setOnClickListener(v -> retake(OfficerViewModel.CccdSide.BACK));
        viewModel.getFrontCaptured().observe(getViewLifecycleOwner(), done -> render());
        viewModel.getBackCaptured().observe(getViewLifecycleOwner(), done -> render());
        render();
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
        super.onDestroyView();
        binding = null;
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
        if (!has) {
            return;
        }
        retakeSide = side;
        render();
    }

    private void capture() {
        OfficerViewModel.CccdSide target = retakeSide != null ? retakeSide : viewModel.nextCccdSide();
        if (target == null) {
            // Đã đủ hai mặt (quay lại từ bước khuôn mặt): bấm nút chụp để đi tiếp
            goToFaceEnrollment();
            return;
        }
        final boolean wasRetake = retakeSide != null;
        String jpegBase64 = readSample(target);
        if (jpegBase64 == null) {
            showError(getString(R.string.cccd_camera_error, "Không đọc được ảnh mẫu"));
            return;
        }
        viewModel.setCccdPhoto(target, jpegBase64);
        retakeSide = null;
        if (!wasRetake && viewModel.isCccdComplete()) {
            binding.btnShutter.setEnabled(false);
            handler.postDelayed(this::goToFaceEnrollment, NEXT_STEP_DELAY_MS);
        }
    }

    /** Ảnh CCCD mẫu của một mặt (assets/cccd), đã là JPEG nên chỉ cần Base64; null nếu không đọc được. */
    @Nullable
    private String readSample(@NonNull OfficerViewModel.CccdSide side) {
        try (InputStream in = requireContext().getAssets().open(sampleAsset(side))) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                out.write(buffer, 0, n);
            }
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP);
        } catch (IOException e) {
            return null;
        }
    }

    @NonNull
    private static String sampleAsset(@NonNull OfficerViewModel.CccdSide side) {
        return side == OfficerViewModel.CccdSide.FRONT ? "cccd/front.jpg" : "cccd/back.jpg";
    }

    /** Hiện ảnh mẫu của mặt đang cần chụp trong khung. */
    private void showSample(@NonNull OfficerViewModel.CccdSide side) {
        try (InputStream in = requireContext().getAssets().open(sampleAsset(side))) {
            Bitmap bitmap = BitmapFactory.decodeStream(in);
            binding.sampleView.setImageBitmap(bitmap);
        } catch (IOException e) {
            binding.sampleView.setImageDrawable(null);
        }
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
        OfficerViewModel.CccdSide shown = retakeSide != null ? retakeSide
                : !front ? OfficerViewModel.CccdSide.FRONT : OfficerViewModel.CccdSide.BACK;
        showSample(shown);
    }

    private void bindSlot(boolean captured, View slot, View badge, android.widget.ImageView icon,
                          android.widget.TextView status) {
        slot.setBackgroundResource(captured ? R.drawable.bg_ekyc_slot_done : R.drawable.bg_ekyc_slot_idle);
        badge.setBackgroundResource(captured ? R.drawable.bg_circle_state_success : R.drawable.bg_circle_glass);
        icon.setImageResource(captured ? R.drawable.ic_check : R.drawable.ic_plus);
        status.setText(captured ? R.string.cccd_captured : R.string.cccd_not_captured);
    }
}
