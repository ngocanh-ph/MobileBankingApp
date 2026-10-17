package com.example.mobilebanking.domain.map;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.LatLng;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Đường đi bộ: các điểm để vẽ, tổng khoảng cách (m), thời gian (giây), các bước chỉ dẫn (có thể rỗng) và cờ ước tính. */
public final class Route {

    /** Một bước chỉ dẫn. */
    public static final class Step {
        private final String instruction;
        private final double meters;

        public Step(@NonNull String instruction, double meters) {
            this.instruction = instruction;
            this.meters = meters;
        }

        @NonNull
        public String getInstruction() {
            return instruction;
        }

        public double getMeters() {
            return meters;
        }
    }

    private final List<LatLng> points;
    private final double distanceMeters;
    private final double durationSeconds;
    private final List<Step> steps;
    private final boolean estimated;

    public Route(@NonNull List<LatLng> points, double distanceMeters, double durationSeconds,
                 @NonNull List<Step> steps, boolean estimated) {
        this.points = Collections.unmodifiableList(new ArrayList<>(points));
        this.distanceMeters = distanceMeters;
        this.durationSeconds = durationSeconds;
        this.steps = Collections.unmodifiableList(new ArrayList<>(steps));
        this.estimated = estimated;
    }

    @NonNull
    public List<LatLng> getPoints() {
        return points;
    }

    public double getDistanceMeters() {
        return distanceMeters;
    }

    public double getDurationSeconds() {
        return durationSeconds;
    }

    @NonNull
    public List<Step> getSteps() {
        return steps;
    }

    /** true khi là ước tính đường thẳng, không phải đường đi thật từ dịch vụ chỉ đường. */
    public boolean isEstimated() {
        return estimated;
    }
}
