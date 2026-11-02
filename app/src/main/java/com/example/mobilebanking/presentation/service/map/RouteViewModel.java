package com.example.mobilebanking.presentation.service.map;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.model.service.RoutingException;
import com.example.mobilebanking.domain.repository.service.RoutingService;
import com.example.mobilebanking.domain.model.service.Branch;
import com.example.mobilebanking.domain.model.service.LatLng;
import com.example.mobilebanking.domain.repository.service.BranchRepository;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tìm đường đi bộ tới một chi nhánh ở luồng nền (mạng không được chạy trên main thread). */
public class RouteViewModel extends ViewModel {

    /** Chi nhánh đích cùng đường đi (có thể là ước tính). */
    public static final class Result {
        public final Branch branch;
        public final LatLng from;
        public final Route route;

        Result(@NonNull Branch branch, @NonNull LatLng from, @NonNull Route route) {
            this.branch = branch;
            this.from = from;
            this.route = route;
        }
    }

    private final BranchRepository branches;
    private final RoutingService routing;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<Resource<Result>> result = new MutableLiveData<>();
    private boolean started;

    public RouteViewModel(@NonNull BranchRepository branches, @NonNull RoutingService routing) {
        this.branches = branches;
        this.routing = routing;
    }

    @NonNull
    public LiveData<Resource<Result>> getResult() {
        return result;
    }

    /** Chỉ tìm một lần cho mỗi ViewModel (xoay màn hình không gọi lại mạng). */
    public void load(@NonNull String branchId, @NonNull LatLng from) {
        if (started) {
            return;
        }
        started = true;
        result.setValue(Resource.loading());
        executor.execute(() -> {
            Branch target = null;
            for (Branch branch : branches.getBranchesNow()) {
                if (branch.getId().equals(branchId)) {
                    target = branch;
                    break;
                }
            }
            if (target == null) {
                result.postValue(Resource.error("branch-not-found"));
                return;
            }
            try {
                result.postValue(Resource.success(new Result(target, from, routing.route(from, target.getLocation()))));
            } catch (RoutingException | RuntimeException e) {
                result.postValue(Resource.error("route-failed"));
            }
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
