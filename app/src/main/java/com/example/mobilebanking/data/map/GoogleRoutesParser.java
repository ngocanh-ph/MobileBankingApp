package com.example.mobilebanking.data.map;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.branch.Route;
import com.example.mobilebanking.domain.port.RoutingException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Đọc phản hồi của Google Routes API (directions/v2:computeRoutes) thành {@link Route}. Đường đi nằm ở
 * {@code routes[0].polyline.encodedPolyline} (mã hóa polyline, độ chính xác 1e-5), thời gian dạng "369s".
 */
public final class GoogleRoutesParser {

    private GoogleRoutesParser() {
    }

    @NonNull
    public static Route parse(@NonNull String json) throws RoutingException {
        try {
            JSONObject root = new JSONObject(json);
            if (root.has("error")) {
                JSONObject error = root.optJSONObject("error");
                throw new RoutingException(RoutingException.Reason.SERVICE_ERROR,
                        error == null ? "Lỗi dịch vụ chỉ đường" : error.optString("message", "Lỗi dịch vụ chỉ đường"));
            }
            JSONArray routes = root.optJSONArray("routes");
            if (routes == null || routes.length() == 0) {
                throw new RoutingException(RoutingException.Reason.BAD_RESPONSE, "Không có đường đi");
            }
            JSONObject route = routes.getJSONObject(0);
            List<LatLng> points = decodePolyline(route.getJSONObject("polyline").getString("encodedPolyline"));
            if (points.size() < 2) {
                throw new RoutingException(RoutingException.Reason.BAD_RESPONSE, "Đường đi quá ngắn");
            }
            double distance = route.getDouble("distanceMeters");
            double duration = parseSeconds(route.getString("duration"));
            List<Route.Step> steps = new ArrayList<>();
            JSONArray legs = route.optJSONArray("legs");
            if (legs != null) {
                for (int l = 0; l < legs.length(); l++) {
                    JSONArray rawSteps = legs.getJSONObject(l).optJSONArray("steps");
                    if (rawSteps == null) {
                        continue;
                    }
                    for (int i = 0; i < rawSteps.length(); i++) {
                        JSONObject step = rawSteps.getJSONObject(i);
                        JSONObject navigation = step.optJSONObject("navigationInstruction");
                        String text = navigation == null ? "" : navigation.optString("instructions", "");
                        if (!text.isEmpty()) {
                            steps.add(new Route.Step(text, step.optDouble("distanceMeters", 0)));
                        }
                    }
                }
            }
            return new Route(points, distance, duration, steps, false);
        } catch (JSONException | NumberFormatException e) {
            throw new RoutingException(RoutingException.Reason.BAD_RESPONSE, "Phản hồi chỉ đường không hợp lệ", e);
        }
    }

    /** "369s" hoặc "368.9s" thành số giây. */
    public static double parseSeconds(@NonNull String duration) {
        String trimmed = duration.trim();
        if (trimmed.endsWith("s")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return Double.parseDouble(trimmed);
    }

    /** Giải mã polyline của Google (thuật toán chuẩn, độ chính xác 5 chữ số thập phân). */
    @NonNull
    public static List<LatLng> decodePolyline(@NonNull String encoded) {
        List<LatLng> points = new ArrayList<>();
        int index = 0;
        int lat = 0;
        int lng = 0;
        while (index < encoded.length()) {
            int shift = 0;
            int result = 0;
            int b;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20 && index < encoded.length());
            lat += (result & 1) != 0 ? ~(result >> 1) : (result >> 1);
            shift = 0;
            result = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20 && index < encoded.length());
            lng += (result & 1) != 0 ? ~(result >> 1) : (result >> 1);
            points.add(new LatLng(lat * 1e-5, lng * 1e-5));
        }
        return points;
    }
}
