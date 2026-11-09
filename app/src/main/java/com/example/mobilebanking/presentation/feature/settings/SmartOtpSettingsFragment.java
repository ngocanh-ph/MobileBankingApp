package com.example.mobilebanking.presentation.feature.settings;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.DialogUnlockPinBinding;
import com.example.mobilebanking.databinding.FragmentSmartOtpSettingsBinding;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SecureWindow;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * Smart OTP (Figma V3 · 07): trạng thái, Đổi mã PIN (nhập PIN cũ rồi PIN mới) và Quên PIN (xác thực khuôn mặt đã đăng ký
 * rồi đặt PIN mới; chưa có khuôn mặt thì đến quầy). Bật FLAG_SECURE vì có nhập PIN.
 */
public class SmartOtpSettingsFragment extends Fragment {

    private FragmentSmartOtpSettingsBinding binding;
    private PinSettingsViewModel pins;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSmartOtpSettingsBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        pins = new ViewModelProvider(NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.tab_profile),
                ServiceLocator.viewModelFactory()).get(PinSettingsViewModel.class);
        pins.reset();
        boolean active = pins.isActive();
        binding.tvSotpStatus.setText(active ? R.string.sotp_status_active : R.string.sotp_status_inactive);
        binding.tvSotpStatus.setBackgroundResource(active ? R.drawable.bg_badge_success : R.drawable.bg_badge_neutral);
        binding.tvSotpStatus.setTextColor(requireContext().getColor(
                active ? R.color.mav_state_success : R.color.mav_text_secondary));
        binding.rowChangePin.setOnClickListener(v -> askOldPin());
        binding.btnForgotPin.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_smart_otp_settings_to_pin_reset));
        pins.getOldPinEvents().observe(getViewLifecycleOwner(), event -> {
            PinSettingsViewModel.SaveResult result = event.getContentIfNotHandled();
            if (result == null || binding == null) {
                return;
            }
            if (result == PinSettingsViewModel.SaveResult.OK) {
                Bundle args = new Bundle();
                args.putBoolean("reset", false);
                NavHostFragment.findNavController(this).navigate(R.id.action_smart_otp_settings_to_pin_set, args);
            } else {
                MavToast.make(binding.getRoot(), messageOf(result), Snackbar.LENGTH_LONG).show();
            }
        });
    }

    /** Hộp thoại nhập PIN hiện tại; đúng mới sang màn đặt PIN mới. */
    private void askOldPin() {
        if (!pins.isActive()) {
            MavToast.make(binding.getRoot(), R.string.sotp_not_active, Snackbar.LENGTH_LONG).show();
            return;
        }
        DialogUnlockPinBinding dialogBinding = DialogUnlockPinBinding.inflate(getLayoutInflater());
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.sotp_old_pin_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.pe_sheet_cancel, null)
                .setPositiveButton(R.string.sotp_old_pin_ok, (dialog, which) -> {
                    CharSequence text = dialogBinding.etUnlockPin.getText();
                    pins.checkOldPin(text == null ? "" : text.toString());
                })
                .show();
    }

    @NonNull
    private String messageOf(@NonNull PinSettingsViewModel.SaveResult result) {
        switch (result) {
            case LOCKED:
                return getString(R.string.pinset_err_locked);
            case NOT_ACTIVE:
                return getString(R.string.sotp_not_active);
            case WRONG_OLD_PIN:
                return getString(R.string.pinset_err_wrong_old);
            default:
                return getString(R.string.pinset_err_generic);
        }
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
        super.onDestroyView();
        binding = null;
    }
}
