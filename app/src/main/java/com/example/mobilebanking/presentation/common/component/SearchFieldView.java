package com.example.mobilebanking.presentation.common.component;

import android.content.Context;
import android.content.res.TypedArray;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.R;
import com.example.mobilebanking.databinding.ViewSearchFieldBinding;

/** Ô tìm kiếm: icon kính lúp và ô nhập trong khung bo góc 48dp (Figma: Chọn người nhận, Chọn ngân hàng). */
public class SearchFieldView extends LinearLayout {

    public interface OnQueryChangedListener {
        void onQueryChanged(@NonNull String query);
    }

    private final ViewSearchFieldBinding binding;
    private OnQueryChangedListener listener;

    public SearchFieldView(@NonNull Context context) {
        this(context, null);
    }

    public SearchFieldView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public SearchFieldView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int padding = getResources().getDimensionPixelSize(R.dimen.mav_space_md);
        setPadding(padding, 0, padding, 0);
        setMinimumHeight(getResources().getDimensionPixelSize(R.dimen.mav_size_search));
        setBackgroundResource(R.drawable.bg_search_field);
        binding = ViewSearchFieldBinding.inflate(LayoutInflater.from(context), this);

        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.MavSearchFieldView, defStyleAttr, 0);
            try {
                binding.etSearch.setHint(a.getString(R.styleable.MavSearchFieldView_mavSearchHint));
            } finally {
                a.recycle();
            }
        }
        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (listener != null) {
                    listener.onQueryChanged(s.toString());
                }
            }
        });
    }

    public void setOnQueryChangedListener(@Nullable OnQueryChangedListener listener) {
        this.listener = listener;
    }

    @NonNull
    public String getQuery() {
        Editable text = binding.etSearch.getText();
        return text == null ? "" : text.toString();
    }

    public void setHint(@Nullable CharSequence hint) {
        binding.etSearch.setHint(hint);
    }
}
