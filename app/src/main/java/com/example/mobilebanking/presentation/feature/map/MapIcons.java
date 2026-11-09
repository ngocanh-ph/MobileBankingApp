package com.example.mobilebanking.presentation.feature.map;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import com.example.mobilebanking.domain.model.branch.LatLng;
import com.google.android.gms.maps.model.BitmapDescriptor;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;

/** Tiện ích dùng chung cho màn bản đồ và chỉ đường (Google Maps SDK). */
final class MapIcons {

    private MapIcons() {
    }

    /** Vẽ vector drawable thành biểu tượng marker, rộng {@code sizePx} (giữ tỉ lệ). */
    @NonNull
    static BitmapDescriptor fromVector(@NonNull Context context, @DrawableRes int drawableRes, int sizePx) {
        Drawable drawable = ContextCompat.getDrawable(context, drawableRes);
        if (drawable == null) {
            return BitmapDescriptorFactory.defaultMarker();
        }
        Bitmap bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, sizePx, sizePx);
        drawable.draw(canvas);
        return BitmapDescriptorFactory.fromBitmap(bitmap);
    }

    @NonNull
    static com.google.android.gms.maps.model.LatLng toMaps(@NonNull LatLng point) {
        return new com.google.android.gms.maps.model.LatLng(point.getLatitude(), point.getLongitude());
    }
}
