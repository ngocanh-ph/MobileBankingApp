package com.example.mobilebanking.presentation.feature.settings;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentPinSetBinding;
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

import com.google.android.material.snackbar.Snackbar;

/**
 * Đặt mã PIN Smart OTP mới (Figma V3 · 07): nhập PIN mới và nhập lại. Dùng cho Đổi PIN (đã kiểm PIN cũ) và Quên PIN
 * (đã quét mặt khớp), phân biệt bằng đối số {@code reset}. Thiếu bước xác minh trước đó thì quay về, không cho đặt PIN.
 */
public class PinSetFragment extends Fragment {

    private FragmentPinSetBinding binding;
    private PinSettingsViewModel pins;
    private boolean reset;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentPinSetBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        reset = getArguments() != null && getArguments().getBoolean("reset", false);
        pins = new ViewModelProvider(NavHostFragment.findNavController(this).getViewModelStoreOwner(R.id.tab_profile),
                ServiceLocator.viewModelFactory()).get(PinSettingsViewModel.class);
        if (reset && !pins.isFaceVerified()) {
            // Không đi qua bước quét mặt (ví dụ tiến trình bị hủy): quay về, không cho đặt lại PIN
            NavHostFragment.findNavController(this).popBackStack(R.id.smartOtpSettingsFragment, false);
            return;
        }
        binding.otpNewPin.setMasked(true);
        binding.otpConfirmPin.setMasked(true);
        binding.otpNewPin.setOnCodeChangedListener((code, complete) -> binding.tvPinSetError.setVisibility(View.GONE));
        binding.otpConfirmPin.setOnCodeChangedListener((code, complete) -> binding.tvPinSetError.setVisibility(View.GONE));
        binding.btnSavePin.setOnClickListener(v -> pins.save(binding.otpNewPin.getCode(),
                binding.otpConfirmPin.getCode(), reset));
        pins.getSaveEvents().observe(getViewLifecycleOwner(), event -> {
            PinSettingsViewModel.SaveResult result = event.getContentIfNotHandled();
            if (result != null && binding != null) {
                onSaved(result);
            }
        });
        binding.otpNewPin.requestInputFocus();
    }

    private void onSaved(@NonNull PinSettingsViewModel.SaveResult result) {
        if (result == PinSettingsViewModel.SaveResult.OK) {
            NavHostFragment.findNavController(this).popBackStack(R.id.smartOtpSettingsFragment, false);
            return;
        }
        if (result == PinSettingsViewModel.SaveResult.NOT_VERIFIED) {
            MavToast.make(binding.getRoot(), R.string.pinset_err_not_verified, Snackbar.LENGTH_LONG).show();
            NavHostFragment.findNavController(this).popBackStack(R.id.smartOtpSettingsFragment, false);
            return;
        }
        binding.tvPinSetError.setText(messageOf(result));
        binding.tvPinSetError.setVisibility(View.VISIBLE);
    }

    @NonNull
    private String messageOf(@NonNull PinSettingsViewModel.SaveResult result) {
        switch (result) {
            case WEAK_PIN:
                return getString(R.string.pinset_err_weak);
            case BIRTH_DATE_PIN:
                return getString(R.string.pinset_err_birth);
            case MISMATCH:
                return getString(R.string.pinset_err_mismatch);
            case SAME_AS_OLD:
                return getString(R.string.pinset_err_same);
            case WRONG_OLD_PIN:
                return getString(R.string.pinset_err_wrong_old);
            case LOCKED:
                return getString(R.string.pinset_err_locked);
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
