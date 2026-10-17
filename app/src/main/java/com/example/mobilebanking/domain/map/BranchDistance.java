package com.example.mobilebanking.domain.map;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.Branch;

/** Một chi nhánh kèm khoảng cách đường chim bay (mét) từ vị trí người dùng. */
public final class BranchDistance {

    private final Branch branch;
    private final double meters;

    public BranchDistance(@NonNull Branch branch, double meters) {
        this.branch = branch;
        this.meters = meters;
    }

    @NonNull
    public Branch getBranch() {
        return branch;
    }

    public double getMeters() {
        return meters;
    }
}
