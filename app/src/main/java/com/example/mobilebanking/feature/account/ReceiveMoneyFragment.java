package com.example.mobilebanking.feature.account;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentReceiveMoneyBinding;
import com.example.mobilebanking.domain.model.Account;
import com.example.mobilebanking.domain.model.AccountType;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.qr.QrBankDirectory;
import com.example.mobilebanking.domain.qr.VietQrBuilder;
import com.example.mobilebanking.ui.dialog.ListPickerDialog;
import com.google.android.material.snackbar.Snackbar;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Nhận tiền (Nạp tiền, Figma V3: Nhận tiền · VietQR): mã VietQR của tài khoản thanh toán để người khác quét và chuyển vào
 * (nạp từ tài khoản của mình hoặc của người khác), sao chép số tài khoản, hoặc nạp từ một tài khoản thanh toán khác của
 * chính khách (mở Chuyển tiền chế độ Cùng chủ) và nạp qua VNPay sandbox.
 */
public class ReceiveMoneyFragment extends Fragment {

    public static final String ARG_ACCOUNT_NUMBER = "accountNumber";
    private static final int QR_PIXELS = 640;

    private FragmentReceiveMoneyBinding binding;
    private List<Account> checking = new ArrayList<>();
    @Nullable
    private Account selected;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentReceiveMoneyBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        AccountListViewModel viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory())
                .get(AccountListViewModel.class);
        String wanted = getArguments() == null ? "" : getArguments().getString(ARG_ACCOUNT_NUMBER, "");
        binding.cardAccount.setOnClickListener(v -> pickAccount());
        binding.btnCopy.setOnClickListener(v -> copyNumber());
        binding.btnFromOwn.setOnClickListener(v -> fromOwnAccount());
        binding.btnVnPay.setOnClickListener(v -> NavHostFragment.findNavController(this)
                .navigate(Uri.parse("mavbank://utilities/vnpay")));
        viewModel.getAccounts().observe(getViewLifecycleOwner(), resource -> {
            if (resource.status != Resource.Status.SUCCESS || resource.data == null || binding == null) {
                return;
            }
            checking = new ArrayList<>();
            for (Account account : resource.data) {
                if (account.getType() == AccountType.CHECKING) {
                    checking.add(account);
                }
            }
            if (checking.isEmpty()) {
                Snackbar.make(binding.getRoot(), R.string.recv_no_account, Snackbar.LENGTH_LONG).show();
                NavHostFragment.findNavController(this).popBackStack();
                return;
            }
            Account current = selected;
            selected = null;
            for (Account account : checking) {
                if (current != null ? account.getNumber().equals(current.getNumber())
                        : account.getNumber().equals(wanted)) {
                    selected = account;
                }
            }
            if (selected == null) {
                selected = checking.get(0);
            }
            render();
        });
    }

    private void render() {
        if (binding == null || selected == null) {
            return;
        }
        User user = ServiceLocator.authRepository().getCurrentUser();
        String owner = user == null ? "" : user.getDisplayName().toUpperCase(Locale.ROOT);
        binding.tvAccountTitle.setText(getString(R.string.recv_account_title, selected.getName(),
                selected.getFormattedNumber()));
        binding.tvAccountOwner.setText(getString(R.string.recv_account_owner, owner));
        binding.tvNumber.setText(selected.getFormattedNumber());
        binding.ivAccountChevron.setVisibility(checking.size() > 1 ? View.VISIBLE : View.GONE);
        binding.btnFromOwn.setVisibility(checking.size() > 1 ? View.VISIBLE : View.GONE);
        binding.ivQr.setImageBitmap(qr(VietQrBuilder.build(QrBankDirectory.MAV_BIN, selected.getNumber(), 0, "")));
    }

    private void pickAccount() {
        if (checking.size() < 2) {
            return;
        }
        List<String> labels = new ArrayList<>();
        for (Account account : checking) {
            labels.add(getString(R.string.recv_account_title, account.getName(), account.getFormattedNumber()));
        }
        ListPickerDialog.show(requireContext(), R.string.recv_pick_account, labels, index -> {
            selected = checking.get(index);
            render();
        });
    }

    private void copyNumber() {
        if (selected == null) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.recv_number_label),
                    selected.getNumber()));
        }
        Snackbar.make(binding.getRoot(), R.string.recv_copied, Snackbar.LENGTH_SHORT).show();
    }

    /** Nạp từ tài khoản khác của mình: mở Chuyển tiền với tài khoản đang xem làm người nhận (Cùng chủ). */
    private void fromOwnAccount() {
        if (selected == null) {
            return;
        }
        Bundle args = new Bundle();
        args.putString("ownTarget", selected.getNumber());
        NavHostFragment.findNavController(this).navigate(R.id.transfer_graph, args);
    }

    /** Mã QR tím trên nền trắng (mã vuông, lề 1 ô) từ chuỗi VietQR. */
    @NonNull
    private Bitmap qr(@NonNull String content) {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.MARGIN, 1);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, QR_PIXELS, QR_PIXELS, hints);
            int ink = requireContext().getColor(R.color.mav_bg_brand);
            int[] pixels = new int[QR_PIXELS * QR_PIXELS];
            for (int y = 0; y < QR_PIXELS; y++) {
                for (int x = 0; x < QR_PIXELS; x++) {
                    pixels[y * QR_PIXELS + x] = matrix.get(x, y) ? ink : Color.WHITE;
                }
            }
            return Bitmap.createBitmap(pixels, QR_PIXELS, QR_PIXELS, Bitmap.Config.ARGB_8888);
        } catch (WriterException e) {
            throw new IllegalStateException("Không dựng được mã QR", e);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
