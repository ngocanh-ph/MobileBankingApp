package com.example.mobilebanking.feature.qr;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentQrScanBinding;
import com.example.mobilebanking.domain.qr.QrPayload;
import com.example.mobilebanking.domain.qr.VietQrParser;
import com.example.mobilebanking.feature.ekyc.CameraBinder;
import com.example.mobilebanking.feature.ekyc.CameraPermissionHelper;
import com.example.mobilebanking.feature.ekyc.QrCameraController;
import com.google.android.material.snackbar.Snackbar;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.io.IOException;

/**
 * Quét mã QR (Figma V3, mục giữa thanh nav): đọc mã VietQR bằng camera sau hoặc từ ảnh trong thư viện. Mã hợp lệ thì mở
 * Chuyển tiền với tài khoản, số tiền, nội dung đã điền sẵn; mã khác chuẩn thì báo và tiếp tục quét.
 */
public class QrScanFragment extends Fragment {

    public static final String ARG_BIN = "qr_bin";
    public static final String ARG_ACCOUNT = "qr_account";
    public static final String ARG_AMOUNT = "qr_amount";
    public static final String ARG_NOTE = "qr_note";

    private static final String TAG = "MavQr";
    private static final long ERROR_COOLDOWN_MS = 2500;

    private FragmentQrScanBinding binding;
    private CameraPermissionHelper permission;
    private QrCameraController camera;
    private ActivityResultLauncher<PickVisualMediaRequest> imagePicker;
    private boolean handled;
    private long lastErrorAt;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission = new CameraPermissionHelper(this);
        imagePicker = registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), this::scanImage);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentQrScanBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        handled = false;
        binding.btnPickImage.setOnClickListener(v -> imagePicker.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));
        permission.ensure(this::startCamera, () -> {
            if (isAdded()) {
                Snackbar.make(binding.getRoot(), R.string.qr_camera_denied, Snackbar.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        stopCamera();
        super.onDestroyView();
        binding = null;
    }

    @Override
    public void onStart() {
        super.onStart();
        SystemBars.setLightStatusBar(requireActivity(), false);
    }

    @Override
    public void onStop() {
        super.onStop();
        SystemBars.setLightStatusBar(requireActivity(), true);
    }

    private void startCamera() {
        if (binding == null) {
            return;
        }
        stopCamera();
        camera = new QrCameraController(requireContext());
        camera.setListener(this::onRawValue);
        binding.previewView.setVisibility(View.VISIBLE);
        binding.ivCamera.setVisibility(View.GONE);
        camera.start(getViewLifecycleOwner(), binding.previewView, message -> {
            if (binding != null) {
                binding.previewView.setVisibility(View.INVISIBLE);
                binding.ivCamera.setVisibility(View.VISIBLE);
                CameraBinder.showError(binding.getRoot(), getString(R.string.face_camera_error, message),
                        this::startCamera);
            }
        });
    }

    private void stopCamera() {
        if (camera != null) {
            camera.stop();
            camera = null;
        }
    }

    private void scanImage(@Nullable Uri uri) {
        if (uri == null || binding == null) {
            return;
        }
        try {
            InputImage image = InputImage.fromFilePath(requireContext(), uri);
            BarcodeScanner scanner = BarcodeScanning.getClient(new BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(Barcode.FORMAT_QR_CODE).build());
            scanner.process(image)
                    .addOnSuccessListener(barcodes -> {
                        String value = barcodes.isEmpty() ? null : barcodes.get(0).getRawValue();
                        if (value == null) {
                            showInvalid(true, R.string.qr_image_no_qr);
                        } else {
                            onRawValue(value, true);
                        }
                    })
                    .addOnFailureListener(e -> showInvalid(true, R.string.qr_invalid))
                    .addOnCompleteListener(task -> scanner.close());
        } catch (IOException e) {
            showInvalid(true, R.string.qr_invalid);
        }
    }

    private void onRawValue(@NonNull String raw) {
        onRawValue(raw, false);
    }

    private void onRawValue(@NonNull String raw, boolean fromImage) {
        if (handled || binding == null) {
            return;
        }
        QrPayload payload = VietQrParser.parse(raw);
        if (payload == null) {
            VietQrParser.Problem problem = VietQrParser.diagnose(raw);
            // Chỉ ghi lý do và độ dài, không ghi nội dung mã (có thể chứa số tài khoản)
            Log.d(TAG, "QR không phải VietQR hợp lệ: " + problem + ", dài " + raw.length());
            showInvalid(fromImage, messageFor(problem));
            return;
        }
        handled = true;
        stopCamera();
        Bundle args = new Bundle();
        args.putString(ARG_BIN, payload.getBin());
        args.putString(ARG_ACCOUNT, payload.getAccountNumber());
        args.putLong(ARG_AMOUNT, payload.getAmount());
        args.putString(ARG_NOTE, payload.getNote());
        NavController nav = NavHostFragment.findNavController(this);
        nav.navigate(R.id.transfer_graph, args, new NavOptions.Builder().setPopUpTo(R.id.qrScanFragment, true).build());
    }

    @StringRes
    private static int messageFor(@Nullable VietQrParser.Problem problem) {
        if (problem == null) {
            return R.string.qr_invalid;
        }
        switch (problem) {
            case NOT_EMV:
                return R.string.qr_not_emv;
            case BAD_CRC:
                return R.string.qr_bad_crc;
            case NO_BANK_ACCOUNT:
                return R.string.qr_no_account;
            default:
                return R.string.qr_invalid;
        }
    }

    /** Báo mã không đọc được; khi quét camera liên tục thì cách nhau vài giây để không nhấp nháy. */
    private void showInvalid(boolean force, @StringRes int message) {
        long now = System.currentTimeMillis();
        if (binding == null || (!force && now - lastErrorAt < ERROR_COOLDOWN_MS)) {
            return;
        }
        lastErrorAt = now;
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
    }
}
