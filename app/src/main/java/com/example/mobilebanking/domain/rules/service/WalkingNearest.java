package com.example.mobilebanking.domain.rules.service;

import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

/**
 * Chi nhánh gần nhất theo ĐƯỜNG ĐI BỘ thật (không phải đường chim bay): lấy vài ứng viên gần nhất theo đường chim bay, hỏi
 * dịch vụ chỉ đường độ dài đường đi bộ tới từng nơi rồi chọn nơi ngắn nhất. Đồng bộ và chờ mạng: chỉ gọi ở luồng nền.
 * Bất kỳ lỗi nào, hoặc dịch vụ chỉ trả ước tính đường thẳng, đều trả null để người gọi dùng thứ tự đường chim bay, nên
 * không bao giờ trộn số đo thật với số đo ước tính.
 */
public final class WalkingNearest {

    /** Số ứng viên tối đa hỏi dịch vụ chỉ đường (mỗi ứng viên một lần gọi, gói miễn phí có hạn mức). */
    public static final int CANDIDATES = 3;

    private WalkingNearest() {
    }

    /**
     * @param sortedByStraightLine chi nhánh đã xếp gần nhất trước theo đường chim bay
     * @return chi nhánh có đường đi bộ ngắn nhất kèm độ dài đó ({@link BranchDistance#isWalking()} là true), hoặc null
     */
    @Nullable
    public static BranchDistance find(@NonNull List<BranchDistance> sortedByStraightLine, @NonNull LatLng from,
                                      @NonNull RoutingService routing) {
        BranchDistance best = null;
        int limit = Math.min(CANDIDATES, sortedByStraightLine.size());
        for (int i = 0; i < limit; i++) {
            BranchDistance candidate = sortedByStraightLine.get(i);
            Route route;
            try {
                route = routing.route(from, candidate.getBranch().getLocation());
            } catch (RoutingException | RuntimeException e) {
                return null;
            }
            if (route.isEstimated()) {
                return null;
            }
            if (best == null || route.getDistanceMeters() < best.getMeters()) {
                best = new BranchDistance(candidate.getBranch(), route.getDistanceMeters(), true);
            }
        }
        return best;
    }
}
