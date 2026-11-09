package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewOtpInputBinding;

/**
 * Ô nhập mã OTP dạng các ô số riêng (Figma: Xác thực thiết bị mới). Ô đang nhập viền tím,
 * ô lỗi viền đỏ. Nhập bằng bàn phím số hệ thống thông qua một EditText trong suốt phía trên.
 */
public class OtpInputView extends FrameLayout {

    public interface OnCodeChangedListener {
        void onCodeChanged(@NonNull String code, boolean complete);
    }

    private static final int DEFAULT_LENGTH = 6;
    private static final long SHOW_KEYBOARD_DELAY_MS = 300;

    private final ViewOtpInputBinding binding;
    private final TextView[] boxes;
    private final int length;
    private boolean error;
    /** Mặc định ẩn mã (dấu chấm); nút con mắt bên dưới để hiện tạm. */
    private boolean masked = true;
    private OnCodeChangedListener listener;

    public OtpInputView(@NonNull Context context) {
        this(context, null);
    }

    public OtpInputView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public OtpInputView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        int len = DEFAULT_LENGTH;
        boolean inlineToggle = false;
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavOtpInputView, defStyleAttr, 0);
            try {
                len = a.getInt(R.styleable.MavOtpInputView_mavOtpLength, DEFAULT_LENGTH);
                inlineToggle = a.getBoolean(R.styleable.MavOtpInputView_mavOtpInlineToggle, false);
            } finally {
                a.recycle();
            }
        }
        length = len;
        binding = ViewOtpInputBinding.inflate(LayoutInflater.from(context), this);

        boxes = new TextView[length];
        int gap = getResources().getDimensionPixelSize(R.dimen.mav_space_xs);
        LayoutInflater inflater = LayoutInflater.from(context);
        for (int i = 0; i < length; i++) {
            TextView box = (TextView) inflater.inflate(R.layout.item_otp_box, binding.llBoxes, false);
            if (i > 0) {
                ((LinearLayout.LayoutParams) box.getLayoutParams()).setMarginStart(gap);
            }
            binding.llBoxes.addView(box);
            boxes[i] = box;
        }

        binding.etOtpInput.setFilters(new InputFilter[]{new InputFilter.LengthFilter(length)});
        binding.etOtpInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                render();
                if (listener != null) {
                    listener.onCodeChanged(s.toString(), s.length() == length);
                }
            }
        });
        binding.etOtpInput.setOnFocusChangeListener((v, hasFocus) -> render());
        binding.btnToggleVisibility.setOnClickListener(v -> setMasked(!masked));
        if (inlineToggle) {
            // Nút mắt nằm bên phải cùng hàng các ô, trong nền tròn; hàng ô chừa chỗ cho nút
            int eye = getResources().getDimensionPixelSize(R.dimen.mav_size_icon_button);
            ViewGroup.MarginLayoutParams boxesLp = (ViewGroup.MarginLayoutParams) binding.llBoxes.getLayoutParams();
            boxesLp.bottomMargin = 0;
            boxesLp.setMarginEnd(eye + gap);
            FrameLayout.LayoutParams eyeLp = (FrameLayout.LayoutParams) binding.btnToggleVisibility.getLayoutParams();
            eyeLp.gravity = Gravity.END | Gravity.CENTER_VERTICAL;
            binding.btnToggleVisibility.setLayoutParams(eyeLp);
            binding.btnToggleVisibility.setBackgroundResource(R.drawable.bg_circle_brand_tint);
        }
        render();
    }

    @NonNull
    public String getCode() {
        Editable text = binding.etOtpInput.getText();
        return text == null ? "" : text.toString();
    }

    public void clear() {
        binding.etOtpInput.setText("");
    }

    /** true = tô viền đỏ cho các ô (mã sai). Tự bỏ khi người dùng gõ lại. */
    public void setError(boolean error) {
        this.error = error;
        render();
    }

    /** true = hiện dấu chấm thay cho chữ số (nhập PIN). */
    public void setMasked(boolean masked) {
        this.masked = masked;
        render();
    }

    public void setOnCodeChangedListener(@Nullable OnCodeChangedListener listener) {
        this.listener = listener;
    }

    /**
     * Đưa focus vào ô nhập (ô đầu sáng viền tím) và mở bàn phím số. Lệnh mở IME gọi quá sớm khi
     * màn vừa tạo thường bị hệ thống bỏ qua, nên chờ view gắn vào cửa sổ rồi mới mở, có trễ ngắn.
     */
    public void requestInputFocus() {
        final EditText input = binding.etOtpInput;
        input.requestFocus();
        Runnable showKeyboard = () -> {
            WindowInsetsControllerCompat controller = ViewCompat.getWindowInsetsController(input);
            if (controller != null) {
                controller.show(WindowInsetsCompat.Type.ime());
            }
        };
        if (ViewCompat.isAttachedToWindow(input)) {
            input.postDelayed(showKeyboard, SHOW_KEYBOARD_DELAY_MS);
        } else {
            input.addOnAttachStateChangeListener(new OnAttachStateChangeListener() {
                @Override
                public void onViewAttachedToWindow(@NonNull View v) {
                    v.removeOnAttachStateChangeListener(this);
                    v.postDelayed(showKeyboard, SHOW_KEYBOARD_DELAY_MS);
                }

                @Override
                public void onViewDetachedFromWindow(@NonNull View v) {
                }
            });
        }
    }

    private void render() {
        binding.btnToggleVisibility.setImageResource(masked ? R.drawable.ic_eye : R.drawable.ic_eye_off);
        String code = getCode();
        boolean focused = binding.etOtpInput.hasFocus();
        for (int i = 0; i < length; i++) {
            boxes[i].setText(i < code.length() ? (masked ? "•" : String.valueOf(code.charAt(i))) : "");
            int bg;
            if (error) {
                bg = R.drawable.bg_otp_box_error;
            } else if (focused && i == Math.min(code.length(), length - 1)) {
                bg = R.drawable.bg_otp_box_active;
            } else {
                bg = R.drawable.bg_otp_box_default;
            }
            boxes[i].setBackgroundResource(bg);
        }
    }
}
