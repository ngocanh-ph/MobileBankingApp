package com.example.mobilebanking.presentation.feature.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentSecuritySettingsBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.google.android.material.materialswitch.MaterialSwitch;

/**
 * Cài đặt xác thực giao dịch (Figma V3 · 07): công tắc FaceID và lối vào Smart OTP. Bật FaceID cần đã có khuôn mặt;
 * chưa có thì sang màn "Bạn chưa đăng ký khuôn mặt" để khách tự đăng ký, công tắc giữ ở trạng thái tắt.
 */
public class SecuritySettingsFragment extends Fragment {

    private FragmentSecuritySettingsBinding binding;
    private boolean updating;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSecuritySettingsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        User user = ServiceLocator.authRepository().getCurrentUser();
        if (user == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.rowSmartOtp.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_security_to_smart_otp));
        MaterialSwitch toggle = binding.rowFaceId.getSwitch();
        binding.rowFaceId.setOnClickListener(v -> toggle.toggle());
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (updating) {
                return;
            }
            onFaceIdToggled(user.getId(), checked);
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshSwitch();
    }

    /** Công tắc chỉ sáng khi đã bật và khách thật sự có khuôn mặt (có thể vừa được cán bộ đóng/mở lại). */
    private void refreshSwitch() {
        User user = ServiceLocator.authRepository().getCurrentUser();
        if (binding == null || user == null) {
            return;
        }
        String uid = user.getId();
        boolean wanted = ServiceLocator.securityPreferences().isFaceIdEnabled(uid);
        Background.run(() -> ServiceLocator.faceVerifyUseCase().isEnrolled(uid), enrolled -> {
            if (binding == null) {
                return;
            }
            setSwitch(wanted && enrolled);
        }, e -> setSwitch(false));
    }

    private void onFaceIdToggled(@NonNull String uid, boolean checked) {
        if (!checked) {
            ServiceLocator.securityPreferences().setFaceIdEnabled(uid, false);
            return;
        }
        Background.run(() -> ServiceLocator.faceVerifyUseCase().isEnrolled(uid), enrolled -> {
            if (binding == null) {
                return;
            }
            if (enrolled) {
                ServiceLocator.securityPreferences().setFaceIdEnabled(uid, true);
            } else {
                setSwitch(false);
                NavHostFragment.findNavController(this).navigate(R.id.action_security_to_face_prompt);
            }
        }, e -> setSwitch(false));
    }

    private void setSwitch(boolean checked) {
        if (binding == null) {
            return;
        }
        updating = true;
        binding.rowFaceId.getSwitch().setChecked(checked);
        updating = false;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
