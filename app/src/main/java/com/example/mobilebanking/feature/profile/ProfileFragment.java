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
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.DialogAvatarOptionsBinding;
import com.example.mobilebanking.databinding.DialogEditAddressBinding;
import com.example.mobilebanking.databinding.DialogEditEmailBinding;
import com.example.mobilebanking.databinding.FragmentProfileBinding;
import com.example.mobilebanking.domain.address.VnAddressBook;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.usecase.SelfEditProfileUseCase;
import com.example.mobilebanking.ui.components.InfoRowView;
import com.example.mobilebanking.ui.dialog.LogoutConfirmDialog;
import com.example.mobilebanking.ui.dialog.SearchPickerSheet;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;

/**
 * Thông tin cá nhân (Figma V3, tab Cá nhân): ảnh đại diện, thẻ "Thông tin định danh" chỉ đọc (họ tên, CCCD, ngày sinh,
 * số điện thoại là tên đăng nhập), thẻ "Thông tin liên hệ" chỉ email và địa chỉ có bút sửa (mở popup), nhóm "Cài đặt An
 * toàn – Bảo mật" và Đăng xuất. Sửa email/địa chỉ phải qua Smart OTP; việc lưu nằm ở {@link SelfEditProfileUseCase}.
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
        binding.rowTxnAuth.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_profile_to_security));
        binding.rowLoginSettings.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_profile_to_login_settings));
        binding.btnLogout.setOnClickListener(v -> LogoutConfirmDialog.show(requireContext(), () -> {
            profileViewModel.logout();
            logoutToLogin();
        }));

        row(binding.rowName, R.string.pe_name_label, user.getDisplayName());
        Customer customer = editViewModel.currentCustomer();
        if (customer == null) {
            // Cán bộ không có hồ sơ khách: chỉ còn tên, ảnh và Đăng xuất
            binding.cardManaged.setVisibility(View.GONE);
            binding.groupEditable.setVisibility(View.GONE);
            binding.rowTxnAuth.setVisibility(View.GONE);
            binding.rowLoginSettings.setVisibility(View.GONE);
            return;
        }
        row(binding.rowCccd, R.string.pe_cccd_label, formatNationalId(customer.getNationalId()));
        row(binding.rowDob, R.string.pe_dob_label, DateUtils.formatDate(customer.getDateOfBirth()));
        row(binding.rowPhone, R.string.pe_phone_label, formatPhone(customer.getPhone()));
        row(binding.rowEmail, R.string.pe_email_label, customer.getEmail());
        row(binding.rowAddress, R.string.pe_address_label, customer.getAddress());
        binding.btnEditEmail.setOnClickListener(v -> showEmailSheet(customer));
        binding.btnEditAddress.setOnClickListener(v -> showAddressSheet(customer));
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

    /** Popup "Sửa email": kiểm định dạng rồi sang Smart OTP; địa chỉ giữ nguyên. */
    private void showEmailSheet(@NonNull Customer customer) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        DialogEditEmailBinding sheet = DialogEditEmailBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        sheet.etSheetEmail.setText(customer.getEmail());
        sheet.btnSheetCancel.setOnClickListener(v -> dialog.dismiss());
        sheet.btnSheetSave.setOnClickListener(v -> {
            String email = CustomerValidator.normalizeDigits(textOf(sheet.etSheetEmail.getText()));
            sheet.tilSheetEmail.setError(null);
            if (email.isEmpty()) {
                sheet.tilSheetEmail.setError(getString(R.string.pe_err_email_empty));
            } else if (CustomerValidator.validateEmail(email) != null) {
                sheet.tilSheetEmail.setError(getString(R.string.pe_err_email_format));
            } else if (email.equals(customer.getEmail())) {
                sheet.tilSheetEmail.setError(getString(R.string.pe_err_no_change));
            } else {
                dialog.dismiss();
                startOtp(email, customer.getAddress());
            }
        });
        dialog.show();
    }

    /** Popup "Sửa địa chỉ": chọn Tỉnh/Thành phố, Phường/Xã theo tỉnh, nhập số nhà; ghép lại thành một địa chỉ. */
    private void showAddressSheet(@NonNull Customer customer) {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        DialogEditAddressBinding sheet = DialogEditAddressBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        VnAddressBook book = ServiceLocator.addressBook();
        String[] picked = new String[2]; // [0] tỉnh, [1] phường/xã
        sheet.etSheetProvince.setOnClickListener(v -> SearchPickerSheet.show(requireContext(),
                R.string.picker_province_title, R.string.picker_province_hint, book.provinces(), picked[0], province -> {
                    if (!province.equals(picked[0])) {
                        picked[1] = null; // đổi tỉnh thì phải chọn lại phường/xã
                        sheet.etSheetWard.setText("");
                    }
                    picked[0] = province;
                    sheet.etSheetProvince.setText(province);
                    sheet.tilSheetProvince.setError(null);
                }));
        sheet.tilSheetProvince.setEndIconOnClickListener(v -> sheet.etSheetProvince.performClick());
        sheet.etSheetWard.setOnClickListener(v -> {
            if (picked[0] == null) {
                sheet.tilSheetProvince.setError(getString(R.string.pe_err_province));
                return;
            }
            SearchPickerSheet.show(requireContext(), R.string.picker_ward_title, R.string.picker_ward_hint,
                    book.wardsOf(picked[0]), picked[1], ward -> {
                        picked[1] = ward;
                        sheet.etSheetWard.setText(ward);
                        sheet.tilSheetWard.setError(null);
                    });
        });
        sheet.tilSheetWard.setEndIconOnClickListener(v -> sheet.etSheetWard.performClick());
        sheet.btnSheetCancel.setOnClickListener(v -> dialog.dismiss());
        sheet.btnSheetSave.setOnClickListener(v -> {
            sheet.tilSheetProvince.setError(null);
            sheet.tilSheetWard.setError(null);
            if (picked[0] == null) {
                sheet.tilSheetProvince.setError(getString(R.string.pe_err_province));
                return;
            }
            if (picked[1] == null) {
                sheet.tilSheetWard.setError(getString(R.string.pe_err_ward));
                return;
            }
            String address = CustomerValidator.normalizeName(
                    VnAddressBook.compose(textOf(sheet.etSheetStreet.getText()), picked[1], picked[0]));
            if (CustomerValidator.validateAddress(address) != null) {
                sheet.tilSheetStreet.setError(getString(R.string.pe_err_address_long,
                        CustomerValidator.MAX_ADDRESS_LENGTH));
            } else if (address.equals(customer.getAddress())) {
                sheet.tilSheetStreet.setError(getString(R.string.pe_err_no_change));
            } else {
                dialog.dismiss();
                startOtp(customer.getEmail(), address);
            }
        });
        dialog.show();
    }

    private void startOtp(@NonNull String email, @NonNull String address) {
        FormUtils.hideKeyboard(requireActivity());
        editViewModel.prepare(email, address);
        NavHostFragment.findNavController(this).navigate(R.id.action_profile_to_smart_otp);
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

    /** "079099012345" thành "079 099 012 345" (Figma hiển thị đủ số CCCD cho chính chủ). */
    @NonNull
    static String formatNationalId(@NonNull String id) {
        if (id.length() != 12) {
            return id;
        }
        return id.substring(0, 3) + " " + id.substring(3, 6) + " " + id.substring(6, 9) + " " + id.substring(9);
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
