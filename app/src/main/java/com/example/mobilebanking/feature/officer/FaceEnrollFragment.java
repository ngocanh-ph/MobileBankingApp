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
import com.example.mobilebanking.databinding.FragmentFaceEnrollBinding;
import com.google.android.material.snackbar.Snackbar;

/**
 * Tạo khách hàng, bước 3/3: đăng ký khuôn mặt (Figma: eKYC · Đăng ký khuôn mặt). GIẢ LẬP: vòng tiến độ tự chạy
 * khoảng 3 giây rồi tự hoàn tất và lưu hồ sơ khách; chưa dùng camera, ML Kit hay TFLite (xem BACKLOG).
 * Có FLAG_SECURE vì màn chứa ảnh sinh trắc của khách.
 */
public class FaceEnrollFragment extends OfficerFragment {

    private static final long DURATION_MS = 3_000;
    private static final long TICK_MS = 100;
    /** Độ khớp giả lập hiển thị khi quét xong (chưa so khớp thật với ảnh CCCD). */
    private static final int MOCK_MATCH_PERCENT = 96;

    private FragmentFaceEnrollBinding binding;
    private OfficerViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long elapsedMs;
    private boolean finished;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFaceEnrollBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();
        if (!viewModel.hasCustomerDraft() || !viewModel.isCccdComplete()) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.btnCancel.setOnClickListener(v -> cancel());

        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> {
            binding.btnCancel.setEnabled(!Boolean.TRUE.equals(busy));
            if (Boolean.TRUE.equals(busy)) {
                binding.tvMatch.setText(R.string.face_enroll_saving);
            }
        });
        viewModel.getSubmitEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerViewModel.SubmitResult result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            if (result.summary != null) {
                viewModel.resetCustomerFlow();
                NavHostFragment.findNavController(this).navigate(R.id.action_face_enroll_to_success);
            } else if (result.error != null) {
                // Trùng số điện thoại hoặc CCCD: quay lại sửa thông tin
                Snackbar.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
                NavHostFragment.findNavController(this).popBackStack(R.id.createCustomerFragment, false);
            }
        });
    }

    @Override
    public void onStart() {
        super.onStart();
        SecureWindow.enable(requireActivity());
        SystemBars.setLightStatusBar(requireActivity(), false);
        if (!finished && binding != null) {
            scheduleTick();
        }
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

    private void scheduleTick() {
        handler.postDelayed(() -> {
            if (binding == null) {
                return;
            }
            elapsedMs += TICK_MS;
            int percent = (int) Math.min(100, elapsedMs * 100 / DURATION_MS);
            binding.enrollProgress.setProgressCompat(percent, true);
            if (elapsedMs >= DURATION_MS) {
                complete();
            } else {
                scheduleTick();
            }
        }, TICK_MS);
    }

    private void complete() {
        finished = true;
        binding.tvMatch.setText(getString(R.string.face_enroll_match_done, MOCK_MATCH_PERCENT));
        viewModel.finishFaceEnrollment();
    }

    /** Hủy cả luồng tạo khách: bỏ nháp và về Tổng quan. */
    private void cancel() {
        handler.removeCallbacksAndMessages(null);
        viewModel.resetCustomerFlow();
        NavHostFragment.findNavController(this).popBackStack(R.id.officerHomeFragment, false);
    }
}
