package com.example.mobilebanking.domain.rules.service;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RouteFormatTest {

    @Test
    public void distance_underOneKilometreUsesMetres() {
        assertEquals("450 m", RouteFormat.distance(450));
        assertEquals("450 m", RouteFormat.distance(447));
        assertEquals("10 m", RouteFormat.distance(2));
    }

    @Test
    public void distance_overOneKilometreUsesVietnameseDecimalComma() {
        assertEquals("1,2 km", RouteFormat.distance(1_230));
        assertEquals("1,8 km", RouteFormat.distance(1_800));
        assertEquals("3 km", RouteFormat.distance(3_020));
        assertEquals("1 km", RouteFormat.distance(996));
    }

    @Test
    public void duration_roundsUpToWholeMinutes() {
        assertEquals("1 phút", RouteFormat.duration(5));
        assertEquals("6 phút", RouteFormat.duration(321));
        assertEquals("1 giờ", RouteFormat.duration(3_600));
        assertEquals("1 giờ 5 phút", RouteFormat.duration(3_900));
    }
}
