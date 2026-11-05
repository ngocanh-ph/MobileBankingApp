package com.example.mobilebanking.feature.profile;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.DateUtils;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.security.LoginGate;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.DialogAvatarOptionsBinding;
import com.example.mobilebanking.databinding.FragmentProfileBinding;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.usecase.SelfEditProfileUseCase;
import com.example.mobilebanking.ui.components.InfoRowView;
import com.example.mobilebanking.ui.dialog.LogoutConfirmDialog;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;

/**
 * Thông tin cá nhân (Figma V3, tab Cá nhân): ảnh đại diện và Đổi ảnh, thẻ "Do ngân hàng quản lý" (họ tên, CCCD che giữa,
 * ngày sinh), form email và địa chỉ, Lưu thay đổi (qua Smart OTP), Đăng xuất. Số điện thoại là tên đăng nhập nên chỉ đọc.
 * Việc lưu nằm ở {@link SelfEditProfileUseCase}; form chỉ kiểm tra định dạng rồi sang Smart OTP.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;
    private ProfileViewModel profileViewModel;
    private SelfEditViewModel editViewModel;
    private String uid;
    private ActivityResultLauncher<PickVisualMediaRequest> avatarPicker;
    private ActivityResultLauncher<Uri> cameraLauncher;
    private ActivityResultLauncher<String> cameraPermission;
    private Uri cameraUri;
    private boolean updatingBiometric;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        avatarPicker = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            if (uri == null || uid == null || getContext() == null) {
                return;
            }
            AvatarStore.save(requireContext(), uid, uri, this::onAvatarSaved);
        });
        cameraLauncher = registerForActivityResult(new ActivityResultContracts.TakePicture(), taken -> {
            if (taken && cameraUri != null && uid != null && getContext() != null) {
                AvatarStore.save(requireContext(), uid, cameraUri, this::onAvatarSaved);
            }
        });
        cameraPermission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) {
                launchCamera();
            } else if (binding != null) {
                Snackbar.make(binding.getRoot(), R.string.avatar_camera_denied, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        profileViewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(ProfileViewModel.class);
        editViewModel = new ViewModelProvider(NavHostFragment.findNavController(this)
                .getViewModelStoreOwner(R.id.tab_profile), ServiceLocator.viewModelFactory())
                .get(SelfEditViewModel.class);
        User user = profileViewModel.getUser();
        if (user == null) {
            logoutToLogin();
            return;
        }
        uid = user.getId();
        AvatarStore.load(requireContext(), uid, this::onAvatarSaved);
        binding.btnChangeAvatar.setOnClickListener(v -> showAvatarSheet());
        binding.rowChangePassword.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.changePasswordFragment));
        binding.rowFaceEnroll.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.faceEnrollStatusFragment));
        setupBiometricLogin(user);
        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            profileViewModel.logout();
            logoutToLogin();
        }));

        row(binding.rowName, R.string.pe_name_label, user.getDisplayName());
        Customer customer = editViewModel.currentCustomer();
        if (customer == null) {
            // Cán bộ không có hồ sơ khách: chỉ còn tên, ảnh và Đăng xuất
            binding.rowCccd.setVisibility(View.GONE);
            binding.rowDob.setVisibility(View.GONE);
            binding.groupEditable.setVisibility(View.GONE);
            binding.btnSubmit.setVisibility(View.GONE);
            return;
        }
        row(binding.rowCccd, R.string.pe_cccd_label, maskNationalId(customer.getNationalId()));
        row(binding.rowDob, R.string.pe_dob_label, DateUtils.formatDate(customer.getDateOfBirth()));
        binding.etPhone.setText(formatPhone(customer.getPhone()));
        if (savedInstanceState == null) {
            // Quay về sau khi Smart OTP thất bại thì giữ giá trị khách đã nhập
            String pendingEmail = editViewModel.pendingEmail();
            String pendingAddress = editViewModel.pendingAddress();
            boolean edited = getArguments() != null && getArguments().getBoolean("edited", false);
            binding.etEmail.setText(!edited && pendingEmail != null ? pendingEmail : customer.getEmail());
            binding.etAddress.setText(!edited && pendingAddress != null ? pendingAddress : customer.getAddress());
        }
        binding.btnSubmit.setOnClickListener(v -> submit(customer));
        editViewModel.getFailures().observe(getViewLifecycleOwner(), event -> {
            SelfEditProfileUseCase.Error error = event.getContentIfNotHandled();
            if (error != null) {
                Snackbar.make(binding.getRoot(), messageFor(error), Snackbar.LENGTH_LONG).show();
            }
        });
        if (getArguments() != null && getArguments().getBoolean("edited", false)) {
            getArguments().putBoolean("edited", false);
            Snackbar.make(binding.getRoot(), R.string.pe_done, Snackbar.LENGTH_LONG).show();
        }
    }

    /** Bottom sheet "Ảnh đại diện": chụp ảnh mới, chọn từ thư viện, xóa ảnh hiện tại. */
    private void showAvatarSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        DialogAvatarOptionsBinding sheet = DialogAvatarOptionsBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        sheet.optCamera.setOnClickListener(v -> {
            dialog.dismiss();
            if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                cameraPermission.launch(Manifest.permission.CAMERA);
            }
        });
        sheet.optGallery.setOnClickListener(v -> {
            dialog.dismiss();
            avatarPicker.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
        });
        sheet.optRemove.setOnClickListener(v -> {
            dialog.dismiss();
            if (uid != null) {
                AvatarStore.delete(requireContext(), uid, () -> {
                    if (binding != null) {
                        binding.ivAvatar.setImageResource(R.drawable.ic_avatar_default);
                    }
                });
            }
        });
        sheet.btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void launchCamera() {
        File dir = new File(requireContext().getCacheDir(), "avatar");
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }
        cameraUri = FileProvider.getUriForFile(requireContext(),
                requireContext().getPackageName() + ".fileprovider", new File(dir, "capture.jpg"));
        cameraLauncher.launch(cameraUri);
    }

    /**
     * "Đăng nhập sinh trắc học": bật thì phải qua BiometricPrompt thật; trạng thái lưu trong SharedPreferences theo số
     * điện thoại. Màn Login chỉ cho đăng nhập sinh trắc khi đã bật ở đây và thiết bị còn tin cậy.
     */
    private void setupBiometricLogin(@NonNull User user) {
        String phone = user.getPhone();
        if (phone == null) {
            binding.rowBiometric.setVisibility(View.GONE);
            return;
        }
        MaterialSwitch toggle = binding.rowBiometric.getSwitch();
        toggle.setChecked(ServiceLocator.securityPreferences().isBiometricLoginEnabled(phone)
                && LoginGate.isEnrolled(requireContext(), phone));
        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (updatingBiometric) {
                return;
            }
            if (!checked) {
                // Tắt: xóa khóa Keystore; token Firebase bị hủy ở lần đăng xuất kế tiếp
                LoginGate.disable(requireContext(), phone);
                ServiceLocator.securityPreferences().setBiometricLoginEnabled(phone, false);
                return;
            }
            LoginGate.enable(requireActivity(), phone, new LoginGate.EnableCallback() {
                @Override
                public void onEnabled() {
                    ServiceLocator.securityPreferences().setBiometricLoginEnabled(phone, true);
                }

                @Override
                public void onFailure() {
                    if (binding == null) {
                        return;
                    }
                    Snackbar.make(binding.getRoot(), R.string.login_bio_enable_failed, Snackbar.LENGTH_LONG).show();
                    updatingBiometric = true;
                    toggle.setChecked(false);
                    updatingBiometric = false;
                }
            });
        });
        binding.rowBiometric.setOnClickListener(v -> toggle.toggle());
    }

    private void onAvatarSaved(@Nullable Bitmap bitmap) {
        if (binding == null) {
            return;
        }
        if (bitmap != null) {
            binding.ivAvatar.setImageBitmap(bitmap);
        } else if (binding.ivAvatar.getDrawable() == null) {
            binding.ivAvatar.setImageResource(R.drawable.ic_avatar_default);
        }
    }

    private void submit(@NonNull Customer customer) {
        FormUtils.hideKeyboard(requireActivity());
        String email = CustomerValidator.normalizeDigits(textOf(binding.etEmail.getText()));
        String address = CustomerValidator.normalizeName(textOf(binding.etAddress.getText()));
        binding.tilEmail.setError(null);
        binding.tilAddress.setError(null);
        boolean ok = true;
        if (email.isEmpty()) {
            binding.tilEmail.setError(getString(R.string.pe_err_email_empty));
            ok = false;
        } else if (CustomerValidator.validateEmail(email) != null) {
            binding.tilEmail.setError(getString(R.string.pe_err_email_format));
            ok = false;
        }
        if (address.isEmpty()) {
            binding.tilAddress.setError(getString(R.string.pe_err_address_empty));
            ok = false;
        } else if (CustomerValidator.validateAddress(address) != null) {
            binding.tilAddress.setError(getString(R.string.pe_err_address_long, CustomerValidator.MAX_ADDRESS_LENGTH));
            ok = false;
        }
        if (!ok) {
            return;
        }
        if (email.equals(customer.getEmail()) && address.equals(customer.getAddress())) {
            Snackbar.make(binding.getRoot(), R.string.pe_err_no_change, Snackbar.LENGTH_LONG).show();
            return;
        }
        editViewModel.prepare(email, address);
        NavHostFragment.findNavController(this).navigate(R.id.action_profile_to_smart_otp);
    }

    private void row(@NonNull InfoRowView row, int label, @NonNull String value) {
        row.setLabel(getString(label));
        row.setValue(value);
    }

    @NonNull
    private static String textOf(@Nullable CharSequence text) {
        return text == null ? "" : text.toString();
    }

    @NonNull
    private String messageFor(@NonNull SelfEditProfileUseCase.Error error) {
        switch (error) {
            case OTP_REQUIRED:
                return getString(R.string.pe_failed_otp);
            case SERVICE_UNAVAILABLE:
                return getString(R.string.pe_failed_unavailable);
            case NO_CHANGE:
                return getString(R.string.pe_err_no_change);
            default:
                return getString(R.string.pe_failed_generic);
        }
    }

    /** "079201001234" thành "079 201 ••• 234": chỉ lộ 6 số đầu và 3 số cuối. */
    @NonNull
    static String maskNationalId(@NonNull String id) {
        if (id.length() < 9) {
            return id;
        }
        return id.substring(0, 3) + " " + id.substring(3, 6) + " ••• " + id.substring(id.length() - 3);
    }

    /** "0901234567" thành "0901 234 567". */
    @NonNull
    static String formatPhone(@NonNull String phone) {
        if (phone.length() != 10) {
            return phone;
        }
        return phone.substring(0, 4) + " " + phone.substring(4, 7) + " " + phone.substring(7);
    }

    private void logoutToLogin() {
        NavHostFragment.findNavController(this).navigate(R.id.action_global_logout);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
