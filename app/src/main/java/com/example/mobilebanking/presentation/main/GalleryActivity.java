package com.example.mobilebanking.presentation.main;

import com.example.mobilebanking.R;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.mobilebanking.databinding.ActivityGalleryBinding;

/**
 * Màn xem trước mọi component và biến thể của Design System (chỉ dùng khi phát triển).
 * Chưa đặt làm launcher: mở bằng "adb shell am start -n com.example.mobilebanking/.GalleryActivity"
 * hoặc Run Configuration chọn GalleryActivity.
 */
public class GalleryActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        ActivityGalleryBinding binding = ActivityGalleryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Biến thể Error: viền đỏ + gợi ý đỏ. Biến thể Focused: viền tím khi có focus.
        binding.tilError.setError(getString(R.string.gallery_input_hint));
        binding.tilFocused.requestFocus();
    }
}
