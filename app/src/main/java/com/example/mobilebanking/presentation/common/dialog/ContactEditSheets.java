package com.example.mobilebanking.presentation.common.dialog;

import android.content.Context;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.DialogEditAddressBinding;
import com.example.mobilebanking.databinding.DialogEditEmailBinding;
import com.example.mobilebanking.domain.rules.CustomerValidator;
import com.example.mobilebanking.domain.service.address.VnAddressBook;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.function.Consumer;

/**
 * Hai popup sửa thông tin liên hệ dùng chung cho khách và cán bộ (Figma V3): "Sửa email" và "Sửa địa chỉ" (Tỉnh/Thành
 * phố, Phường/Xã theo tỉnh, số nhà). Chỉ kiểm tra định dạng và đổi so với giá trị cũ; việc xác thực (Smart OTP) và lưu do
 * nơi gọi quyết định qua {@code onSave}.
 */
public final class ContactEditSheets {

    private ContactEditSheets() {
    }

    /** Popup "Sửa email": gọi {@code onSave} với email mới đã hợp lệ và khác email cũ. */
    public static void showEmail(@NonNull Context context, @NonNull LayoutInflater inflater,
                                 @Nullable String current, @NonNull Consumer<String> onSave) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogEditEmailBinding sheet = DialogEditEmailBinding.inflate(inflater);
        dialog.setContentView(sheet.getRoot());
        sheet.etSheetEmail.setText(current == null ? "" : current);
        sheet.btnSheetCancel.setOnClickListener(v -> dialog.dismiss());
        sheet.btnSheetSave.setOnClickListener(v -> {
            CharSequence typed = sheet.etSheetEmail.getText();
            String email = CustomerValidator.normalizeDigits(typed == null ? "" : typed.toString());
            sheet.tilSheetEmail.setError(null);
            if (email.isEmpty()) {
                sheet.tilSheetEmail.setError(context.getString(R.string.pe_err_email_empty));
            } else if (CustomerValidator.validateEmail(email) != null) {
                sheet.tilSheetEmail.setError(context.getString(R.string.pe_err_email_format));
            } else if (email.equals(current)) {
                sheet.tilSheetEmail.setError(context.getString(R.string.pe_err_no_change));
            } else {
                dialog.dismiss();
                onSave.accept(email);
            }
        });
        dialog.show();
    }

    /** Popup "Sửa địa chỉ": gọi {@code onSave} với địa chỉ ghép "số nhà, phường, tỉnh" hợp lệ và khác địa chỉ cũ. */
    public static void showAddress(@NonNull Context context, @NonNull LayoutInflater inflater,
                                   @Nullable String current, @NonNull Consumer<String> onSave) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogEditAddressBinding sheet = DialogEditAddressBinding.inflate(inflater);
        dialog.setContentView(sheet.getRoot());
        VnAddressBook book = ServiceLocator.addressBook();
        String[] picked = new String[2]; // [0] tỉnh, [1] phường/xã
        sheet.etSheetProvince.setOnClickListener(v -> SearchPickerSheet.show(context,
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
                sheet.tilSheetProvince.setError(context.getString(R.string.pe_err_province));
                return;
            }
            SearchPickerSheet.show(context, R.string.picker_ward_title, R.string.picker_ward_hint,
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
            sheet.tilSheetStreet.setError(null);
            if (picked[0] == null) {
                sheet.tilSheetProvince.setError(context.getString(R.string.pe_err_province));
                return;
            }
            if (picked[1] == null) {
                sheet.tilSheetWard.setError(context.getString(R.string.pe_err_ward));
                return;
            }
            CharSequence street = sheet.etSheetStreet.getText();
            String address = CustomerValidator.normalizeName(
                    VnAddressBook.compose(street == null ? "" : street.toString(), picked[1], picked[0]));
            if (CustomerValidator.validateAddress(address) != null) {
                sheet.tilSheetStreet.setError(context.getString(R.string.pe_err_address_long,
                        CustomerValidator.MAX_ADDRESS_LENGTH));
            } else if (address.equals(current)) {
                sheet.tilSheetStreet.setError(context.getString(R.string.pe_err_no_change));
            } else {
                dialog.dismiss();
                onSave.accept(address);
            }
        });
        dialog.show();
    }
}
