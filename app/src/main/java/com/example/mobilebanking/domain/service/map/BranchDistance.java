package com.example.mobilebanking.domain.service.map;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.branch.Branch;

/**
 * Một chi nhánh kèm khoảng cách (mét) từ vị trí người dùng: mặc định là đường chim bay; {@link #isWalking()} là true khi
 * số mét là độ dài đường đi bộ thật (Google Routes).
 */
public final class BranchDistance {

    private final Branch branch;
    private final double meters;
    private final boolean walking;

    public BranchDistance(@NonNull Branch branch, double meters) {
        this(branch, meters, false);
    }

    public BranchDistance(@NonNull Branch branch, double meters, boolean walking) {
        this.branch = branch;
        this.meters = meters;
        this.walking = walking;
    }

    /** true nếu {@link #getMeters()} là độ dài đường đi bộ, false nếu là đường chim bay. */
    public boolean isWalking() {
        return walking;
    }

    @NonNull
    public Branch getBranch() {
        return branch;
    }

    public double getMeters() {
        return meters;
    }
}
