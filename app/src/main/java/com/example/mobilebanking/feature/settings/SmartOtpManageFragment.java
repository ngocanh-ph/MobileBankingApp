package com.example.mobilebanking.feature.settings;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Background;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.DialogChangePinBinding;
import com.example.mobilebanking.databinding.DialogPasswordConfirmBinding;
import com.example.mobilebanking.databinding.FragmentSmartOtpManageBinding;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import androidx.appcompat.app.AlertDialog;

/**
 * Quản lý Smart OTP (Figma: Quản lý Smart OTP): mã hiện tại tự làm mới mỗi 30 giây, đổi PIN, bật sinh trắc học mở khóa,
 * thiết bị liên kết; thêm "Hủy kích hoạt" kèm nhập lại mật khẩu. Màn chặn chụp màn hình vì hiển thị mã (FLAG_SECURE).
 */
public class SmartOtpManageFragment extends Fragment {

    private static final long TICK_MS = 1000;

    private FragmentSmartOtpManageBinding binding;
    private SmartOtpManageViewModel viewModel;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (binding == null) {
                return;
            }
            renderCode();
            handler.postDelayed(this, TICK_MS);
        }
    };
    private boolean toggling;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSmartOtpManageBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(SmartOtpManageViewModel.class);
        binding.rowDevice.setTitle(getString(R.string.otp_device, viewModel.deviceName()));
        binding.rowDevice.setOnClickListener(v ->
                NavHostFragment.findNavController(this).navigate(R.id.devicesFragment));
        binding.rowChangePin.setOnClickListener(v -> showChangePin());
        binding.btnDeactivate.setOnClickListener(v -> showDeactivate());

        binding.rowBiometric.getSwitch().setChecked(viewModel.isBiometricEnabled());
        binding.rowBiometric.getSwitch().setOnCheckedChangeListener((button, checked) -> {
            if (toggling) {
                return;
            }
            BiometricHelper.confirmToggle(this, checked, enabled -> {
                toggling = true;
                viewModel.setBiometricEnabled(enabled);
                binding.rowBiometric.getSwitch().setChecked(enabled);
                toggling = false;
            });
        });
        binding.rowBiometric.setOnClickListener(v -> binding.rowBiometric.getSwitch().toggle());
        renderCode();
    }

    private void renderCode() {
        binding.tvCode.setText(viewModel.currentCode());
        int remaining = viewModel.secondsRemaining();
        binding.countdown.setProgress(remaining);
        binding.tvRefresh.setText(getString(R.string.otp_refresh, remaining));
    }

    // ---- Đổi PIN ----

    private void showChangePin() {
        DialogChangePinBinding dialogBinding = DialogChangePinBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.pin_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.pin_ok, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            dialogBinding.tilOldPin.setError(null);
            dialogBinding.tilNewPin.setError(null);
            dialogBinding.tilConfirmPin.setError(null);
            String oldPin = String.valueOf(dialogBinding.etOldPin.getText());
            String newPin = String.valueOf(dialogBinding.etNewPin.getText());
            String confirm = String.valueOf(dialogBinding.etConfirmPin.getText());
            if (!newPin.equals(confirm)) {
                dialogBinding.tilConfirmPin.setError(getString(R.string.pin_err_mismatch));
                return;
            }
            SmartOtpManager.ChangeResult result = viewModel.changePin(oldPin, newPin);
            switch (result) {
                case OK:
                    dialog.dismiss();
                    Snackbar.make(binding.getRoot(), R.string.pin_changed, Snackbar.LENGTH_LONG).show();
                    break;
                case WRONG_OLD_PIN:
                    dialogBinding.tilOldPin.setError(getString(R.string.pin_err_wrong_old));
                    break;
                case INVALID_NEW_PIN:
                    dialogBinding.tilNewPin.setError(getString(R.string.pin_err_invalid));
                    break;
                case SAME_AS_OLD:
                    dialogBinding.tilNewPin.setError(getString(R.string.pin_err_same));
                    break;
                default:
                    dialogBinding.tilOldPin.setError(getString(R.string.pin_err_not_active));
                    break;
            }
        });
    }

    // ---- Hủy kích hoạt ----

    private void showDeactivate() {
        DialogPasswordConfirmBinding dialogBinding = DialogPasswordConfirmBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.deact_title)
                .setMessage(R.string.deact_body)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.deact_ok, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String password = String.valueOf(dialogBinding.etPassword.getText());
            v.setEnabled(false);
            Background.run(() -> viewModel.verifyPassword(password), verified -> {
                v.setEnabled(true);
                if (!isAdded()) {
                    return;
                }
                if (!verified) {
                    dialogBinding.tilPassword.setError(getString(R.string.deact_wrong));
                    return;
                }
                if (viewModel.deactivate(true) == SmartOtpManager.DeactivateResult.OK) {
                    dialog.dismiss();
                    // Hủy kích hoạt = đặt lại: đăng xuất để lần đăng nhập sau thiết lập PIN mới
                    ServiceLocator.authRepository().logout();
                    Toast.makeText(requireContext(), R.string.deact_done, Toast.LENGTH_LONG).show();
                    NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
                }
            }, error -> {
                v.setEnabled(true);
                if (isAdded()) {
                    dialogBinding.tilPassword.setError(getString(R.string.pw_service_error));
                }
            });
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.post(ticker);
    }

    @Override
    public void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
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
        handler.removeCallbacks(ticker);
        super.onDestroyView();
        binding = null;
    }
}
