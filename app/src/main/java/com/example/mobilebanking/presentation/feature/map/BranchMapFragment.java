package com.example.mobilebanking.presentation.feature.map;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.databinding.FragmentBranchMapBinding;
import com.example.mobilebanking.domain.model.branch.Branch;
import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.service.map.BranchDistance;
import com.example.mobilebanking.presentation.common.util.MavToast;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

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

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Chi nhánh gần nhất (Figma: Chi nhánh gần nhất): bản đồ Google Maps với marker chi nhánh, bảng điểm gần nhất kèm nút
 * Chỉ đường và nút về vị trí của tôi. Xin quyền vị trí lúc chạy (LocationManager); từ chối, không có GPS hoặc GPS nằm
 * ngoài vùng phục vụ (ví dụ emulator đặt ở nước ngoài) thì dùng Đại học Tôn Đức Thắng làm vị trí hiện tại.
 */
public class BranchMapFragment extends Fragment {

    public static final String ARG_BRANCH_ID = "branchId";
    public static final String ARG_FROM_LAT = "fromLat";
    public static final String ARG_FROM_LON = "fromLon";

    private static final float DEFAULT_ZOOM = 15f;
    private static final long LOCATION_FRESH_MS = 5 * 60 * 1000L;

    private FragmentBranchMapBinding binding;
    private BranchMapViewModel viewModel;
    private BranchAdapter adapter;
    private GoogleMap map;
    private BranchMapViewModel.State lastState;
    private final Map<String, Marker> branchMarkers = new HashMap<>();
    private Marker userMarker;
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
        binding = FragmentBranchMapBinding.inflate(inflater, container, false);
        // Bản đồ tràn kín màn; chỉ thẻ trên và bảng dưới nhận inset hệ thống
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        centered = false;
        shownSelectedId = null;

        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(BranchMapViewModel.class);
        adapter = new BranchAdapter(item -> viewModel.select(item.getBranch().getId()));
        binding.rvBranches.setAdapter(adapter);

        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager()
                .findFragmentById(R.id.mapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this::onMapReady);
        }
        binding.btnRecenter.setOnClickListener(v -> {
            if (map != null && lastState != null) {
                map.animateCamera(CameraUpdateFactory.newLatLngZoom(MapIcons.toMaps(lastState.origin), DEFAULT_ZOOM));
            }
        });

        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        ensureLocation();
    }

    private void onMapReady(@NonNull GoogleMap googleMap) {
        map = googleMap;
        map.getUiSettings().setZoomControlsEnabled(false);
        map.getUiSettings().setMapToolbarEnabled(false);
        map.getUiSettings().setCompassEnabled(true);
        map.setOnMarkerClickListener(marker -> {
            Object id = marker.getTag();
            if (id instanceof String) {
                viewModel.select((String) id);
            }
            return false; // vẫn hiện cửa sổ thông tin và dời camera như Google Maps
        });
        if (lastState != null) {
            drawMap(lastState);
        }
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
        lastState = state;
        if (map != null) {
            drawMap(state);
        }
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
        // Marker chi nhánh: giữ marker cũ còn trong kết quả (không vẽ lại để cửa sổ thông tin không bị đóng)
        Set<String> wanted = new HashSet<>();
        for (BranchDistance item : state.results) {
            Branch branch = item.getBranch();
            wanted.add(branch.getId());
            if (!branchMarkers.containsKey(branch.getId())) {
                Marker marker = map.addMarker(new MarkerOptions()
                        .position(MapIcons.toMaps(branch.getLocation()))
                        .title(branch.getName())
                        .snippet(branch.getAddress()));
                if (marker != null) {
                    marker.setTag(branch.getId());
                    branchMarkers.put(branch.getId(), marker);
                }
            }
        }
        for (Iterator<Map.Entry<String, Marker>> it = branchMarkers.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<String, Marker> entry = it.next();
            if (!wanted.contains(entry.getKey())) {
                entry.getValue().remove();
                it.remove();
            }
        }

        // Chấm xanh vị trí của bạn
        if (userMarker != null) {
            userMarker.remove();
        }
        int size = getResources().getDimensionPixelSize(R.dimen.mav_size_map_user_marker);
        userMarker = map.addMarker(new MarkerOptions()
                .position(MapIcons.toMaps(state.origin))
                .icon(MapIcons.fromVector(requireContext(), R.drawable.ic_map_user_location, size))
                .anchor(0.5f, 0.5f)
                .zIndex(10f)
                .title(getString(R.string.map_cd_my_location)));

        String selectedId = state.selected == null ? null : state.selected.getBranch().getId();
        if (!centered) {
            centered = true;
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(MapIcons.toMaps(state.origin), DEFAULT_ZOOM));
        } else if (selectedId != null && !selectedId.equals(shownSelectedId)) {
            map.animateCamera(CameraUpdateFactory.newLatLng(MapIcons.toMaps(state.selected.getBranch().getLocation())));
        }
        if (selectedId != null && !selectedId.equals(shownSelectedId)) {
            Marker selectedMarker = branchMarkers.get(selectedId);
            if (selectedMarker != null) {
                selectedMarker.showInfoWindow();
            }
        }
        shownSelectedId = selectedId;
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
    public void onDestroyView() {
        if (locationCancel != null) {
            locationCancel.cancel();
            locationCancel = null;
        }
        map = null;
        branchMarkers.clear();
        userMarker = null;
        super.onDestroyView();
        binding = null;
    }
}
