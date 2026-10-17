package com.example.mobilebanking.data;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.map.OrsRouteParser;
import com.example.mobilebanking.domain.map.Route;
import com.example.mobilebanking.domain.map.RoutingException;
import com.example.mobilebanking.domain.map.RoutingService;
import com.example.mobilebanking.domain.model.LatLng;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Chỉ đường đi bộ qua OpenRouteService (gói miễn phí, cần key trong local.properties). Key gửi qua header
 * Authorization, không nằm trong URL. Chỉ gửi hai tọa độ; không có dữ liệu người dùng nào khác.
 */
public class OrsRoutingService implements RoutingService {

    static final String ENDPOINT = "https://api.openrouteservice.org/v2/directions/foot-walking/geojson";
    private static final int TIMEOUT_MS = 8000;

    /** Lớp mạng tách riêng để test không cần internet. */
    public interface Transport {
        /** POST JSON, trả về mã HTTP và nội dung. */
        @NonNull
        Response post(@NonNull String url, @NonNull String apiKey, @NonNull String jsonBody) throws IOException;
    }

    public static final class Response {
        final int code;
        final String body;

        public Response(int code, @NonNull String body) {
            this.code = code;
            this.body = body;
        }
    }

    private final String apiKey;
    private final Transport transport;

    public OrsRoutingService(@NonNull String apiKey) {
        this(apiKey, new HttpTransport());
    }

    public OrsRoutingService(@NonNull String apiKey, @NonNull Transport transport) {
        this.apiKey = apiKey.trim();
        this.transport = transport;
    }

    @NonNull
    @Override
    public Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException {
        if (apiKey.isEmpty()) {
            throw new RoutingException(RoutingException.Reason.NOT_CONFIGURED, "Chưa cấu hình ORS_API_KEY");
        }
        String body = String.format(Locale.ROOT,
                "{\"coordinates\":[[%.6f,%.6f],[%.6f,%.6f]],\"language\":\"vi\",\"instructions\":true}",
                from.getLongitude(), from.getLatitude(), to.getLongitude(), to.getLatitude());
        Response response;
        try {
            response = transport.post(ENDPOINT, apiKey, body);
        } catch (IOException e) {
            throw new RoutingException(RoutingException.Reason.NETWORK, "Không kết nối được dịch vụ chỉ đường", e);
        }
        if (response.code < 200 || response.code >= 300) {
            throw new RoutingException(RoutingException.Reason.SERVICE_ERROR,
                    "Dịch vụ chỉ đường trả mã " + response.code);
        }
        return OrsRouteParser.parse(response.body);
    }

    /** Cài đặt thật bằng HttpURLConnection. */
    static final class HttpTransport implements Transport {
        @NonNull
        @Override
        public Response post(@NonNull String url, @NonNull String apiKey, @NonNull String jsonBody)
                throws IOException {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            try {
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(TIMEOUT_MS);
                connection.setReadTimeout(TIMEOUT_MS);
                connection.setDoOutput(true);
                connection.setRequestProperty("Authorization", apiKey);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/geo+json, application/json");
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                }
                int code = connection.getResponseCode();
                InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
                return new Response(code, stream == null ? "" : read(stream));
            } finally {
                connection.disconnect();
            }
        }

        private static String read(@NonNull InputStream in) throws IOException {
            try (InputStream stream = in) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int n;
                while ((n = stream.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                }
                return out.toString("UTF-8");
            }
        }
    }
}
