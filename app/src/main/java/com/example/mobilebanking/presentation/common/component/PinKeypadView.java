package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;

/**
 * Bàn phím số tự vẽ cho PIN: 1-9, ô trống, 0, nút xóa (Figma: Thiết lập Smart OTP).
 * Dùng thay bàn phím hệ thống để PIN không lọt vào gợi ý/lịch sử của IME.
 */
public class PinKeypadView extends LinearLayout {

    public interface OnKeyListener {
        void onDigit(int digit);

        void onDelete();

        /** Nút vân tay ở ô trống góc dưới trái (chỉ hiện khi {@link #setFingerprintVisible}). */
        default void onFingerprint() {
        }
    }

    private OnKeyListener listener;
    private View fingerprintKey;

    public PinKeypadView(@NonNull Context context) {
        this(context, null);
    }

    public PinKeypadView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public PinKeypadView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        int gap = getResources().getDimensionPixelSize(R.dimen.mav_pin_key_gap);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int row = 0; row < 4; row++) {
            LinearLayout rowLayout = new LinearLayout(context);
            rowLayout.setOrientation(HORIZONTAL);
            LayoutParams rowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (row > 0) {
                rowParams.topMargin = gap;
            }
            addView(rowLayout, rowParams);
            for (int col = 0; col < 3; col++) {
                View cell = createCell(inflater, rowLayout, row, col);
                LinearLayout.LayoutParams cellParams = (LinearLayout.LayoutParams) cell.getLayoutParams();
                if (col > 0) {
                    cellParams.setMarginStart(gap);
                }
                rowLayout.addView(cell);
            }
        }
    }

    public void setOnPinKeyListener(@Nullable OnKeyListener listener) {
        this.listener = listener;
    }

    /** Hiện nút vân tay ở ô trống của Figma (khách đã bật mở khóa Smart OTP bằng sinh trắc học). */
    public void setFingerprintVisible(boolean visible) {
        if (fingerprintKey != null) {
            fingerprintKey.setVisibility(visible ? VISIBLE : INVISIBLE);
        }
    }

    private View createCell(LayoutInflater inflater, LinearLayout parent, int row, int col) {
        if (row == 3 && col == 0) {
            // Ô trống góc trái dưới của Figma: giữ chỗ cho cân hàng, hiện nút vân tay khi được bật
            FrameLayout finger = (FrameLayout) inflater.inflate(R.layout.item_pin_key, parent, false);
            finger.findViewById(R.id.tvKey).setVisibility(GONE);
            ImageView fingerIcon = finger.findViewById(R.id.ivKey);
            fingerIcon.setImageResource(R.drawable.ic_fingerprint);
            fingerIcon.setVisibility(VISIBLE);
            finger.setContentDescription(getContext().getString(R.string.mav_cd_pin_fingerprint));
            finger.setVisibility(INVISIBLE);
            finger.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onFingerprint();
                }
            });
            fingerprintKey = finger;
            return finger;
        }
        FrameLayout key = (FrameLayout) inflater.inflate(R.layout.item_pin_key, parent, false);
        TextView label = key.findViewById(R.id.tvKey);
        ImageView icon = key.findViewById(R.id.ivKey);
        if (row == 3 && col == 2) {
            label.setVisibility(GONE);
            icon.setVisibility(VISIBLE);
            key.setContentDescription(getContext().getString(R.string.mav_cd_pin_delete));
            key.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDelete();
                }
            });
        } else {
            final int digit = row == 3 ? 0 : row * 3 + col + 1;
            label.setText(String.valueOf(digit));
            key.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onDigit(digit);
                }
            });
        }
        return key;
    }
}
