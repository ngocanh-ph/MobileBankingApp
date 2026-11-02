package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import androidx.annotation.NonNull;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Đọc GeoJSON của OpenRouteService (/v2/directions/foot-walking/geojson) thành {@link Route}. */
public final class OrsRouteParser {

    private OrsRouteParser() {
    }

    @NonNull
    public static Route parse(@NonNull String json) throws RoutingException {
        try {
            JSONObject root = new JSONObject(json);
            if (root.has("error")) {
                throw new RoutingException(RoutingException.Reason.SERVICE_ERROR, errorMessage(root.get("error")));
            }
            JSONArray features = root.getJSONArray("features");
            if (features.length() == 0) {
                throw new RoutingException(RoutingException.Reason.BAD_RESPONSE, "Không có đường đi");
            }
            JSONObject feature = features.getJSONObject(0);
            JSONArray coordinates = feature.getJSONObject("geometry").getJSONArray("coordinates");
            List<LatLng> points = new ArrayList<>(coordinates.length());
            for (int i = 0; i < coordinates.length(); i++) {
                JSONArray pair = coordinates.getJSONArray(i);
                // GeoJSON là [kinh độ, vĩ độ]
                points.add(new LatLng(pair.getDouble(1), pair.getDouble(0)));
            }
            if (points.size() < 2) {
                throw new RoutingException(RoutingException.Reason.BAD_RESPONSE, "Đường đi quá ngắn");
            }
            JSONObject properties = feature.getJSONObject("properties");
            JSONObject summary = properties.getJSONObject("summary");
            List<Route.Step> steps = new ArrayList<>();
            JSONArray segments = properties.optJSONArray("segments");
            if (segments != null) {
                for (int s = 0; s < segments.length(); s++) {
                    JSONArray rawSteps = segments.getJSONObject(s).optJSONArray("steps");
                    if (rawSteps == null) {
                        continue;
                    }
                    for (int i = 0; i < rawSteps.length(); i++) {
                        JSONObject step = rawSteps.getJSONObject(i);
                        steps.add(new Route.Step(step.optString("instruction", ""), step.optDouble("distance", 0)));
                    }
                }
            }
            return new Route(points, summary.getDouble("distance"), summary.getDouble("duration"), steps, false);
        } catch (JSONException e) {
            throw new RoutingException(RoutingException.Reason.BAD_RESPONSE, "Phản hồi chỉ đường không hợp lệ", e);
        }
    }

    private static String errorMessage(Object error) {
        if (error instanceof JSONObject) {
            return ((JSONObject) error).optString("message", "Lỗi dịch vụ chỉ đường");
        }
        return String.valueOf(error);
    }
}
