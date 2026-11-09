package com.example.mobilebanking.data.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.branch.Route;
import com.example.mobilebanking.domain.port.RoutingException;
import com.example.mobilebanking.domain.port.RoutingService;
import com.example.mobilebanking.domain.service.map.BranchFinder;

import org.junit.Test;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class RoutingTest {

    private static final LatLng FROM = new LatLng(10.73201, 106.69847);
    private static final LatLng TO = new LatLng(10.7285, 106.7095);

    /** Polyline mẫu trong tài liệu của Google: (38.5, -120.2), (40.7, -120.95), (43.252, -126.453). */
    static final String POLYLINE = "_p~iF~ps|U_ulLnnqC_mqNvxq`@";

    /** Phản hồi rút gọn theo định dạng thật của Routes API computeRoutes (đi bộ, tiếng Việt). */
    static final String SAMPLE = "{\"routes\":[{\"distanceMeters\":512,\"duration\":\"369s\","
            + "\"polyline\":{\"encodedPolyline\":\"" + POLYLINE + "\"},"
            + "\"legs\":[{\"steps\":["
            + "{\"distanceMeters\":300,\"navigationInstruction\":{\"maneuver\":\"STRAIGHT\","
            + "\"instructions\":\"Đi thẳng trên Nguyễn Hữu Thọ\"}},"
            + "{\"distanceMeters\":212,\"navigationInstruction\":{\"maneuver\":\"TURN_RIGHT\","
            + "\"instructions\":\"Rẽ phải vào Nguyễn Văn Linh\"}},"
            + "{\"distanceMeters\":0}]}]}]}";

    private static GoogleRoutesService.Transport reply(int code, String body) {
        return (url, headers, json) -> new GoogleRoutesService.Response(code, body);
    }

    private static GoogleRoutesService.Transport offline() {
        return (url, headers, json) -> {
            throw new IOException("không có mạng");
        };
    }

    private static GoogleRoutesService service(String key, GoogleRoutesService.Transport transport) {
        return new GoogleRoutesService(key, null, null, transport);
    }

    // ---- Parser ----

    @Test
    public void polyline_decodesGoogleSample() {
        List<LatLng> points = GoogleRoutesParser.decodePolyline(POLYLINE);
        assertEquals(3, points.size());
        assertEquals(38.5, points.get(0).getLatitude(), 1e-9);
        assertEquals(-120.2, points.get(0).getLongitude(), 1e-9);
        assertEquals(40.7, points.get(1).getLatitude(), 1e-9);
        assertEquals(-120.95, points.get(1).getLongitude(), 1e-9);
        assertEquals(43.252, points.get(2).getLatitude(), 1e-9);
        assertEquals(-126.453, points.get(2).getLongitude(), 1e-9);
    }

    @Test
    public void parser_readsPointsSummaryAndSteps() throws Exception {
        Route route = GoogleRoutesParser.parse(SAMPLE);
        assertFalse(route.isEstimated());
        assertEquals(512.0, route.getDistanceMeters(), 1e-9);
        assertEquals(369.0, route.getDurationSeconds(), 1e-9);
        assertEquals(3, route.getPoints().size());
        // Bước không có chỉ dẫn (điểm đến) bị bỏ qua
        assertEquals(2, route.getSteps().size());
        assertEquals("Rẽ phải vào Nguyễn Văn Linh", route.getSteps().get(1).getInstruction());
        assertEquals(212.0, route.getSteps().get(1).getMeters(), 1e-9);
    }

    @Test
    public void parser_durationWithFraction() {
        assertEquals(368.9, GoogleRoutesParser.parseSeconds("368.9s"), 1e-9);
        assertEquals(0.0, GoogleRoutesParser.parseSeconds("0s"), 1e-9);
    }

    @Test
    public void parser_errorBody_isServiceError() {
        try {
            GoogleRoutesParser.parse("{\"error\":{\"code\":403,\"message\":\"API key not valid\","
                    + "\"status\":\"PERMISSION_DENIED\"}}");
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.SERVICE_ERROR, e.getReason());
        }
    }

    @Test
    public void parser_garbageOrEmpty_isBadResponse() {
        String[] bad = {"không phải json", "{}", "{\"routes\":[]}",
                "{\"routes\":[{\"distanceMeters\":1,\"duration\":\"1s\","
                        + "\"polyline\":{\"encodedPolyline\":\"_p~iF~ps|U\"}}]}",
                "{\"routes\":[{\"distanceMeters\":1,\"duration\":\"abc\","
                        + "\"polyline\":{\"encodedPolyline\":\"" + POLYLINE + "\"}}]}"};
        for (String body : bad) {
            try {
                GoogleRoutesParser.parse(body);
                fail("phải lỗi với: " + body);
            } catch (RoutingException e) {
                assertEquals(RoutingException.Reason.BAD_RESPONSE, e.getReason());
            }
        }
    }

    // ---- GoogleRoutesService ----

    @Test
    public void google_success_returnsParsedRoute() throws Exception {
        Route route = service("key", reply(200, SAMPLE)).route(FROM, TO);
        assertFalse(route.isEstimated());
        assertEquals(2, route.getSteps().size());
    }

    @Test
    public void google_sendsKeyInHeaderNotUrl_walkMode_andLatLngOrder() throws Exception {
        final String[] seenUrl = new String[1];
        final String[] seenBody = new String[1];
        final Map<?, ?>[] seenHeaders = new Map<?, ?>[1];
        GoogleRoutesService.Transport spy = (url, headers, json) -> {
            seenUrl[0] = url;
            seenHeaders[0] = headers;
            seenBody[0] = json;
            return new GoogleRoutesService.Response(200, SAMPLE);
        };
        new GoogleRoutesService("  secret-key  ", "com.example.mobilebanking", "AABBCC", spy).route(FROM, TO);
        assertFalse(seenUrl[0].contains("secret-key"));
        assertEquals("secret-key", seenHeaders[0].get("X-Goog-Api-Key"));
        assertEquals("com.example.mobilebanking", seenHeaders[0].get("X-Android-Package"));
        assertEquals("AABBCC", seenHeaders[0].get("X-Android-Cert"));
        assertTrue(String.valueOf(seenHeaders[0].get("X-Goog-FieldMask")).contains("routes.polyline.encodedPolyline"));
        assertTrue(seenBody[0].contains("\"travelMode\":\"WALK\""));
        assertTrue(seenBody[0].contains("\"latitude\":10.732010,\"longitude\":106.698470"));
        assertTrue(seenBody[0].contains("\"latitude\":10.728500,\"longitude\":106.709500"));
    }

    @Test
    public void google_withoutAppIdentity_omitsAndroidHeaders() throws Exception {
        final Map<?, ?>[] seen = new Map<?, ?>[1];
        GoogleRoutesService.Transport spy = (url, headers, json) -> {
            seen[0] = headers;
            return new GoogleRoutesService.Response(200, SAMPLE);
        };
        service("key", spy).route(FROM, TO);
        assertNull(seen[0].get("X-Android-Package"));
        assertNull(seen[0].get("X-Android-Cert"));
    }

    @Test
    public void google_blankKey_isNotConfigured_andNeverCallsNetwork() {
        GoogleRoutesService.Transport mustNotRun = (url, headers, json) -> {
            throw new AssertionError("không được gọi mạng khi thiếu key");
        };
        try {
            service("   ", mustNotRun).route(FROM, TO);
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.NOT_CONFIGURED, e.getReason());
        }
    }

    @Test
    public void google_offlineAndHttpErrors_mapToReasons() {
        try {
            service("key", offline()).route(FROM, TO);
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.NETWORK, e.getReason());
        }
        for (int code : new int[]{400, 401, 403, 429, 500}) {
            try {
                service("key", reply(code, "{}")).route(FROM, TO);
                fail();
            } catch (RoutingException e) {
                assertEquals(RoutingException.Reason.SERVICE_ERROR, e.getReason());
            }
        }
    }

    // ---- Đường thẳng dự phòng ----

    @Test
    public void straightLine_distanceTimes1point3_walkingAt5KmPerHour() {
        Route route = new StraightLineRoutingService().route(FROM, TO);
        double crow = BranchFinder.distanceMeters(FROM, TO);
        assertTrue(route.isEstimated());
        assertEquals(crow * 1.3, route.getDistanceMeters(), 1e-6);
        assertEquals(route.getDistanceMeters() / (5000.0 / 3600.0), route.getDurationSeconds(), 1e-6);
        assertEquals(2, route.getPoints().size());
        assertTrue(route.getSteps().isEmpty());
    }

    @Test
    public void straightLine_oneKilometreTakesAboutTwelveMinutes() {
        // 1 km đường thật = 12 phút ở 5 km/h; đường chim bay ~769 m x 1,3 = 1 km
        LatLng a = new LatLng(10.0, 106.0);
        LatLng b = new LatLng(10.0 + 769.2 / 111_195.0, 106.0);
        Route route = new StraightLineRoutingService().route(a, b);
        assertEquals(1000.0, route.getDistanceMeters(), 2.0);
        assertEquals(720.0, route.getDurationSeconds(), 2.0);
    }

    // ---- Fallback ----

    @Test
    public void fallback_usesPrimaryWhenItWorks() throws Exception {
        RoutingService routing = new FallbackRoutingService(
                service("key", reply(200, SAMPLE)), new StraightLineRoutingService());
        assertFalse(routing.route(FROM, TO).isEstimated());
    }

    @Test
    public void fallback_noKey_offline_httpError_orBadBody_allFallBackToEstimate() throws Exception {
        GoogleRoutesService[] failing = {
                service("", offline()),
                service("key", offline()),
                service("key", reply(429, "{}")),
                service("key", reply(200, "rác"))};
        for (GoogleRoutesService primary : failing) {
            Route route = new FallbackRoutingService(primary, new StraightLineRoutingService()).route(FROM, TO);
            assertTrue(route.isEstimated());
            assertTrue(route.getDistanceMeters() > 0);
        }
    }
}
