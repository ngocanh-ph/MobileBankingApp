package com.example.mobilebanking.presentation.service.qr;

import com.example.mobilebanking.presentation.identity.face.CameraBinder;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.core.UseCase;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Camera sau + ML Kit Barcode để đọc mã QR theo từng khung hình; mỗi mã đọc được gọi {@link Listener} ở luồng chính. */
public final class QrCameraController {

    private static final String TAG = "MAV_QR";

    public interface Listener {
        void onQr(@NonNull String rawValue);
    }

    public interface ErrorListener {
        void onError(@NonNull String message);
    }

    private final Context context;
    private final ExecutorService analysisExecutor = Executors.newSingleThreadExecutor();
    private final BarcodeScanner scanner = BarcodeScanning.getClient(new BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE).build());
    private volatile boolean closed;
    private volatile Listener listener;
    private ProcessCameraProvider provider;

    public QrCameraController(@NonNull Context context) {
        this.context = context.getApplicationContext();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @androidx.annotation.OptIn(markerClass = androidx.camera.core.ExperimentalGetImage.class)
    public void start(@NonNull LifecycleOwner owner, @NonNull PreviewView previewView, @NonNull ErrorListener errors) {
        CameraBinder.bind(context, owner, false, () -> closed, () -> {
            Preview preview = CameraBinder.newPreview(previewView);
            ImageAnalysis analysis = new ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build();
            analysis.setAnalyzer(analysisExecutor, image -> {
                android.media.Image media = image.getImage();
                if (media == null || closed) {
                    image.close();
                    return;
                }
                InputImage input = InputImage.fromMediaImage(media, image.getImageInfo().getRotationDegrees());
                scanner.process(input)
                        .addOnSuccessListener(ContextCompat.getMainExecutor(context), this::deliver)
                        .addOnCompleteListener(task -> image.close());
            });
            return new UseCase[]{preview, analysis};
        }, new CameraBinder.Callback() {
            @Override
            public void onBound(@NonNull ProcessCameraProvider p) {
                provider = p;
            }

            @Override
            public void onError(@NonNull String message) {
                errors.onError(message);
            }
        });
    }

    private void deliver(@NonNull List<Barcode> barcodes) {
        Listener l = listener;
        if (l == null || closed) {
            return;
        }
        for (Barcode barcode : barcodes) {
            String value = barcode.getRawValue();
            if (value != null && !value.isEmpty()) {
                l.onQr(value);
                return;
            }
        }
    }

    public void stop() {
        closed = true;
        listener = null;
        if (provider != null) {
            provider.unbindAll();
        }
        analysisExecutor.shutdown();
        try {
            scanner.close();
        } catch (RuntimeException e) {
            Log.w(TAG, "Không đóng được scanner", e);
        }
    }
}
