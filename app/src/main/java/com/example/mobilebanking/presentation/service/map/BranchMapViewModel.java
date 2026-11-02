package com.example.mobilebanking.presentation.service.map;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.data.service.UserLocationHolder;
import com.example.mobilebanking.domain.rules.service.BranchDistance;
import com.example.mobilebanking.domain.rules.service.BranchFinder;
import com.example.mobilebanking.domain.rules.service.MapDefaults;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import com.example.mobilebanking.domain.rules.service.WalkingNearest;
import com.example.mobilebanking.domain.model.service.Branch;
import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.repository.service.BranchRepository;
import com.example.mobilebanking.domain.rules.identity.TextNormalizer;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Trạng thái màn bản đồ chi nhánh: vị trí người dùng, bộ lọc, danh sách gần nhất trước và điểm đang chọn. */
public class BranchMapViewModel extends ViewModel {

    /** Ảnh chụp những gì màn hình cần vẽ. */
    public static final class State {
        public final List<BranchDistance> results;
        @Nullable
        public final BranchDistance selected;
        public final LatLng origin;
        public final boolean usingDefaultOrigin;
        public final LocalTime now;

        State(@NonNull List<BranchDistance> results, @Nullable BranchDistance selected, @NonNull LatLng origin,
              boolean usingDefaultOrigin, @NonNull LocalTime now) {
            this.results = results;
            this.selected = selected;
            this.origin = origin;
            this.usingDefaultOrigin = usingDefaultOrigin;
            this.now = now;
        }
    }

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private final BranchRepository repository;
    private final UserLocationHolder holder;
    private final Clock clock;
    private final LiveData<Resource<List<Branch>>> branches;
    private final MediatorLiveData<State> state = new MediatorLiveData<>();
    @Nullable
    private final RoutingService routing;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    /** Chi nhánh gần nhất THEO ĐƯỜNG ĐI BỘ cho khóa tìm gần nhất; null khi chưa có hoặc lỗi (dùng đường chim bay). */
    @Nullable
    private String walkingNearestId;
    @Nullable
    private String walkingKey;
    /** {khóa tìm, id chi nhánh gần nhất theo đường đi bộ hoặc rỗng nếu không tìm được}. */
    private final MutableLiveData<String[]> walkingResult = new MutableLiveData<>();

    private LatLng userLocation;
    private String query = "";
    private boolean showBranch = true;
    private boolean showAtm = true;
    private boolean openOnly;
    private String selectedId;

    public BranchMapViewModel(@NonNull BranchRepository repository, @NonNull UserLocationHolder holder,
                              @NonNull Clock clock) {
        this(repository, holder, clock, null);
    }

    /** {@code routing} (nếu có) để chọn chi nhánh gần nhất theo đường đi bộ khi có mạng. */
    public BranchMapViewModel(@NonNull BranchRepository repository, @NonNull UserLocationHolder holder,
                              @NonNull Clock clock, @Nullable RoutingService routing) {
        this.routing = routing;
        this.repository = repository;
        this.holder = holder;
        this.clock = clock.withZone(VIETNAM);
        this.userLocation = holder.get();
        branches = repository.getBranches();
        state.addSource(branches, resource -> recompute());
        state.addSource(walkingResult, result -> {
            // Bỏ kết quả của lần tìm cũ (vị trí hoặc ứng viên đã đổi trong lúc chờ mạng)
            if (result != null && result[0].equals(walkingKey)) {
                walkingNearestId = result[1].isEmpty() ? null : result[1];
                recompute();
            }
        });
    }

    @NonNull
    public LiveData<State> getState() {
        return state;
    }

    /** Vị trí thật của người dùng; trả false nếu quá xa mọi chi nhánh (ngoài vùng phục vụ) và vẫn dùng vị trí mặc định. */
    public boolean setUserLocation(@NonNull LatLng location) {
        BranchDistance nearest = BranchFinder.nearest(repository.getBranchesNow(), location);
        if (nearest == null || nearest.getMeters() > MapDefaults.SERVICE_RADIUS_METERS) {
            return false;
        }
        userLocation = location;
        holder.set(location);
        recompute();
        return true;
    }

    public void setQuery(@NonNull String value) {
        query = TextNormalizer.forSearch(value);
        recompute();
    }

    public void setShowBranch(boolean value) {
        showBranch = value;
        recompute();
    }

    public void setShowAtm(boolean value) {
        showAtm = value;
        recompute();
    }

    public void setOpenOnly(boolean value) {
        openOnly = value;
        recompute();
    }

    public void select(@NonNull String branchId) {
        selectedId = branchId;
        recompute();
    }

    private void recompute() {
        Resource<List<Branch>> resource = branches.getValue();
        if (resource == null || resource.status != Resource.Status.SUCCESS || resource.data == null) {
            return;
        }
        LocalTime now = LocalTime.now(clock);
        // Không bật loại nào thì coi như xem tất cả, tránh danh sách trống khó hiểu
        boolean anyType = showBranch || showAtm;
        List<Branch> filtered = new ArrayList<>();
        for (Branch branch : resource.data) {
            boolean typeOk = !anyType || (branch.isAtm() ? showAtm : showBranch);
            boolean openOk = !openOnly || branch.isOpenAt(now);
            boolean textOk = query.isEmpty()
                    || TextNormalizer.forSearch(branch.getName() + " " + branch.getAddress()).contains(query);
            if (typeOk && openOk && textOk) {
                filtered.add(branch);
            }
        }
        boolean usingDefault = userLocation == null;
        LatLng origin = usingDefault ? MapDefaults.DEFAULT_LOCATION : userLocation;
        List<BranchDistance> sorted = BranchFinder.sortByDistance(filtered, origin);
        BranchDistance selected = sorted.isEmpty() ? null : sorted.get(0);
        // Chưa chọn tay thì ưu tiên chi nhánh gần nhất theo đường đi bộ (nếu đã tìm được), không thì đường chim bay
        String preferred = selectedId != null ? selectedId : walkingNearestId;
        for (BranchDistance candidate : sorted) {
            if (candidate.getBranch().getId().equals(preferred)) {
                selected = candidate;
                break;
            }
        }
        state.setValue(new State(sorted, selected, origin, usingDefault, now));
        if (selectedId == null) {
            resolveWalkingNearest(sorted, origin);
        }
    }

    /**
     * Hỏi ORS độ dài đường đi bộ tới vài chi nhánh gần nhất (chim bay) ở luồng nền, chỉ một lần cho mỗi bộ ứng viên và vị
     * trí, rồi chọn chi nhánh có đường đi ngắn nhất. Lỗi mạng hoặc ước tính thì giữ đường chim bay.
     */
    private void resolveWalkingNearest(@NonNull List<BranchDistance> sorted, @NonNull LatLng origin) {
        if (routing == null || sorted.size() < 2) {
            return;
        }
        StringBuilder key = new StringBuilder(origin.getLatitude() + "," + origin.getLongitude());
        List<BranchDistance> candidates = new ArrayList<>(sorted.subList(0, Math.min(WalkingNearest.CANDIDATES,
                sorted.size())));
        for (BranchDistance candidate : candidates) {
            key.append('|').append(candidate.getBranch().getId());
        }
        String wanted = key.toString();
        if (wanted.equals(walkingKey)) {
            return;
        }
        walkingKey = wanted;
        walkingNearestId = null;
        executor.execute(() -> {
            BranchDistance best = WalkingNearest.find(candidates, origin, routing);
            walkingResult.postValue(new String[]{wanted, best == null ? "" : best.getBranch().getId()});
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
