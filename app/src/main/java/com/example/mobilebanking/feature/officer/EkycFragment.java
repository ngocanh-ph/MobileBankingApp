package com.example.mobilebanking.feature.officer;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentEkycBinding;
import com.google.android.material.snackbar.Snackbar;

/**
 * Tạo khách hàng, bước 2/2 (Figma: eKYC khách hàng): trạng thái hai mặt CCCD và khuôn mặt. Chạm ô CCCD để chụp hoặc chụp
 * lại, "Chụp khuôn mặt" mở màn quét rồi quay về đây, "Hoàn tất eKYC" mới tạo khách hàng (cần đủ CCCD và khuôn mặt).
 */
public class EkycFragment extends OfficerFragment {

    private FragmentEkycBinding binding;
    private OfficerViewModel officer;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEkycBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        officer = officerViewModel();
        if (!officer.hasCustomerDraft()) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.tileFront.setOnClickListener(v -> openCccd());
        binding.tileBack.setOnClickListener(v -> openCccd());
        binding.tileFace.setOnClickListener(v -> captureFace());
        binding.btnCaptureFace.setOnClickListener(v -> captureFace());
        binding.btnFinish.setOnClickListener(v -> finish());

        officer.getFrontCaptured().observe(getViewLifecycleOwner(),
                done -> showBadge(binding.badgeFront, Boolean.TRUE.equals(done)));
        officer.getBackCaptured().observe(getViewLifecycleOwner(),
                done -> showBadge(binding.badgeBack, Boolean.TRUE.equals(done)));
        officer.getFaceCaptured().observe(getViewLifecycleOwner(), done -> {
            boolean has = Boolean.TRUE.equals(done);
            binding.tvFaceTitle.setText(has ? R.string.ekyc_face_done : R.string.ekyc_face_title);
        });
        officer.getBusy().observe(getViewLifecycleOwner(), busy -> {
            boolean working = Boolean.TRUE.equals(busy);
            binding.btnCaptureFace.setEnabled(!working);
            binding.btnFinish.setEnabled(!working);
        });
        officer.getSubmitEvents().observe(getViewLifecycleOwner(), event -> {
            OfficerViewModel.SubmitResult result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            if (result.summary != null) {
                officer.resetCustomerFlow();
                NavHostFragment.findNavController(this).navigate(R.id.action_ekyc_to_success);
            } else if (result.error != null) {
                // Trùng số điện thoại hoặc CCCD: quay lại sửa thông tin
                Snackbar.make(binding.getRoot(), messageFor(result.error), Snackbar.LENGTH_LONG).show();
                NavHostFragment.findNavController(this).popBackStack(R.id.createCustomerFragment, false);
            }
        });
    }

    private void showBadge(@NonNull TextView badge, boolean captured) {
        badge.setText(captured ? R.string.ekyc_captured : R.string.ekyc_not_captured);
        badge.setBackgroundResource(captured ? R.drawable.bg_badge_success : R.drawable.bg_badge_neutral);
        badge.setTextColor(requireContext().getColor(
                captured ? R.color.mav_state_success : R.color.mav_text_secondary));
    }

    private void openCccd() {
        NavHostFragment.findNavController(this).navigate(R.id.action_ekyc_to_cccd);
    }

    private void captureFace() {
        if (!officer.isCccdComplete()) {
            Snackbar.make(binding.getRoot(), R.string.ekyc_need_cccd, Snackbar.LENGTH_SHORT).show();
            openCccd();
            return;
        }
        reEnrollViewModel().startCreateFlow();
        NavHostFragment.findNavController(this).navigate(R.id.action_ekyc_to_face_scan);
    }

    private void finish() {
        if (!officer.isCccdComplete()) {
            Snackbar.make(binding.getRoot(), R.string.ekyc_need_cccd, Snackbar.LENGTH_SHORT).show();
            return;
        }
        if (officer.getPendingFace() == null) {
            Snackbar.make(binding.getRoot(), R.string.ekyc_need_face, Snackbar.LENGTH_SHORT).show();
            return;
        }
        officer.finishFaceEnrollment(officer.getPendingFace());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
