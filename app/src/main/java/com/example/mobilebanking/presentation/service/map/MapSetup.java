package com.example.mobilebanking.presentation.service.map;

import android.content.Context;
import android.graphics.DashPathEffect;
import android.graphics.Paint;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.mobilebanking.R;
import com.example.mobilebanking.domain.model.service.LatLng;

import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Cấu hình osmdroid dùng chung cho màn bản đồ và màn chỉ đường (OpenStreetMap, không cần key). */
final class MapSetup {

    private static final long TILE_CACHE_MAX_BYTES = 80L * 1024 * 1024;
    private static final long TILE_CACHE_TRIM_BYTES = 60L * 1024 * 1024;

    private MapSetup() {
    }

    /** Gọi trước khi inflate MapView: user agent = package (OSM từ chối user agent mặc định) và thư mục cache tile. */
    static void configure(@NonNull Context context) {
        Context app = context.getApplicationContext();
        IConfigurationProvider config = Configuration.getInstance();
        config.load(app, app.getSharedPreferences("osmdroid", Context.MODE_PRIVATE));
        config.setUserAgentValue(app.getPackageName());
        File base = new File(app.getCacheDir(), "osmdroid");
        File tiles = new File(base, "tiles");
        config.setOsmdroidBasePath(base);
        config.setOsmdroidTileCache(tiles);
        config.setTileFileSystemCacheMaxBytes(TILE_CACHE_MAX_BYTES);
        config.setTileFileSystemCacheTrimBytes(TILE_CACHE_TRIM_BYTES);
    }

    static void init(@NonNull MapView mapView) {
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.setTilesScaledToDpi(true);
        mapView.getZoomController().setVisibility(
                org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER);
    }

    @NonNull
    static GeoPoint toGeo(@NonNull LatLng point) {
        return new GeoPoint(point.getLatitude(), point.getLongitude());
    }

    /** Chạy sau khi MapView đã có kích thước (zoomToBoundingBox cần kích thước thật). */
    static void runWhenLaidOut(@NonNull MapView mapView, @NonNull Runnable action) {
        if (mapView.isLayoutOccurred()) {
            action.run();
        } else {
            mapView.addOnFirstLayoutListener((v, l, t, r, b) -> action.run());
        }
    }

    @NonNull
    static Marker marker(@NonNull MapView mapView, @NonNull LatLng position, int iconRes, float anchorY,
                         @Nullable String description) {
        Marker marker = new Marker(mapView);
        marker.setPosition(toGeo(position));
        marker.setIcon(ContextCompat.getDrawable(mapView.getContext(), iconRes));
        marker.setAnchor(Marker.ANCHOR_CENTER, anchorY);
        marker.setInfoWindow(null);
        if (description != null) {
            marker.setTitle(description);
        }
        return marker;
    }

    /** Đường đi bộ nét chấm tròn màu thương hiệu (Figma: Chỉ đường đi bộ). */
    @NonNull
    static Polyline dottedLine(@NonNull Context context, @NonNull List<LatLng> points) {
        List<GeoPoint> geo = new ArrayList<>(points.size());
        for (LatLng point : points) {
            geo.add(toGeo(point));
        }
        Polyline line = new Polyline();
        line.setPoints(geo);
        float width = context.getResources().getDimension(R.dimen.mav_stroke_route);
        Paint paint = line.getOutlinePaint();
        paint.setColor(ContextCompat.getColor(context, R.color.mav_bg_brand));
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setPathEffect(new DashPathEffect(new float[]{0.1f, width * 1.8f}, 0));
        return line;
    }
}
