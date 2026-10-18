package com.example.mobilebanking.feature.map;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.data.UserLocationHolder;
import com.example.mobilebanking.domain.map.BranchDistance;
import com.example.mobilebanking.domain.map.BranchFinder;
import com.example.mobilebanking.domain.map.MapDefaults;
import com.example.mobilebanking.domain.model.Branch;
import com.example.mobilebanking.domain.model.LatLng;
import com.example.mobilebanking.domain.repository.BranchRepository;
import com.example.mobilebanking.domain.rules.TextNormalizer;

import java.time.Clock;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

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

    private LatLng userLocation;
    private String query = "";
    private boolean showBranch = true;
    private boolean showAtm = true;
    private boolean openOnly;
    private String selectedId;

    public BranchMapViewModel(@NonNull BranchRepository repository, @NonNull UserLocationHolder holder,
                              @NonNull Clock clock) {
        this.repository = repository;
        this.holder = holder;
        this.clock = clock.withZone(VIETNAM);
        this.userLocation = holder.get();
        branches = repository.getBranches();
        state.addSource(branches, resource -> recompute());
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
        for (BranchDistance candidate : sorted) {
            if (candidate.getBranch().getId().equals(selectedId)) {
                selected = candidate;
                break;
            }
        }
        state.setValue(new State(sorted, selected, origin, usingDefault, now));
    }
}
