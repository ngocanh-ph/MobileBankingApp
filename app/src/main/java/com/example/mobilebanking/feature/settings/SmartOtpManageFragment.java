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
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Background;
import com.example.mobilebanking.core.MavLock;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.security.SmartOtpBiometrics;
import com.example.mobilebanking.core.ui.SecureWindow;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.DialogChangePinBinding;
import com.example.mobilebanking.databinding.DialogPasswordConfirmBinding;
import com.example.mobilebanking.databinding.DialogUnlockPinBinding;
import com.example.mobilebanking.databinding.FragmentSmartOtpManageBinding;
import com.example.mobilebanking.domain.rules.PinPolicy;
import com.example.mobilebanking.domain.security.OtpCheck;
import com.example.mobilebanking.domain.security.SecretStore;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Quản lý Smart OTP (Figma: Quản lý Smart OTP): mã TOTP thật tự làm mới mỗi 30 giây, đổi PIN, bật mở khóa bằng vân tay,
 * thiết bị liên kết; thêm "Hủy kích hoạt" kèm nhập lại mật khẩu. Secret được mã hóa trong Keystore nên mã chỉ hiện sau khi
 * mở khóa bằng PIN hoặc vân tay (bước thêm so với Figma); rời màn là khóa lại. Màn chặn chụp màn hình (FLAG_SECURE).
 */
public class SmartOtpManageFragment extends Fragment {

    private static final long TICK_MS = 1000;
    private static final String MASKED_CODE = "••• •••";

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
        binding.codeCard.setOnClickListener(v -> {
            if (!viewModel.isUnlocked()) {
                startUnlock();
            }
        });
        setupBiometricSwitch();
        renderCode();
        if (savedInstanceState == null && !viewModel.isUnlocked() && viewModel.isBiometricEnabled()) {
            view.post(this::unlockWithFingerprint);
        }
    }

    private void renderCode() {
        String code = viewModel.currentCode();
        if (code == null) {
            binding.tvCode.setText(MASKED_CODE);
            binding.countdown.setProgress(0);
            binding.tvRefresh.setText(R.string.unlock_locked_hint);
            return;
        }
        binding.tvCode.setText(code);
        int remaining = viewModel.secondsRemaining();
        binding.countdown.setProgress(remaining);
        binding.tvRefresh.setText(getString(R.string.otp_refresh, remaining));
    }

    // ---- Mở khóa để xem mã ----

    private void startUnlock() {
        if (viewModel.isBiometricEnabled() && SmartOtpBiometrics.isAvailable(requireContext())) {
            unlockWithFingerprint();
        } else {
            promptPin(unused -> renderCode());
        }
    }

    private void unlockWithFingerprint() {
        SecretStore.Credential credential = ServiceLocator.smartOtpManager().credentialOf(viewModel.userId());
        if (credential == null || !credential.hasBiometric() || binding == null) {
            promptPin(unused -> renderCode());
            return;
        }
        SmartOtpBiometrics.unlock(requireActivity(), viewModel.userId(), credential.getBiometricBlob(),
                credential.getBiometricIv(), new SmartOtpBiometrics.UnlockCallback() {
                    @Override
                    public void onUnlocked(@NonNull byte[] secret) {
                        if (binding == null) {
                            Arrays.fill(secret, (byte) 0);
                            return;
                        }
                        MavLock.screen("SmartOtpManageFragment(vân tay)");
                        OtpCheck check = viewModel.unlockWithSecret(secret);
                        if (!check.isOk()) {
                            showBlocked(check);
                        }
                        renderCode();
                    }

                    @Override
                    public void onInvalidated() {
                        viewModel.disableBiometric();
                        if (binding != null) {
                            Snackbar.make(binding.getRoot(), R.string.transfer_otp_bio_invalidated,
                                    Snackbar.LENGTH_LONG).show();
                            binding.rowBiometric.getSwitch().setChecked(false);
                        }
                    }

                    @Override
                    public void onFailure() {
                        // Hủy: vẫn mở được bằng PIN khi chạm vào thẻ mã
                    }
                });
    }

    /** Hộp thoại nhập PIN để mở khóa; đúng thì gọi {@code onUnlocked}. */
    private void promptPin(@NonNull Consumer<Boolean> onUnlocked) {
        DialogUnlockPinBinding dialogBinding = DialogUnlockPinBinding.inflate(getLayoutInflater());
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.unlock_pin_title)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.unlock_pin_ok, null)
                .create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String pin = String.valueOf(dialogBinding.etUnlockPin.getText());
            dialogBinding.etUnlockPin.setText("");
            Background.run(() -> {
                MavLock.screen("SmartOtpManageFragment");
                return viewModel.unlockWithPin(pin);
            }, check -> {
                if (!isAdded()) {
                    return;
                }
                if (check.isOk()) {
                    dialog.dismiss();
                    onUnlocked.accept(true);
                } else if (check.getStatus() == OtpCheck.Status.WRONG) {
                    dialogBinding.tilUnlockPin.setError(getString(R.string.unlock_wrong, check.getAttemptsLeft()));
                } else {
                    dialog.dismiss();
                    showBlocked(check);
                }
            }, error -> {
                if (isAdded()) {
                    dialogBinding.tilUnlockPin.setError(getString(R.string.pw_service_error));
                }
            });
        });
    }

    private void showBlocked(@NonNull OtpCheck check) {
        if (binding == null) {
            return;
        }
        int message;
        switch (check.getStatus()) {
            case ACCOUNT_LOCKED:
                message = R.string.transfer_otp_account_locked;
                break;
            case NOT_ACTIVE:
                message = R.string.transfer_otp_not_active;
                break;
            default:
                long seconds = Math.max(1, check.getLockedFor().getSeconds());
                Snackbar.make(binding.getRoot(), getString(R.string.transfer_otp_locked, seconds / 60, seconds % 60),
                        Snackbar.LENGTH_LONG).show();
                return;
        }
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
    }

    // ---- Mở khóa bằng vân tay ----

    private void setupBiometricSwitch() {
        binding.rowBiometric.getSwitch().setChecked(viewModel.isBiometricEnabled());
        binding.rowBiometric.getSwitch().setOnCheckedChangeListener((button, checked) -> {
            if (toggling) {
                return;
            }
            if (!checked) {
                viewModel.disableBiometric();
                SmartOtpBiometrics.deleteKey(requireContext(), viewModel.userId());
                return;
            }
            if (!SmartOtpBiometrics.isAvailable(requireContext())) {
                Toast.makeText(requireContext(), R.string.bio_none, Toast.LENGTH_LONG).show();
                resetSwitch(false);
                return;
            }
            // Bọc secret bằng khóa sinh trắc cần secret: phải mở khóa bằng PIN trước
            if (viewModel.isUnlocked()) {
                enrollBiometric();
            } else {
                promptPin(unused -> {
                    renderCode();
                    enrollBiometric();
                });
            }
        });
        binding.rowBiometric.setOnClickListener(v -> binding.rowBiometric.getSwitch().toggle());
    }

    private void enrollBiometric() {
        byte[] secret = viewModel.secretCopy();
        if (secret == null) {
            resetSwitch(false);
            return;
        }
        SmartOtpBiometrics.enroll(requireActivity(), viewModel.userId(), secret, new SmartOtpBiometrics.EnrollCallback() {
            @Override
            public void onEnrolled(@NonNull byte[] blob, @NonNull byte[] iv) {
                Arrays.fill(secret, (byte) 0);
                viewModel.enableBiometric(blob, iv);
                resetSwitch(true);
            }

            @Override
            public void onFailure() {
                Arrays.fill(secret, (byte) 0);
                if (isAdded()) {
                    Toast.makeText(requireContext(), R.string.bio_failed, Toast.LENGTH_SHORT).show();
                }
                resetSwitch(false);
            }
        });
    }

    private void resetSwitch(boolean checked) {
        if (binding == null) {
            return;
        }
        toggling = true;
        binding.rowBiometric.getSwitch().setChecked(checked);
        toggling = false;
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
            PinPolicy.Error weak = PinPolicy.validate(newPin);
            if (weak != null) {
                dialogBinding.tilNewPin.setError(getString(pinErrorMessage(weak)));
                return;
            }
            if (!newPin.equals(confirm)) {
                dialogBinding.tilConfirmPin.setError(getString(R.string.pin_err_mismatch));
                return;
            }
            Background.run(() -> viewModel.changePin(oldPin, newPin), result -> {
                if (!isAdded()) {
                    return;
                }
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
                    case LOCKED:
                        dialogBinding.tilOldPin.setError(getString(R.string.pin_err_locked));
                        break;
                    default:
                        dialogBinding.tilOldPin.setError(getString(R.string.pin_err_not_active));
                        break;
                }
            }, error -> {
                if (isAdded()) {
                    dialogBinding.tilOldPin.setError(getString(R.string.pw_service_error));
                }
            });
        });
    }

    /** Câu báo PIN yếu (dùng chung với màn thiết lập PIN). */
    static int pinErrorMessage(@NonNull PinPolicy.Error error) {
        switch (error) {
            case ALL_SAME_DIGITS:
                return R.string.pin_err_same_digits;
            case SEQUENTIAL:
                return R.string.pin_err_sequential;
            default:
                return R.string.pin_err_invalid;
        }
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
                    SmartOtpBiometrics.deleteKey(requireContext(), viewModel.userId());
                    ServiceLocator.securityPreferences().setOtpBiometricEnabled(viewModel.userId(), false);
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
        // Rời màn hoặc xuống nền là khóa lại: secret không nằm lâu trong RAM
        if (viewModel != null) {
            viewModel.lock();
        }
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(ticker);
        super.onDestroyView();
        binding = null;
    }
}
