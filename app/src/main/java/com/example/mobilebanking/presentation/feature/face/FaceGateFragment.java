package com.example.mobilebanking.presentation.feature.face;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentFaceEnrollStatusBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.SystemBars;

/**
 * Màn chặn khi một chức năng cần khuôn mặt đã đăng ký (Figma V3 · 07). Hai mục đích, chọn bằng đối số {@code purpose}:
 * <ul>
 *   <li>{@code faceid}: khách bật FaceID nhưng chưa có khuôn mặt, mời sang đăng ký;</li>
 *   <li>{@code pin_reset}: quên PIN Smart OTP. Đã có khuôn mặt thì chuyển thẳng sang quét mặt, chưa có thì hướng dẫn đến
 *       quầy (không cho tự đăng ký để người chỉ biết mật khẩu không đặt lại được PIN).</li>
 * </ul>
 */
public class FaceGateFragment extends Fragment {

    private FragmentFaceEnrollStatusBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentFaceEnrollStatusBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        String purpose = getArguments() == null ? "faceid" : getArguments().getString("purpose", "faceid");
        NavController nav = NavHostFragment.findNavController(this);
        if ("pin_reset".equals(purpose)) {
            binding.header.setTitle(getString(R.string.gate_pin_title));
            // Che nội dung trong lúc kiểm tra để khỏi nháy màn "chưa có khuôn mặt"
            binding.getRoot().setVisibility(View.INVISIBLE);
            User user = ServiceLocator.authRepository().getCurrentUser();
            if (user == null) {
                nav.popBackStack();
                return;
            }
            Background.run(() -> ServiceLocator.faceVerifyUseCase().isEnrolled(user.getId()), enrolled -> {
                if (binding == null) {
                    return;
                }
                if (enrolled) {
                    nav.navigate(R.id.action_gate_to_face);
                } else {
                    showNoFace(nav, R.drawable.ic_lock, R.string.gate_pin_no_face_title, R.string.gate_pin_no_face_body,
                            R.string.face_enroll_status_find_branch, () -> nav.navigate(R.id.branchMapFragment),
                            R.string.gate_close);
                }
            }, e -> {
                if (binding != null) {
                    showNoFace(nav, R.drawable.ic_lock, R.string.gate_pin_no_face_title, R.string.gate_pin_no_face_body,
                            R.string.face_enroll_status_find_branch, () -> nav.navigate(R.id.branchMapFragment),
                            R.string.gate_close);
                }
            });
        } else {
            binding.header.setTitle(getString(R.string.sec_title));
            showNoFace(nav, R.drawable.ic_scan_face, R.string.gate_faceid_title, R.string.gate_faceid_body, R.string.gate_faceid_register,
                    () -> nav.navigate(R.id.faceEnrollStatusFragment), R.string.gate_later);
        }
    }

    private void showNoFace(@NonNull NavController nav, int icon, int title, int body, int primary, @NonNull Runnable onPrimary,
                            int secondary) {
        binding.getRoot().setVisibility(View.VISIBLE);
        binding.iconWrap.setBackgroundResource(R.drawable.bg_icon_tile_warning);
        binding.ivStatus.setImageResource(icon);
        binding.tvStatusTitle.setText(title);
        binding.tvStatusBody.setText(body);
        binding.btnPrimary.setText(primary);
        binding.btnPrimary.setOnClickListener(v -> onPrimary.run());
        binding.btnSecondary.setText(secondary);
        binding.btnSecondary.setOnClickListener(v -> nav.popBackStack());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
