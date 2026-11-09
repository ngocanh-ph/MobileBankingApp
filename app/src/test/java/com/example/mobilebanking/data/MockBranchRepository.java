package com.example.mobilebanking.data;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.branch.Branch;
import com.example.mobilebanking.domain.repository.BranchRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Chi nhánh mock quanh TP.HCM, có một chi nhánh và một ATM gần Đại học Tôn Đức Thắng (khớp Figma: CN Quận 7,
 * CN Tân Phú, ATM Crescent Mall). Mọi điểm dùng chung số tổng đài 1900 6868 (không dùng số thật của ai).
 */
public class MockBranchRepository implements BranchRepository {

    public static final String HOTLINE = "19006868";

    private static final List<Branch> BRANCHES;

    static {
        List<Branch> list = new ArrayList<>();
        list.add(new Branch("br-q7", Branch.Type.BRANCH, "MAV Bank · CN Quận 7",
                "123 Nguyễn Thị Thập, P. Tân Phong, Q.7", 10.7355, 106.7025, "08:00-17:00", HOTLINE));
        list.add(new Branch("br-tanphu", Branch.Type.BRANCH, "MAV Bank · CN Tân Phú",
                "56 Lũy Bán Bích, P. Tân Thành, Q. Tân Phú", 10.7889, 106.6370, "08:00-17:00", HOTLINE));
        list.add(new Branch("br-q1", Branch.Type.BRANCH, "MAV Bank · CN Quận 1",
                "45 Lê Lợi, P. Bến Nghé, Q.1", 10.7731, 106.7000, "08:00-17:00", HOTLINE));
        list.add(new Branch("br-binhthanh", Branch.Type.BRANCH, "MAV Bank · CN Bình Thạnh",
                "200 Xô Viết Nghệ Tĩnh, P.21, Q. Bình Thạnh", 10.7992, 106.7122, "08:00-17:00", HOTLINE));
        list.add(new Branch("br-thuduc", Branch.Type.BRANCH, "MAV Bank · CN Thủ Đức",
                "1 Võ Văn Ngân, P. Linh Chiểu, TP. Thủ Đức", 10.8494, 106.7537, "08:00-17:00", HOTLINE));
        list.add(new Branch("br-happyvalley", Branch.Type.BRANCH, "MAV Bank · CN Happy Valley",
                "Chung cư Happy Valley, đường Nguyễn Văn Linh, P. Tân Hưng, TP.HCM", 10.7285, 106.7095, "08:00-17:00",
                HOTLINE));
        list.add(new Branch("atm-crescent", Branch.Type.ATM, "ATM MAV · Crescent Mall",
                "101 Tôn Dật Tiên, P. Tân Phú, Q.7", 10.7290, 106.7188, "00:00-24:00", HOTLINE));
        BRANCHES = Collections.unmodifiableList(list);
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Branch>>> getBranches() {
        return MockAsync.run(() -> Resource.success(BRANCHES));
    }

    @NonNull
    @Override
    public List<Branch> getBranchesNow() {
        return BRANCHES;
    }
}
