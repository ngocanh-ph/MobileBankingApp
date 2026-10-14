package com.example.mobilebanking.ui.components;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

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

    private final ViewOtpInputBinding binding;
    private final TextView[] boxes;
    private final int length;
    private boolean error;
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
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavOtpInputView, defStyleAttr, 0);
            try {
                len = a.getInt(R.styleable.MavOtpInputView_mavOtpLength, DEFAULT_LENGTH);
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

    public void setOnCodeChangedListener(@Nullable OnCodeChangedListener listener) {
        this.listener = listener;
    }

    /** Đưa focus vào ô nhập và mở bàn phím số. */
    public void requestInputFocus() {
        binding.etOtpInput.requestFocus();
        binding.etOtpInput.post(() -> {
            InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.showSoftInput(binding.etOtpInput, InputMethodManager.SHOW_IMPLICIT);
            }
        });
    }

    private void render() {
        String code = getCode();
        boolean focused = binding.etOtpInput.hasFocus();
        for (int i = 0; i < length; i++) {
            boxes[i].setText(i < code.length() ? String.valueOf(code.charAt(i)) : "");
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
