package com.example.mobilebanking.domain.rules.identity;

import com.example.mobilebanking.domain.model.identity.LivenessAction;
import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Chọn ngẫu nhiên {@link #CHALLENGE_COUNT} thử thách liveness KHÁC NHAU cho một lần xác thực. Thuần Java. */
public final class LivenessPlan {

    public static final int CHALLENGE_COUNT = 2;

    private LivenessPlan() {
    }

    @NonNull
    public static List<LivenessAction> pick(@NonNull Random random) {
        List<LivenessAction> all = new ArrayList<>(java.util.Arrays.asList(LivenessAction.values()));
        Collections.shuffle(all, random);
        return Collections.unmodifiableList(new ArrayList<>(all.subList(0, CHALLENGE_COUNT)));
    }
}
