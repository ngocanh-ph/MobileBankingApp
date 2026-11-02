package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.Branch;
import com.example.mobilebanking.domain.model.service.LatLng;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.mobilebanking.testing.MockBranchRepository;

import org.junit.Test;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class BranchFinderTest {

    /** Gần Đại học Tôn Đức Thắng, quận 7 (vị trí mặc định của màn bản đồ). */
    private static final LatLng TDTU = new LatLng(10.7329, 106.6997);

    @Test
    public void haversine_knownCityPair_hanoiToHoChiMinhCity() {
        LatLng hanoi = new LatLng(21.0285, 105.8542);
        LatLng hcmc = new LatLng(10.8231, 106.6297);
        double km = BranchFinder.distanceMeters(hanoi, hcmc) / 1000.0;
        assertEquals(1138.0, km, 6.0); // đường chim bay Hà Nội - TP.HCM khoảng 1.138 km
    }

    @Test
    public void haversine_oneDegreeOfLatitudeIsAbout111Km() {
        double km = BranchFinder.distanceMeters(new LatLng(10.0, 106.0), new LatLng(11.0, 106.0)) / 1000.0;
        assertEquals(111.19, km, 0.1);
    }

    @Test
    public void haversine_samePointIsZero_andIsSymmetric() {
        LatLng a = new LatLng(10.7329, 106.6997);
        LatLng b = new LatLng(10.7731, 106.7000);
        assertEquals(0.0, BranchFinder.distanceMeters(a, a), 1e-9);
        assertEquals(BranchFinder.distanceMeters(a, b), BranchFinder.distanceMeters(b, a), 1e-6);
    }

    @Test
    public void sortByDistance_nearestFirst() {
        List<Branch> branches = new MockBranchRepository().getBranchesNow();
        List<BranchDistance> sorted = BranchFinder.sortByDistance(branches, TDTU);
        assertEquals(branches.size(), sorted.size());
        for (int i = 1; i < sorted.size(); i++) {
            assertTrue(sorted.get(i - 1).getMeters() <= sorted.get(i).getMeters());
        }
    }

    @Test
    public void nearestFromTdtu_isQuan7Branch_withinAboutHalfAKilometre() {
        BranchDistance nearest = BranchFinder.nearest(new MockBranchRepository().getBranchesNow(), TDTU);
        assertNotNull(nearest);
        assertEquals("br-q7", nearest.getBranch().getId());
        assertEquals(450.0, nearest.getMeters(), 100.0); // Figma: cách 450 m
    }

    @Test
    public void nearestFromThuDuc_isThuDucBranch() {
        BranchDistance nearest = BranchFinder.nearest(new MockBranchRepository().getBranchesNow(),
                new LatLng(10.8490, 106.7530));
        assertNotNull(nearest);
        assertEquals("br-thuduc", nearest.getBranch().getId());
    }

    @Test
    public void nearest_emptyList_isNull() {
        assertNull(BranchFinder.nearest(new ArrayList<Branch>(), TDTU));
    }

    @Test
    public void mockBranches_haveSixPointsAroundHoChiMinhCity_andHotline() {
        List<Branch> branches = new MockBranchRepository().getBranchesNow();
        assertEquals(6, branches.size());
        for (Branch branch : branches) {
            assertTrue(branch.getLatitude() > 10.6 && branch.getLatitude() < 11.0);
            assertTrue(branch.getLongitude() > 106.5 && branch.getLongitude() < 107.0);
            assertEquals("19006868", branch.getPhone());
        }
    }

    @Test
    public void openingHours_branchAndAtm() {
        List<Branch> branches = new MockBranchRepository().getBranchesNow();
        Branch branch = branches.get(0);
        Branch atm = branches.get(branches.size() - 1);
        assertTrue(atm.isAtm());
        assertTrue(branch.isOpenAt(LocalTime.of(8, 0)));
        assertTrue(branch.isOpenAt(LocalTime.of(16, 59)));
        assertFalse(branch.isOpenAt(LocalTime.of(17, 0)));
        assertFalse(branch.isOpenAt(LocalTime.of(7, 59)));
        assertTrue(atm.isOpenAt(LocalTime.of(2, 0)));
        assertTrue(atm.isOpenAt(LocalTime.of(23, 59)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void branch_rejectsMalformedOpenHours() {
        new Branch("x", Branch.Type.BRANCH, "X", "addr", 10, 106, "08:00", "19006868");
    }
}
