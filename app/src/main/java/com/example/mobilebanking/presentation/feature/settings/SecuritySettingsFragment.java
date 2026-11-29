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
import com.example.mobilebanking.databinding.DialogUnlockPinBinding;
import com.example.mobilebanking.databinding.FragmentSecuritySettingsBinding;
import com.example.mobilebanking.domain.model.customer.User;
import com.example.mobilebanking.presentation.common.util.Background;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;

/**
 * Cài đặt xác thực giao dịch (Figma V3 · 07): công tắc FaceID và lối vào Smart OTP. Bật FaceID cần đã có khuôn mặt;
 * chưa có thì sang màn "Bạn chưa đăng ký khuôn mặt" để khách tự đăng ký, công tắc giữ ở trạng thái tắt. Đã có khuôn mặt
 * thì có thêm hàng "Quét lại khuôn mặt": nhập đúng PIN Smart OTP rồi tự quét lại, không cần cán bộ.
 */
public class SecuritySettingsFragment extends Fragment {

    private FragmentSecuritySettingsBinding binding;
    private boolean updating;
    /** Đã có khuôn mặt hay chưa: quyết định mục Đăng ký FaceID đi thẳng sang quét hay hỏi PIN Smart OTP trước. */
    private boolean faceEnrolled;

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
        binding.rowFaceRescan.setOnClickListener(v -> {
            if (faceEnrolled) {
                askPinForRescan(user.getId());
            } else {
                NavHostFragment.findNavController(this).navigate(R.id.action_security_to_face_status);
            }
        });
    }

    /** Quét lại khuôn mặt cần nhập đúng PIN Smart OTP trước, để người chỉ biết mật khẩu không ghi đè được khuôn mặt. */
    private void askPinForRescan(@NonNull String uid) {
        if (!ServiceLocator.smartOtpManager().isActive(uid)) {
            MavToast.make(binding.getRoot(), R.string.sotp_not_active, Snackbar.LENGTH_LONG).show();
            return;
        }
        DialogUnlockPinBinding dialogBinding = DialogUnlockPinBinding.inflate(getLayoutInflater());
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.face_rescan_pin_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.pe_sheet_cancel, null)
                .setPositiveButton(R.string.sotp_old_pin_ok, (dialog, which) -> {
                    CharSequence text = dialogBinding.etUnlockPin.getText();
                    verifyPinThenRescan(uid, text == null ? "" : text.toString());
                })
                .show();
    }

    private void verifyPinThenRescan(@NonNull String uid, @NonNull String pin) {
        Background.run(() -> ServiceLocator.smartOtpManager().authorizeWithPin(uid, pin), check -> {
            if (binding == null) {
                return;
            }
            if (check.isOk()) {
                NavHostFragment.findNavController(this).navigate(R.id.action_security_to_face_scan);
            } else {
                MavToast.make(binding.getRoot(), check.isBlocked() ? R.string.pinset_err_locked
                        : R.string.pinset_err_wrong_old, Snackbar.LENGTH_LONG).show();
            }
        }, e -> {
            if (binding != null) {
                MavToast.make(binding.getRoot(), R.string.pinset_err_generic, Snackbar.LENGTH_LONG).show();
            }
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
            faceEnrolled = enrolled;
            binding.rowFaceRescan.setTitle(getString(enrolled ? R.string.sec_face_rescan : R.string.sec_face_register));
            binding.rowFaceRescan.setSubtitle(getString(enrolled ? R.string.sec_face_rescan_sub
                    : R.string.sec_face_register_sub));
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
