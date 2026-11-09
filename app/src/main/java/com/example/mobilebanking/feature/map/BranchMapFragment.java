package com.example.mobilebanking.feature.map;

import com.example.mobilebanking.ui.util.MavToast;
import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.location.LocationManagerCompat;
import androidx.core.os.CancellationSignal;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.FormUtils;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentBranchMapBinding;
import com.example.mobilebanking.domain.map.BranchDistance;
import com.example.mobilebanking.domain.map.RouteFormat;
import com.example.mobilebanking.domain.model.Branch;
import com.example.mobilebanking.domain.model.LatLng;
import com.google.android.material.snackbar.Snackbar;

import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Chi nhánh gần nhất (Figma: Chi nhánh gần nhất): bản đồ OpenStreetMap với marker chi nhánh, thẻ tìm kiếm và bộ lọc,
 * bảng điểm gần nhất kèm nút Chỉ đường và Gọi. Xin quyền vị trí lúc chạy (LocationManager, không dùng thư viện Google);
 * từ chối hoặc không có GPS thì dùng vị trí mặc định gần Đại học Tôn Đức Thắng.
 */
public class BranchMapFragment extends Fragment {

    public static final String ARG_BRANCH_ID = "branchId";
    public static final String ARG_FROM_LAT = "fromLat";
    public static final String ARG_FROM_LON = "fromLon";

    private static final double DEFAULT_ZOOM = 15.0;
    private static final long LOCATION_FRESH_MS = 5 * 60 * 1000L;

    private FragmentBranchMapBinding binding;
    private BranchMapViewModel viewModel;
    private BranchAdapter adapter;
    private final List<Overlay> branchOverlays = new ArrayList<>();
    private Overlay userOverlay;
    private boolean centered;
    private boolean locationRequested;
    private String shownSelectedId;
    private CancellationSignal locationCancel;

    private final ActivityResultLauncher<String[]> permissionLauncher = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                if (hasLocationPermission()) {
                    requestLocation();
                } else {
                    notice(R.string.map_location_denied);
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        MapSetup.configure(requireContext());
        binding = FragmentBranchMapBinding.inflate(inflater, container, false);
        // Bản đồ tràn kín màn; chỉ thẻ trên và bảng dưới nhận inset hệ thống
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MapSetup.init(binding.mapView);
        binding.mapView.getController().setZoom(DEFAULT_ZOOM);
        centered = false;
        shownSelectedId = null;

        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(BranchMapViewModel.class);
        adapter = new BranchAdapter(item -> viewModel.select(item.getBranch().getId()));
        binding.rvBranches.setAdapter(adapter);

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        ensureLocation();
    }

    // ---- Vị trí ----

    private boolean hasLocationPermission() {
        Context context = requireContext();
        return ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void ensureLocation() {
        if (locationRequested) {
            return;
        }
        locationRequested = true;
        if (hasLocationPermission()) {
            requestLocation();
        } else {
            permissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @SuppressLint("MissingPermission") // đã kiểm tra bằng hasLocationPermission()
    private void requestLocation() {
        if (!hasLocationPermission()) {
            return;
        }
        LocationManager manager = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        if (manager == null) {
            notice(R.string.map_location_default);
            return;
        }
        Location best = null;
        for (String provider : manager.getProviders(true)) {
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (best == null || candidate.getTime() > best.getTime())) {
                    best = candidate;
                }
            } catch (SecurityException | IllegalArgumentException ignored) {
                // Nhà cung cấp không dùng được: thử cái khác
            }
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < LOCATION_FRESH_MS) {
            applyLocation(best);
            return;
        }
        String provider = manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ? LocationManager.GPS_PROVIDER
                : manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : null;
        if (provider == null) {
            if (best != null) {
                applyLocation(best);
            } else {
                notice(R.string.map_location_default);
            }
            return;
        }
        final Location fallback = best;
        locationCancel = new CancellationSignal();
        LocationManagerCompat.getCurrentLocation(manager, provider, locationCancel,
                ContextCompat.getMainExecutor(requireContext()), location -> {
                    if (binding == null) {
                        return;
                    }
                    Location use = location != null ? location : fallback;
                    if (use != null) {
                        applyLocation(use);
                    } else {
                        notice(R.string.map_location_default);
                    }
                });
    }

    private void applyLocation(@NonNull Location location) {
        centered = false; // đưa camera về vị trí mới (đặt trước vì setUserLocation vẽ lại ngay)
        boolean accepted = viewModel.setUserLocation(new LatLng(location.getLatitude(), location.getLongitude()));
        if (!accepted) {
            notice(R.string.map_location_default);
        }
    }

    private void notice(int messageRes) {
        if (binding != null) {
            MavToast.make(binding.getRoot(), messageRes, Snackbar.LENGTH_LONG).show();
        }
    }

    // ---- Vẽ ----

    private void render(@NonNull BranchMapViewModel.State state) {
        drawMap(state);
        boolean empty = state.selected == null;
        binding.tvEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.btnDirections.setVisibility(empty ? View.GONE : View.VISIBLE);
        adapter.submitList(new ArrayList<>(state.results));
        adapter.setSelection(state.selected == null ? null : state.selected.getBranch().getId(), state.now);
        if (state.selected != null) {
            Branch branch = state.selected.getBranch();
            binding.btnDirections.setOnClickListener(v -> openRoute(branch, state.origin));
        }
    }

    private void drawMap(@NonNull BranchMapViewModel.State state) {
        List<Overlay> overlays = binding.mapView.getOverlays();
        overlays.removeAll(branchOverlays);
        branchOverlays.clear();
        if (userOverlay != null) {
            overlays.remove(userOverlay);
        }
        for (BranchDistance item : state.results) {
            Branch branch = item.getBranch();
            Marker marker = MapSetup.marker(binding.mapView, branch.getLocation(), R.drawable.ic_map_marker_branch,
                    Marker.ANCHOR_BOTTOM, branch.getName());
            marker.setOnMarkerClickListener((m, map) -> {
                viewModel.select(branch.getId());
                return true;
            });
            branchOverlays.add(marker);
        }
        overlays.addAll(branchOverlays);
        userOverlay = MapSetup.marker(binding.mapView, state.origin, R.drawable.ic_map_user_location,
                Marker.ANCHOR_CENTER, getString(R.string.map_cd_my_location));
        overlays.add(userOverlay);

        String selectedId = state.selected == null ? null : state.selected.getBranch().getId();
        if (!centered) {
            centered = true;
            binding.mapView.getController().setCenter(MapSetup.toGeo(state.origin));
        } else if (selectedId != null && !selectedId.equals(shownSelectedId)) {
            binding.mapView.getController().animateTo(MapSetup.toGeo(state.selected.getBranch().getLocation()));
        }
        shownSelectedId = selectedId;
        binding.mapView.invalidate();
    }

    // ---- Hành động ----

    private void openRoute(@NonNull Branch branch, @NonNull LatLng origin) {
        Bundle args = new Bundle();
        args.putString(ARG_BRANCH_ID, branch.getId());
        args.putFloat(ARG_FROM_LAT, (float) origin.getLatitude());
        args.putFloat(ARG_FROM_LON, (float) origin.getLongitude());
        NavHostFragment.findNavController(this).navigate(R.id.action_branch_map_to_route, args);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            binding.mapView.onResume();
        }
    }

    @Override
    public void onPause() {
        if (binding != null) {
            binding.mapView.onPause();
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (locationCancel != null) {
            locationCancel.cancel();
            locationCancel = null;
        }
        binding.mapView.onDetach();
        branchOverlays.clear();
        userOverlay = null;
        super.onDestroyView();
        binding = null;
    }
}
