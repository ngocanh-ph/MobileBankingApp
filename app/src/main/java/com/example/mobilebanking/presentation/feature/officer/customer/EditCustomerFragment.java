package com.example.mobilebanking.presentation.feature.officer.customer;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.FragmentEditCustomerBinding;
import com.example.mobilebanking.domain.model.customer.Customer;
import com.example.mobilebanking.domain.model.customer.CustomerStatus;
import com.example.mobilebanking.domain.model.system.OfficerError;
import com.example.mobilebanking.domain.usecase.customer.LockCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.UnlockCustomerUseCase;
import com.example.mobilebanking.domain.usecase.customer.UpdateProfileUseCase;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.presentation.feature.officer.OfficerFragment;
import com.example.mobilebanking.presentation.feature.officer.OfficerViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Sửa thông tin khách (Figma: Officer · Sửa thông tin khách): chỉ sửa số điện thoại, email, địa chỉ; họ tên, CCCD,
 * ngày sinh khớp eKYC nên không có ô nhập. Bắt buộc nhập lý do; lưu qua {@link UpdateProfileUseCase} (ghi audit
 * EDIT_CUSTOMER với giá trị trước và sau).
 */
public class EditCustomerFragment extends OfficerFragment {

    private FragmentEditCustomerBinding binding;
    private OfficerViewModel viewModel;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEditCustomerBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = officerViewModel();

        Customer customer = viewModel.getSelectedCustomer().getValue();
        if (customer == null) {
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        binding.customerCard.bind(customer);
        binding.customerCard.setClickable(false);
        if (savedInstanceState == null) {
            binding.etPhone.setText(customer.getPhone());
            binding.etEmail.setText(customer.getEmail());
            binding.etAddress.setText(customer.getAddress());
        }
        clearErrorOnEdit(binding.etPhone, binding.tilPhone);
        clearErrorOnEdit(binding.etEmail, binding.tilEmail);
        clearErrorOnEdit(binding.etAddress, binding.tilAddress);
        clearErrorOnEdit(binding.etReason, binding.tilReason);

        // Địa chỉ chọn Tỉnh/Thành, Phường/Xã và số nhà bằng sheet giống lúc tạo khách; không gõ tự do
        binding.etAddress.setOnClickListener(v -> pickAddress());
        binding.tilAddress.setEndIconOnClickListener(v -> pickAddress());
        // Ô lý do chỉ hiện khi đã sửa gì đó, không đổi gì thì Lưu báo "chưa có thông tin nào thay đổi"
        android.text.TextWatcher dirtyWatcher = new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                renderReasonBlock();
            }
        };
        binding.etPhone.addTextChangedListener(dirtyWatcher);
        binding.etEmail.addTextChangedListener(dirtyWatcher);
        binding.etAddress.addTextChangedListener(dirtyWatcher);
        renderReasonBlock();

        showLockState(customer.getStatus());
        binding.btnManageAccounts.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_edit_customer_to_manage_accounts));
        binding.btnUnlock.setOnClickListener(v -> askUnlockReason());
        binding.btnLock.setOnClickListener(v -> askLockReason());
        viewModel.getSelectedCustomer().observe(getViewLifecycleOwner(), selected -> {
            if (selected != null) {
                showLockState(selected.getStatus());
            }
        });
        viewModel.getLockEvents().observe(getViewLifecycleOwner(), event -> {
            LockCustomerUseCase.Result result = event.getContentIfNotHandled();
            if (result != null) {
                onLockResult(result);
            }
        });
        viewModel.getUnlockEvents().observe(getViewLifecycleOwner(), event -> {
            UnlockCustomerUseCase.Result result = event.getContentIfNotHandled();
            if (result != null) {
                onUnlockResult(result);
            }
        });
        viewModel.getFaceState().observe(getViewLifecycleOwner(), this::showFaceState);
        viewModel.getFaceErrors().observe(getViewLifecycleOwner(), event -> {
            OfficerError error = event.getContentIfNotHandled();
            if (error != null) {
                MavToast.show(requireContext(), messageFor(error));
            }
        });
        viewModel.loadFaceState();
        binding.btnSave.setOnClickListener(v -> save());
        binding.etReason.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                save();
                return true;
            }
            return false;
        });
        viewModel.getBusy().observe(getViewLifecycleOwner(), busy -> binding.btnSave.setEnabled(!Boolean.TRUE.equals(busy)));
        viewModel.getEditEvents().observe(getViewLifecycleOwner(), event -> {
            UpdateProfileUseCase.Result result = event.getContentIfNotHandled();
            if (result != null) {
                onResult(result);
            }
        });
    }

    /** Trạng thái khuôn mặt: đã đăng ký chưa, quyền tự quét đang mở hay đóng, và nút đổi quyền. */
    private void showFaceState(@Nullable OfficerViewModel.FaceState state) {
        if (state == null || binding == null) {
            return;
        }
        binding.tvFaceStatus.setText(state.enrolled ? R.string.edit_customer_face_enrolled
                : R.string.edit_customer_face_not_enrolled);
        binding.tvFacePermission.setText(state.permissionOpen ? R.string.edit_customer_face_open
                : R.string.edit_customer_face_closed);
        binding.btnFacePermission.setText(state.permissionOpen ? R.string.edit_customer_face_close_button
                : R.string.edit_customer_face_open_button);
        binding.btnFacePermission.setEnabled(true);
        // Lần đầu khách tự quét được ngay: chỉ khách đã đăng ký mới cần cán bộ mở quyền quét lại
        int permissionVisibility = state.enrolled ? View.VISIBLE : View.GONE;
        binding.rowFacePermission.setVisibility(permissionVisibility);
        binding.btnFacePermission.setVisibility(permissionVisibility);
        // Chưa có khuôn mặt: mở màn chọn cách đăng ký (quét hộ tại quầy hoặc gửi yêu cầu cho khách)
        binding.btnFaceMethod.setVisibility(state.enrolled ? View.GONE : View.VISIBLE);
        binding.btnFaceMethod.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(R.id.action_edit_customer_to_face_method));
        binding.btnFacePermission.setOnClickListener(v -> viewModel.setFaceEnrollmentOpen(!state.permissionOpen));
    }

    /** Khách đang khóa thì hiện khối Mở khóa, đang hoạt động thì hiện nút Khóa tài khoản. */
    private void showLockState(@NonNull CustomerStatus status) {
        binding.blockUnlock.setVisibility(status == CustomerStatus.LOCKED ? View.VISIBLE : View.GONE);
        binding.btnLock.setVisibility(status == CustomerStatus.ACTIVE ? View.VISIBLE : View.GONE);
    }

    /** Hộp thoại nhập lý do (bắt buộc, ghi audit LOCK_CUSTOMER) rồi mới khóa. */
    private void askLockReason() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int pad = getResources().getDimensionPixelSize(R.dimen.mav_space_lg);
        FrameLayout holder = new FrameLayout(requireContext());
        holder.setPadding(pad, 0, pad, 0);
        holder.addView(input);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.lock_customer_dialog_title)
                .setMessage(R.string.lock_customer_dialog_message)
                .setView(holder)
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.lock_customer_confirm,
                        (d, w) -> viewModel.lockCustomer(input.getText().toString()))
                .show();
    }

    private void onLockResult(@NonNull LockCustomerUseCase.Result result) {
        if (result.isSuccess()) {
            MavToast.show(requireContext(), R.string.lock_customer_done);
            return;
        }
        LockCustomerUseCase.Error error = result.getError();
        int message;
        if (error == LockCustomerUseCase.Error.REASON_REQUIRED) {
            message = R.string.edit_customer_error_reason_empty;
        } else if (error == LockCustomerUseCase.Error.REASON_TOO_LONG) {
            message = R.string.edit_customer_error_reason_long;
        } else if (error == LockCustomerUseCase.Error.FORBIDDEN) {
            message = R.string.officer_error_forbidden;
        } else if (error == LockCustomerUseCase.Error.ALREADY_LOCKED || error == LockCustomerUseCase.Error.NOT_ACTIVE) {
            message = R.string.lock_customer_error_state;
        } else {
            message = R.string.officer_error_customer_not_found;
        }
        MavToast.show(requireContext(), message);
    }

    /** Hộp thoại nhập lý do (bắt buộc, ghi audit UNLOCK_CUSTOMER) rồi mới mở khóa. */
    private void askUnlockReason() {
        EditText input = new EditText(requireContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        int pad = getResources().getDimensionPixelSize(R.dimen.mav_space_lg);
        FrameLayout holder = new FrameLayout(requireContext());
        holder.setPadding(pad, 0, pad, 0);
        holder.addView(input);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.unlock_customer_dialog_title)
                .setMessage(R.string.unlock_customer_dialog_message)
                .setView(holder)
                .setNegativeButton(R.string.pin_cancel, null)
                .setPositiveButton(R.string.unlock_customer_confirm,
                        (d, w) -> viewModel.unlockCustomer(input.getText().toString()))
                .show();
    }

    private void onUnlockResult(@NonNull UnlockCustomerUseCase.Result result) {
        if (result.isSuccess()) {
            MavToast.show(requireContext(), R.string.unlock_customer_done);
            return;
        }
        UnlockCustomerUseCase.Error error = result.getError();
        int message;
        if (error == UnlockCustomerUseCase.Error.REASON_REQUIRED) {
            message = R.string.edit_customer_error_reason_empty;
        } else if (error == UnlockCustomerUseCase.Error.REASON_TOO_LONG) {
            message = R.string.edit_customer_error_reason_long;
        } else if (error == UnlockCustomerUseCase.Error.FORBIDDEN) {
            message = R.string.officer_error_forbidden;
        } else {
            message = R.string.officer_error_customer_not_found;
        }
        MavToast.show(requireContext(), message);
    }

    private void pickAddress() {
        hideKeyboard();
        com.example.mobilebanking.presentation.common.dialog.ContactEditSheets.showAddress(requireContext(), getLayoutInflater(),
                textOf(binding.etAddress), address -> {
                    binding.etAddress.setText(address);
                    binding.tilAddress.setError(null);
                });
    }

    /** Có ô nào khác với hồ sơ hiện tại không (so sau khi chuẩn hóa khoảng trắng). */
    private boolean hasChanges() {
        Customer customer = viewModel.getSelectedCustomer().getValue();
        if (customer == null) {
            return false;
        }
        return !textOf(binding.etPhone).trim().equals(nullToEmpty(customer.getPhone()))
                || !textOf(binding.etEmail).trim().equals(nullToEmpty(customer.getEmail()))
                || !textOf(binding.etAddress).trim().equals(nullToEmpty(customer.getAddress()));
    }

    private static String nullToEmpty(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private void renderReasonBlock() {
        if (binding == null || viewModel == null) {
            return;
        }
        binding.blockReason.setVisibility(hasChanges() ? View.VISIBLE : View.GONE);
    }

    private void save() {
        hideKeyboard();
        if (!hasChanges()) {
            MavToast.show(requireContext(), R.string.edit_customer_error_no_change);
            return;
        }
        viewModel.saveCustomerEdits(textOf(binding.etPhone), textOf(binding.etEmail), textOf(binding.etAddress),
                textOf(binding.etReason));
    }

    private void onResult(@NonNull UpdateProfileUseCase.Result result) {
        if (result.isSuccess()) {
            MavToast.show(requireContext(), R.string.edit_customer_saved);
            NavHostFragment.findNavController(this).popBackStack();
            return;
        }
        UpdateProfileUseCase.Error error = result.getError();
        if (error == null) {
            return;
        }
        switch (error) {
            case INVALID_PHONE:
                binding.tilPhone.setError(customerFieldMessage(result.getDetail(),
                        R.string.customer_error_phone_empty, R.string.customer_error_phone_invalid,
                        R.string.customer_error_phone_invalid));
                break;
            case DUPLICATE_PHONE:
                binding.tilPhone.setError(getString(R.string.edit_customer_error_duplicate_phone));
                break;
            case INVALID_EMAIL:
                binding.tilEmail.setError(getString(R.string.customer_error_email_invalid));
                break;
            case INVALID_ADDRESS:
                binding.tilAddress.setError(getString(R.string.customer_error_address_invalid));
                break;
            case REASON_REQUIRED:
                binding.tilReason.setError(getString(R.string.edit_customer_error_reason_empty));
                break;
            case REASON_TOO_LONG:
                binding.tilReason.setError(getString(R.string.edit_customer_error_reason_long));
                break;
            case NO_CHANGE:
                MavToast.show(requireContext(), R.string.edit_customer_error_no_change);
                break;
            case FORBIDDEN:
                MavToast.show(requireContext(), R.string.officer_error_forbidden);
                break;
            case SERVICE_UNAVAILABLE:
                MavToast.show(requireContext(), R.string.officer_error_service_unavailable);
                break;
            default:
                MavToast.show(requireContext(), R.string.officer_error_customer_not_found);
                break;
        }
    }

    /**
     * Cán bộ đang đứng cạnh khách khi khách tự quét: mở màn thì cứ vài giây đọc lại trạng thái khuôn mặt để thấy ngay
     * "Đã đăng ký" khi khách quét xong, không phải thoát ra vào lại.
     */
    private static final long FACE_REFRESH_MS = 3000;
    private final android.os.Handler faceHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable faceRefresh = new Runnable() {
        @Override
        public void run() {
            if (binding == null) {
                return;
            }
            viewModel.loadFaceState();
            faceHandler.postDelayed(this, FACE_REFRESH_MS);
        }
    };

    @Override
    public void onStart() {
        super.onStart();
        faceHandler.postDelayed(faceRefresh, FACE_REFRESH_MS);
    }

    @Override
    public void onStop() {
        super.onStop();
        faceHandler.removeCallbacks(faceRefresh);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
