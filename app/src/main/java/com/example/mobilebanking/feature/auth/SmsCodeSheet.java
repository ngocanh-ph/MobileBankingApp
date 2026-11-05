package com.example.mobilebanking.feature.auth;

import android.content.Context;
import android.view.LayoutInflater;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogSmsCodeBinding;
import com.example.mobilebanking.domain.security.SimulatedSms;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/**
 * Bottom sheet nhập mã SMS giả lập (đổi mật khẩu lần đầu). Phát mã mới mỗi lần mở; mã hiện như một tin nhắn SMS để khách
 * nhập lại. Đúng thì gọi {@link Listener#onVerified()}; hết hạn hoặc nhập sai quá số lần thì khóa ô nhập, khách đóng và
 * bấm lại để nhận mã mới.
 */
public final class SmsCodeSheet {

    /** Mã đã đúng: tiếp tục bước đổi mật khẩu. */
    public interface Listener {
        void onVerified();
    }

    private SmsCodeSheet() {
    }

    /**
     * Hiện sheet và phát mã cho {@code userId}; {@code maskedPhone} chỉ dùng để hiển thị người nhận tin,
     * {@code bodyRes} là nội dung tin nhắn (tham số 1: mã, tham số 2: số phút hiệu lực).
     */
    public static void show(@NonNull Context context, @NonNull SimulatedSms sms, @NonNull String userId,
                            @NonNull String maskedPhone, @StringRes int bodyRes, @NonNull Listener listener) {
        String code = sms.issue(userId);
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogSmsCodeBinding binding = DialogSmsCodeBinding.inflate(LayoutInflater.from(context));
        dialog.setContentView(binding.getRoot());
        binding.tvSmsSender.setText(context.getString(R.string.sms_sender, maskedPhone));
        binding.tvSmsBody.setText(context.getString(bodyRes, code,
                SimulatedSms.VALIDITY_SECONDS / 60));
        binding.btnSmsCancel.setOnClickListener(v -> dialog.dismiss());
        binding.btnSmsConfirm.setOnClickListener(v -> {
            String input = binding.etSmsCode.getText() == null ? "" : binding.etSmsCode.getText().toString().trim();
            if (input.length() != 6) {
                binding.tilSmsCode.setError(context.getString(R.string.sms_code_length));
                return;
            }
            binding.tilSmsCode.setError(null);
            switch (sms.verify(userId, input)) {
                case OK:
                    dialog.dismiss();
                    listener.onVerified();
                    break;
                case WRONG:
                    binding.tilSmsCode.setError(context.getString(R.string.sms_wrong,
                            sms.remainingAttempts(userId)));
                    break;
                case EXPIRED:
                    lock(binding, context, R.string.sms_expired);
                    break;
                case LOCKED:
                    lock(binding, context, R.string.sms_locked);
                    break;
                default:
                    lock(binding, context, R.string.sms_expired);
                    break;
            }
        });
        dialog.show();
    }

    /** Khóa ô nhập khi mã không còn dùng được; khách đóng sheet và mở lại để nhận mã mới. */
    private static void lock(DialogSmsCodeBinding binding, Context context, int messageRes) {
        binding.tilSmsCode.setError(context.getString(messageRes));
        binding.etSmsCode.setEnabled(false);
        binding.btnSmsConfirm.setEnabled(false);
    }

    /** Che số điện thoại, chỉ giữ 3 số cuối: 0901234567 thành ******567. */
    @NonNull
    public static String mask(String phone) {
        if (phone == null || phone.length() <= 3) {
            return "***";
        }
        return "******" + phone.substring(phone.length() - 3);
    }
}
