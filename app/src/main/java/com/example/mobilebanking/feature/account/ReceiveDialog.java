package com.example.mobilebanking.feature.account;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogReceiveBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.rules.AccountNumberRule;
import com.google.android.material.bottomsheet.BottomSheetDialog;

/** "Nhận tiền": hiện tên chủ và số tài khoản để người khác chuyển tiền; sao chép hoặc chia sẻ (không gửi đi đâu khác). */
public final class ReceiveDialog {

    private ReceiveDialog() {
    }

    public static void show(@NonNull Context context, @NonNull Account account, @NonNull String ownerName) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        DialogReceiveBinding binding = DialogReceiveBinding.inflate(LayoutInflater.from(context));
        binding.tvOwner.setText(ownerName);
        binding.tvNumber.setText(AccountNumberRule.format(account.getNumber()));
        binding.btnCopy.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.recv_title),
                        account.getNumber()));
                Toast.makeText(context, R.string.recv_copied, Toast.LENGTH_SHORT).show();
            }
            dialog.dismiss();
        });
        binding.btnShare.setOnClickListener(v -> {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,
                    context.getString(R.string.recv_share_text, ownerName, account.getNumber()));
            context.startActivity(Intent.createChooser(send, context.getString(R.string.recv_share_title))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            dialog.dismiss();
        });
        dialog.setContentView(binding.getRoot());
        dialog.show();
    }
}
