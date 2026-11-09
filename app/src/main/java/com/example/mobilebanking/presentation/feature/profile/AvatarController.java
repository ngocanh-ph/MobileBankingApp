package com.example.mobilebanking.presentation.feature.profile;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.DialogAvatarOptionsBinding;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.io.File;
import java.util.function.Supplier;

/**
 * Đổi ảnh đại diện dùng chung cho khách và cán bộ: chụp ảnh mới, chọn từ thư viện hoặc xóa ảnh hiện tại. Ảnh lưu cục bộ
 * theo người dùng ({@link AvatarStore}). Phải tạo trong {@code Fragment.onCreate} vì đăng ký các launcher kết quả.
 */
public final class AvatarController {

    private final Fragment fragment;
    private final Supplier<String> uid;
    private final AvatarStore.Callback<Bitmap> onSaved;
    private final Runnable onRemoved;
    private final ActivityResultLauncher<PickVisualMediaRequest> picker;
    private final ActivityResultLauncher<Uri> camera;
    private final ActivityResultLauncher<String> cameraPermission;
    private Uri cameraUri;

    /**
     * @param uid     mã người dùng đang đăng nhập (null khi chưa có phiên)
     * @param onSaved nhận ảnh vừa lưu (hoặc null nếu không đọc được)
     * @param onRemoved gọi sau khi đã xóa ảnh, để màn quay về ảnh mặc định
     */
    public AvatarController(@NonNull Fragment fragment, @NonNull Supplier<String> uid,
                            @NonNull AvatarStore.Callback<Bitmap> onSaved, @NonNull Runnable onRemoved) {
        this.fragment = fragment;
        this.uid = uid;
        this.onSaved = onSaved;
        this.onRemoved = onRemoved;
        picker = fragment.registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
            String id = uid.get();
            if (uri != null && id != null && fragment.getContext() != null) {
                AvatarStore.save(fragment.requireContext(), id, uri, onSaved);
            }
        });
        camera = fragment.registerForActivityResult(new ActivityResultContracts.TakePicture(), taken -> {
            String id = uid.get();
            if (taken && cameraUri != null && id != null && fragment.getContext() != null) {
                AvatarStore.save(fragment.requireContext(), id, cameraUri, onSaved);
            }
        });
        cameraPermission = fragment.registerForActivityResult(new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        launchCamera();
                    } else if (fragment.getContext() != null) {
                        MavToast.show(fragment.requireContext(), R.string.avatar_camera_denied);
                    }
                });
    }

    /** Bottom sheet "Ảnh đại diện": chụp ảnh mới, chọn từ thư viện, xóa ảnh hiện tại. */
    public void showSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(fragment.requireContext());
        DialogAvatarOptionsBinding sheet = DialogAvatarOptionsBinding.inflate(fragment.getLayoutInflater());
        dialog.setContentView(sheet.getRoot());
        sheet.optCamera.setOnClickListener(v -> {
            dialog.dismiss();
            if (ContextCompat.checkSelfPermission(fragment.requireContext(), Manifest.permission.CAMERA)
                    == PackageManager.PERMISSION_GRANTED) {
                launchCamera();
            } else {
                cameraPermission.launch(Manifest.permission.CAMERA);
            }
        });
        sheet.optGallery.setOnClickListener(v -> {
            dialog.dismiss();
            picker.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build());
        });
        sheet.optRemove.setOnClickListener(v -> {
            dialog.dismiss();
            String id = uid.get();
            if (id != null) {
                AvatarStore.delete(fragment.requireContext(), id, onRemoved);
            }
        });
        sheet.btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void launchCamera() {
        File dir = new File(fragment.requireContext().getCacheDir(), "avatar");
        if (!dir.exists() && !dir.mkdirs()) {
            return;
        }
        cameraUri = FileProvider.getUriForFile(fragment.requireContext(),
                fragment.requireContext().getPackageName() + ".fileprovider", new File(dir, "capture.jpg"));
        camera.launch(cameraUri);
    }

    @Nullable
    Uri lastCameraUri() {
        return cameraUri;
    }
}
