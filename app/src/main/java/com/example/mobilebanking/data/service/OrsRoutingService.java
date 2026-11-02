package com.example.mobilebanking.data.service;

import androidx.annotation.NonNull;

import com.example.mobilebanking.BuildConfig;
import com.example.mobilebanking.domain.rules.service.OrsRouteParser;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import com.example.mobilebanking.domain.model.service.LatLng;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Chỉ đường đi bộ qua OpenRouteService (gói miễn phí, cần key trong local.properties). Key gửi qua header
 * Authorization, không nằm trong URL. Chỉ gửi hai tọa độ; không có dữ liệu người dùng nào khác.
 */
public class OrsRoutingService implements RoutingService {

    /** Đường dẫn dịch vụ; phần tên miền lấy từ BuildConfig.ORS_BASE_URL (một chỗ duy nhất, xem app/build.gradle.kts). */
    static final String PATH = "/v2/directions/foot-walking/geojson";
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
    private final List<String> baseUrls;

    public OrsRoutingService(@NonNull String apiKey) {
        this(apiKey, new HttpTransport(), BuildConfig.ORS_BASE_URL, BuildConfig.ORS_LEGACY_BASE_URL);
    }

    public OrsRoutingService(@NonNull String apiKey, @NonNull Transport transport) {
        this(apiKey, transport, BuildConfig.ORS_BASE_URL, BuildConfig.ORS_LEGACY_BASE_URL);
    }

    /** {@code baseUrls}: thử lần lượt (tên miền mới trước, cũ sau); chuỗi rỗng và trùng bị bỏ. */
    public OrsRoutingService(@NonNull String apiKey, @NonNull Transport transport, @NonNull String... baseUrls) {
        this.apiKey = apiKey.trim();
        this.transport = transport;
        List<String> urls = new ArrayList<>();
        for (String base : baseUrls) {
            String trimmed = base.trim().replaceAll("/+$", "");
            if (!trimmed.isEmpty() && !urls.contains(trimmed)) {
                urls.add(trimmed);
            }
        }
        this.baseUrls = urls;
    }

    @NonNull
    @Override
    public Route route(@NonNull LatLng from, @NonNull LatLng to) throws RoutingException {
        if (apiKey.isEmpty()) {
            throw new RoutingException(RoutingException.Reason.NOT_CONFIGURED, "Chưa cấu hình ORS_API_KEY");
        }
        String body = requestBody(from, to, true);
        Response response = null;
        IOException lastError = null;
        for (int i = 0; i < baseUrls.size(); i++) {
            try {
                response = transport.post(baseUrls.get(i) + PATH, apiKey, body);
                if (response.code == 400) {
                    // Máy chủ không nhận preference: thử lại một lần với tuyến mặc định ("recommended")
                    response = transport.post(baseUrls.get(i) + PATH, apiKey, requestBody(from, to, false));
                }
                lastError = null;
                // 404 nghĩa là tên miền này không còn phục vụ đường dẫn: thử tên miền kế tiếp (tối đa một lần thử lại)
                if (response.code != 404) {
                    break;
                }
            } catch (IOException e) {
                lastError = e;
            }
        }
        if (lastError != null) {
            throw new RoutingException(RoutingException.Reason.NETWORK, "Không kết nối được dịch vụ chỉ đường", lastError);
        }
        if (response == null) {
            throw new RoutingException(RoutingException.Reason.NOT_CONFIGURED, "Chưa cấu hình base URL chỉ đường");
        }
        if (response.code < 200 || response.code >= 300) {
            throw new RoutingException(RoutingException.Reason.SERVICE_ERROR,
                    "Dịch vụ chỉ đường trả mã " + response.code);
        }
        return OrsRouteParser.parse(response.body);
    }

    /**
     * Thân yêu cầu ORS. {@code preference: shortest} bảo ORS chọn tuyến NGẮN NHẤT (mặc định là "recommended", có thể vòng
     * để đi đường dễ đi hơn), đúng yêu cầu "đường đi bộ ngắn nhất" tới chi nhánh.
     */
    @NonNull
    public static String requestBody(@NonNull LatLng from, @NonNull LatLng to, boolean shortest) {
        return String.format(Locale.ROOT,
                "{\"coordinates\":[[%.6f,%.6f],[%.6f,%.6f]],\"language\":\"vi\",\"instructions\":true%s}",
                from.getLongitude(), from.getLatitude(), to.getLongitude(), to.getLatitude(),
                shortest ? ",\"preference\":\"shortest\"" : "");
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
