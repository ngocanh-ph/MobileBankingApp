package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.map.GoogleRoutesParser;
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
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Chỉ đường đi bộ qua Google Routes API (computeRoutes). Key nằm trong header X-Goog-Api-Key, không nằm trong URL. Nếu key
 * giới hạn theo ứng dụng Android thì gửi thêm package và SHA-1 chứng chỉ ký (X-Android-Package, X-Android-Cert). Chỉ gửi
 * hai tọa độ; không có dữ liệu người dùng nào khác.
 */
public class GoogleRoutesService implements RoutingService {

    static final String ENDPOINT = "https://routes.googleapis.com/directions/v2:computeRoutes";
    /** Chỉ xin đúng các trường cần dùng để giảm chi phí và dung lượng phản hồi. */
    static final String FIELD_MASK = "routes.duration,routes.distanceMeters,routes.polyline.encodedPolyline,"
            + "routes.legs.steps.distanceMeters,routes.legs.steps.navigationInstruction";
    private static final int TIMEOUT_MS = 8000;

    /** Lớp mạng tách riêng để test không cần internet. */
    public interface Transport {
        /** POST JSON với các header cho trước, trả về mã HTTP và nội dung. */
        @NonNull
        Response post(@NonNull String url, @NonNull Map<String, String> headers, @NonNull String jsonBody)
                throws IOException;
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
    private final String androidPackage;
    private final String androidCertSha1;
    private final Transport transport;

    public GoogleRoutesService(@NonNull String apiKey, @Nullable String androidPackage,
                               @Nullable String androidCertSha1) {
        this(apiKey, androidPackage, androidCertSha1, new HttpTransport());
    }

    public GoogleRoutesService(@NonNull String apiKey, @Nullable String androidPackage,
                               @Nullable String androidCertSha1, @NonNull Transport transport) {
        this.apiKey = apiKey.trim();
        this.androidPackage = androidPackage;
        this.androidCertSha1 = androidCertSha1;
        this.transport = transport;
    }

    @NonNull
    @Override
    public Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException {
        if (apiKey.isEmpty()) {
            throw new RoutingException(RoutingException.Reason.NOT_CONFIGURED, "Chưa cấu hình ROUTES_API_KEY");
        }
        Response response;
        try {
            response = transport.post(ENDPOINT, headers(), requestBody(from, to));
        } catch (IOException e) {
            throw new RoutingException(RoutingException.Reason.NETWORK, "Không kết nối được dịch vụ chỉ đường", e);
        }
        if (response.code < 200 || response.code >= 300) {
            throw new RoutingException(RoutingException.Reason.SERVICE_ERROR,
                    "Dịch vụ chỉ đường trả mã " + response.code);
        }
        return GoogleRoutesParser.parse(response.body);
    }

    @NonNull
    Map<String, String> headers() {
        Map<String, String> headers = new LinkedHashMap<>();
        headers.put("Content-Type", "application/json; charset=utf-8");
        headers.put("X-Goog-Api-Key", apiKey);
        headers.put("X-Goog-FieldMask", FIELD_MASK);
        if (androidPackage != null && !androidPackage.isEmpty() && androidCertSha1 != null
                && !androidCertSha1.isEmpty()) {
            headers.put("X-Android-Package", androidPackage);
            headers.put("X-Android-Cert", androidCertSha1);
        }
        return headers;
    }

    /** Thân yêu cầu: đi bộ, tiếng Việt, đơn vị mét. */
    @NonNull
    public static String requestBody(@NonNull LatLng from, @NonNull LatLng to) {
        return String.format(Locale.ROOT,
                "{\"origin\":{\"location\":{\"latLng\":{\"latitude\":%.6f,\"longitude\":%.6f}}},"
                        + "\"destination\":{\"location\":{\"latLng\":{\"latitude\":%.6f,\"longitude\":%.6f}}},"
                        + "\"travelMode\":\"WALK\",\"languageCode\":\"vi\",\"units\":\"METRIC\"}",
                from.getLatitude(), from.getLongitude(), to.getLatitude(), to.getLongitude());
    }

    /** Cài đặt thật bằng HttpURLConnection. */
    static final class HttpTransport implements Transport {
        @NonNull
        @Override
        public Response post(@NonNull String url, @NonNull Map<String, String> headers, @NonNull String jsonBody)
                throws IOException {
            HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
            try {
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(TIMEOUT_MS);
                connection.setReadTimeout(TIMEOUT_MS);
                connection.setDoOutput(true);
                for (Map.Entry<String, String> header : headers.entrySet()) {
                    connection.setRequestProperty(header.getKey(), header.getValue());
                }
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
