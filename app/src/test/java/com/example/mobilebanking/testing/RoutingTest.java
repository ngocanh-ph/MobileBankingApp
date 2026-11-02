package com.example.mobilebanking.testing;

import com.example.mobilebanking.domain.rules.service.BranchFinder;
import com.example.mobilebanking.domain.rules.service.FallbackRoutingService;
import com.example.mobilebanking.domain.rules.service.OrsRouteParser;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import com.example.mobilebanking.domain.rules.service.StraightLineRoutingService;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.mobilebanking.data.service.OrsRoutingService;
import com.example.mobilebanking.domain.model.service.LatLng;

import org.junit.Test;

import java.io.IOException;

public class RoutingTest {

    private static final LatLng FROM = new LatLng(10.7329, 106.6997);
    private static final LatLng TO = new LatLng(10.7355, 106.7025);

    /** GeoJSON rút gọn theo định dạng thật của OpenRouteService /v2/directions/foot-walking/geojson. */
    public static final String SAMPLE = "{\"type\":\"FeatureCollection\",\"features\":[{\"type\":\"Feature\","
            + "\"properties\":{\"segments\":[{\"distance\":512.3,\"duration\":368.9,\"steps\":["
            + "{\"distance\":300.1,\"duration\":216.1,\"instruction\":\"Đi thẳng trên Nguyễn Hữu Thọ\"},"
            + "{\"distance\":212.2,\"duration\":152.8,\"instruction\":\"Rẽ phải vào Nguyễn Thị Thập\"},"
            + "{\"distance\":0.0,\"duration\":0.0,\"instruction\":\"Đã đến nơi\"}]}],"
            + "\"summary\":{\"distance\":512.3,\"duration\":368.9}},"
            + "\"geometry\":{\"type\":\"LineString\",\"coordinates\":[[106.6997,10.7329],[106.7010,10.7329],"
            + "[106.7025,10.7355]]}}]}";

    private static OrsRoutingService.Transport reply(int code, String body) {
        return (url, key, json) -> new OrsRoutingService.Response(code, body);
    }

    private static OrsRoutingService.Transport offline() {
        return (url, key, json) -> {
            throw new IOException("không có mạng");
        };
    }

    // ---- Parser ----

    @Test
    public void parser_readsPointsSummaryAndStepsFromGeoJson() throws Exception {
        Route route = OrsRouteParser.parse(SAMPLE);
        assertFalse(route.isEstimated());
        assertEquals(512.3, route.getDistanceMeters(), 1e-9);
        assertEquals(368.9, route.getDurationSeconds(), 1e-9);
        assertEquals(3, route.getPoints().size());
        // GeoJSON là [kinh độ, vĩ độ]: phải đảo thành (vĩ độ, kinh độ)
        assertEquals(10.7329, route.getPoints().get(0).getLatitude(), 1e-9);
        assertEquals(106.6997, route.getPoints().get(0).getLongitude(), 1e-9);
        assertEquals(3, route.getSteps().size());
        assertEquals("Rẽ phải vào Nguyễn Thị Thập", route.getSteps().get(1).getInstruction());
        assertEquals(212.2, route.getSteps().get(1).getMeters(), 1e-9);
    }

    @Test
    public void parser_errorBody_isServiceError() {
        try {
            OrsRouteParser.parse("{\"error\":{\"code\":2010,\"message\":\"Could not find routable point\"}}");
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.SERVICE_ERROR, e.getReason());
        }
    }

    @Test
    public void parser_garbageOrEmpty_isBadResponse() {
        String[] bad = {"không phải json", "{}", "{\"features\":[]}",
                "{\"features\":[{\"geometry\":{\"coordinates\":[[106.0,10.0]]},\"properties\":"
                        + "{\"summary\":{\"distance\":1,\"duration\":1}}}]}"};
        for (String body : bad) {
            try {
                OrsRouteParser.parse(body);
                fail("phải lỗi với: " + body);
            } catch (RoutingException e) {
                assertEquals(RoutingException.Reason.BAD_RESPONSE, e.getReason());
            }
        }
    }

    // ---- OrsRoutingService ----

    @Test
    public void ors_newHostFailsThenLegacyHostIsTriedOnce() throws Exception {
        java.util.List<String> urls = new java.util.ArrayList<>();
        OrsRoutingService.Transport t = (url, key, json) -> {
            urls.add(url);
            if (url.startsWith("https://new.example")) {
                throw new java.io.IOException("host không phản hồi");
            }
            return new OrsRoutingService.Response(200, SAMPLE);
        };
        Route route = new OrsRoutingService("k", t, "https://new.example/", "https://old.example").route(FROM, TO);
        assertEquals(2, urls.size());
        assertEquals("https://new.example/v2/directions/foot-walking/geojson", urls.get(0));
        assertEquals("https://old.example/v2/directions/foot-walking/geojson", urls.get(1));
        assertFalse(route.getPoints().isEmpty());
    }

    @Test
    public void ors_404OnNewHostFallsBackToLegacyButOtherErrorsDoNot() throws Exception {
        java.util.List<String> urls = new java.util.ArrayList<>();
        OrsRoutingService.Transport notFound = (url, key, json) -> {
            urls.add(url);
            return new OrsRoutingService.Response(url.startsWith("https://new") ? 404 : 200, SAMPLE);
        };
        new OrsRoutingService("k", notFound, "https://new.example", "https://old.example").route(FROM, TO);
        assertEquals(2, urls.size());

        urls.clear();
        OrsRoutingService.Transport quota = (url, key, json) -> {
            urls.add(url);
            return new OrsRoutingService.Response(429, "{}");
        };
        try {
            new OrsRoutingService("k", quota, "https://new.example", "https://old.example").route(FROM, TO);
            fail();
        } catch (RoutingException e) {
            assertEquals(1, urls.size());
        }
    }

    @Test
    public void ors_bothHostsDownThrowsNetworkSoFallbackTakesOver() {
        java.util.concurrent.atomic.AtomicInteger calls = new java.util.concurrent.atomic.AtomicInteger();
        OrsRoutingService.Transport down = (url, key, json) -> {
            calls.incrementAndGet();
            throw new java.io.IOException("offline");
        };
        try {
            new OrsRoutingService("k", down, "https://new.example", "https://old.example").route(FROM, TO);
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.NETWORK, e.getReason());
            assertEquals(2, calls.get());
        }
    }

    @Test
    public void ors_success_returnsParsedRoute() throws Exception {
        Route route = new OrsRoutingService("key", reply(200, SAMPLE)).route(FROM, TO);
        assertFalse(route.isEstimated());
        assertEquals(3, route.getSteps().size());
    }

    @Test
    public void ors_sendsKeyInHeaderNotUrl_andLonLatOrder() throws Exception {
        final String[] seen = new String[3];
        OrsRoutingService.Transport spy = (url, key, json) -> {
            seen[0] = url;
            seen[1] = key;
            seen[2] = json;
            return new OrsRoutingService.Response(200, SAMPLE);
        };
        new OrsRoutingService("  secret-key  ", spy).route(FROM, TO);
        assertFalse(seen[0].contains("secret-key"));
        assertEquals("secret-key", seen[1]);
        assertTrue(seen[2].contains("[[106.699700,10.732900],[106.702500,10.735500]]"));
    }

    @Test
    public void ors_blankKey_isNotConfigured_andNeverCallsNetwork() {
        OrsRoutingService.Transport mustNotRun = (url, key, json) -> {
            throw new AssertionError("không được gọi mạng khi thiếu key");
        };
        try {
            new OrsRoutingService("   ", mustNotRun).route(FROM, TO);
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.NOT_CONFIGURED, e.getReason());
        }
    }

    @Test
    public void ors_offlineAndHttpErrors_mapToReasons() {
        try {
            new OrsRoutingService("key", offline()).route(FROM, TO);
            fail();
        } catch (RoutingException e) {
            assertEquals(RoutingException.Reason.NETWORK, e.getReason());
        }
        for (int code : new int[]{401, 403, 429, 500}) {
            try {
                new OrsRoutingService("key", reply(code, "{}")).route(FROM, TO);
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
        RoutingService service = new FallbackRoutingService(
                new OrsRoutingService("key", reply(200, SAMPLE)), new StraightLineRoutingService());
        assertFalse(service.route(FROM, TO).isEstimated());
    }

    @Test
    public void fallback_noKey_offline_httpError_orBadBody_allFallBackToEstimate() throws Exception {
        OrsRoutingService[] failing = {
                new OrsRoutingService("", offline()),
                new OrsRoutingService("key", offline()),
                new OrsRoutingService("key", reply(429, "{}")),
                new OrsRoutingService("key", reply(200, "rác"))};
        for (OrsRoutingService primary : failing) {
            Route route = new FallbackRoutingService(primary, new StraightLineRoutingService()).route(FROM, TO);
            assertTrue(route.isEstimated());
            assertTrue(route.getDistanceMeters() > 0);
        }
    }
}
