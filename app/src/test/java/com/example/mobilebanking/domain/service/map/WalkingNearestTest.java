package com.example.mobilebanking.domain.service.map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.data.MockBranchRepository;
import com.example.mobilebanking.data.map.FallbackRoutingService;
import com.example.mobilebanking.data.map.GoogleRoutesService;
import com.example.mobilebanking.data.map.StraightLineRoutingService;
import com.example.mobilebanking.domain.model.branch.Branch;
import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.branch.Route;
import com.example.mobilebanking.domain.port.RoutingException;
import com.example.mobilebanking.domain.port.RoutingService;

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
    public void realFallbackServiceWithOfflineGoogleGivesNull() {
        RoutingService offline = new FallbackRoutingService(
                new GoogleRoutesService("key", null, null, (url, headers, json) -> {
                    throw new java.io.IOException("offline");
                }), new StraightLineRoutingService());
        assertNull(WalkingNearest.find(sorted, FROM, offline));
    }

    @Test
    public void emptyListGivesNull() {
        assertNull(WalkingNearest.find(Collections.<BranchDistance>emptyList(), FROM, routing()));
    }

    @Test
    public void googleRequestAsksForWalkingRoute() {
        String body = GoogleRoutesService.requestBody(FROM, new LatLng(10.7355, 106.7025));
        assertTrue(body.contains("\"travelMode\":\"WALK\""));
        assertTrue(body.contains("\"latitude\":10.732900,\"longitude\":106.699700"));
        assertTrue(body.contains("\"latitude\":10.735500,\"longitude\":106.702500"));
    }
}
