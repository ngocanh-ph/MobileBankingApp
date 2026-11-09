package com.example.mobilebanking.presentation.common.util;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import com.example.mobilebanking.R;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicatorSpec;
import com.google.android.material.progressindicator.IndeterminateDrawable;

/** Trạng thái loading cho MaterialButton: đổi chữ, hiện vòng tiến trình nhỏ và chặn bấm lặp. */
public final class ButtonLoading {

    private ButtonLoading() {
    }

    public static void set(@NonNull MaterialButton button, boolean loading,
                           @StringRes int normalText, @StringRes int loadingText) {
        button.setText(loading ? loadingText : normalText);
        button.setClickable(!loading);
        if (loading) {
            Context context = button.getContext();
            CircularProgressIndicatorSpec spec = new CircularProgressIndicatorSpec(
                    context, null, 0, R.style.MAV_ProgressIndicator_OnBrand);
            IndeterminateDrawable<CircularProgressIndicatorSpec> drawable =
                    IndeterminateDrawable.createCircularDrawable(context, spec);
            button.setIcon(drawable);
        } else {
            button.setIcon(null);
        }
    }
}
