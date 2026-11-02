package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.Branch;
import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import com.example.mobilebanking.testing.RoutingTest;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.testing.MockBranchRepository;
import com.example.mobilebanking.data.service.OrsRoutingService;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WalkingNearestTest {

    private static final LatLng FROM = new LatLng(10.7329, 106.6997);

    private final List<BranchDistance> sorted =
            BranchFinder.sortByDistance(new MockBranchRepository().getBranchesNow(), FROM);

    /** Dịch vụ giả: độ dài đường đi bộ cho từng chi nhánh theo id; ghi lại số lần gọi. */
    private static final class FakeRouting implements RoutingService {
        final Map<String, Double> walking = new HashMap<>();
        final List<LatLng> asked = new ArrayList<>();
        boolean estimated;
        boolean failAfterFirst;

        @Override
        public Route route(LatLng from, LatLng to) throws RoutingException {
            if (failAfterFirst && !asked.isEmpty()) {
                throw new RoutingException(RoutingException.Reason.NETWORK, "mất mạng");
            }
            asked.add(to);
            double meters = 5000;
            for (Map.Entry<String, Double> entry : walking.entrySet()) {
                // khớp theo tọa độ chi nhánh
                for (BranchDistance d : sortedStatic) {
                    if (d.getBranch().getId().equals(entry.getKey()) && same(d.getBranch().getLocation(), to)) {
                        meters = entry.getValue();
                    }
                }
            }
            return new Route(Collections.singletonList(to), meters, meters / 1.4, Collections.<Route.Step>emptyList(),
                    estimated);
        }

        List<BranchDistance> sortedStatic = new ArrayList<>();

        private static boolean same(LatLng a, LatLng b) {
            return a.getLatitude() == b.getLatitude() && a.getLongitude() == b.getLongitude();
        }
    }

    private FakeRouting routing() {
        FakeRouting fake = new FakeRouting();
        fake.sortedStatic = sorted;
        return fake;
    }

    @Test
    public void picksTheShortestWalkingRoute_evenIfNotTheStraightLineNearest() {
        FakeRouting routing = routing();
        Branch nearestStraight = sorted.get(0).getBranch();
        Branch second = sorted.get(1).getBranch();
        routing.walking.put(nearestStraight.getId(), 2400.0); // chim bay gần nhất nhưng phải đi vòng
        routing.walking.put(second.getId(), 900.0);
        BranchDistance best = WalkingNearest.find(sorted, FROM, routing);
        assertEquals(second.getId(), best.getBranch().getId());
        assertEquals(900.0, best.getMeters(), 1e-9);
        assertTrue(best.isWalking());
        assertEquals(WalkingNearest.CANDIDATES, routing.asked.size());
    }

    @Test
    public void straightLineNearestWinsWhenItIsAlsoTheShortestWalk() {
        FakeRouting routing = routing();
        routing.walking.put(sorted.get(0).getBranch().getId(), 300.0);
        routing.walking.put(sorted.get(1).getBranch().getId(), 700.0);
        assertEquals(sorted.get(0).getBranch().getId(), WalkingNearest.find(sorted, FROM, routing).getBranch().getId());
    }

    @Test
    public void anyFailureReturnsNullSoCallerKeepsStraightLineOrder() {
        FakeRouting routing = routing();
        routing.failAfterFirst = true;
        assertNull(WalkingNearest.find(sorted, FROM, routing));
    }

    @Test
    public void estimatedRoutesAreNeverMixedWithRealOnes() {
        FakeRouting routing = routing();
        routing.estimated = true;
        assertNull(WalkingNearest.find(sorted, FROM, routing));
    }

    @Test
    public void realFallbackServiceWithOfflineOrsGivesNull() {
        RoutingService offline = new FallbackRoutingService(
                new OrsRoutingService("key", (url, key, json) -> {
                    throw new java.io.IOException("offline");
                }, "https://x.example"), new StraightLineRoutingService());
        assertNull(WalkingNearest.find(sorted, FROM, offline));
    }

    @Test
    public void emptyListGivesNull() {
        assertNull(WalkingNearest.find(Collections.<BranchDistance>emptyList(), FROM, routing()));
    }

    @Test
    public void orsRequestAsksForTheShortestRoute() {
        String body = OrsRoutingService.requestBody(FROM, new LatLng(10.7355, 106.7025), true);
        assertTrue(body.contains("\"preference\":\"shortest\""));
        assertTrue(body.contains("\"coordinates\":[[106.699700,10.732900],[106.702500,10.735500]]"));
        assertFalse(OrsRoutingService.requestBody(FROM, FROM, false).contains("preference"));
    }

    @Test
    public void orsRetriesOnceWithoutPreferenceWhenServerReturns400() throws Exception {
        List<String> bodies = new ArrayList<>();
        OrsRoutingService.Transport transport = (url, key, json) -> {
            bodies.add(json);
            return json.contains("preference")
                    ? new OrsRoutingService.Response(400, "{\"error\":{\"code\":2003}}")
                    : new OrsRoutingService.Response(200, RoutingTest.SAMPLE);
        };
        Route route = new OrsRoutingService("k", transport, "https://x.example").route(FROM, new LatLng(10.7355, 106.7025));
        assertEquals(2, bodies.size());
        assertTrue(bodies.get(0).contains("shortest"));
        assertFalse(bodies.get(1).contains("preference"));
        assertFalse(route.getPoints().isEmpty());
    }
}
