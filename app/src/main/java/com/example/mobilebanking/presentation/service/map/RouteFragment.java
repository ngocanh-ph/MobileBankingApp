package com.example.mobilebanking.presentation.service.map;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.example.mobilebanking.databinding.FragmentRouteBinding;
import com.example.mobilebanking.domain.model.service.Route;
import com.example.mobilebanking.domain.rules.service.RouteFormat;
import com.example.mobilebanking.domain.model.service.LatLng;

import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;

import java.util.ArrayList;
import java.util.List;

/**
 * Chỉ đường đi bộ (Figma: Chỉ đường đi bộ): đường chấm tím từ vị trí của bạn tới chi nhánh, thời gian, khoảng cách và
 * các bước. Dùng OpenRouteService; không có key, mất mạng hoặc lỗi thì dùng ước tính đường thẳng và báo "Đang dùng ước tính".
 */
public class RouteFragment extends Fragment {

    private static final double MIN_SPAN_DEGREES = 1e-4;
    private static final double CLOSE_ZOOM = 18.0;

    private FragmentRouteBinding binding;
    private RouteViewModel viewModel;
    private final List<Overlay> routeOverlays = new ArrayList<>();
    private LatLng startPoint;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        MapSetup.configure(requireContext());
        binding = FragmentRouteBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MapSetup.init(binding.mapView);

        Bundle args = requireArguments();
        String branchId = args.getString(BranchMapFragment.ARG_BRANCH_ID, "");
        LatLng from = new LatLng(args.getFloat(BranchMapFragment.ARG_FROM_LAT),
                args.getFloat(BranchMapFragment.ARG_FROM_LON));
        startPoint = from;

        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(RouteViewModel.class);
        viewModel.getResult().observe(getViewLifecycleOwner(), this::render);
        viewModel.load(branchId, from);
    }

    private void render(@Nullable Resource<RouteViewModel.Result> resource) {
        if (resource == null) {
            return;
        }
        boolean loading = resource.status == Resource.Status.LOADING;
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        binding.tvMessage.setVisibility(loading || resource.status == Resource.Status.ERROR ? View.VISIBLE : View.GONE);
        if (loading) {
            binding.tvMessage.setText(R.string.route_loading);
            return;
        }
        if (resource.status == Resource.Status.ERROR || resource.data == null) {
            binding.tvMessage.setText(R.string.route_error);
            return;
        }
        RouteViewModel.Result result = resource.data;
        Route route = result.route;
        binding.tvTitle.setText(result.branch.getName());
        binding.summary.setVisibility(View.VISIBLE);
        binding.rowDistance.setValue(RouteFormat.distance(route.getDistanceMeters()));
        binding.rowDuration.setValue(getString(R.string.route_duration_about,
                RouteFormat.duration(route.getDurationSeconds())));
        java.time.format.DateTimeFormatter hour = java.time.format.DateTimeFormatter.ofPattern("HH:mm");
        binding.rowHours.setValue(getString(R.string.route_hours_value, result.branch.getOpensAt().format(hour),
                result.branch.getClosesAt().format(hour)));
        binding.tvEstimated.setVisibility(route.isEstimated() ? View.VISIBLE : View.GONE);
        drawRoute(result);
    }

    private void drawRoute(@NonNull RouteViewModel.Result result) {
        List<Overlay> overlays = binding.mapView.getOverlays();
        overlays.removeAll(routeOverlays);
        routeOverlays.clear();
        routeOverlays.add(MapSetup.dottedLine(requireContext(), result.route.getPoints()));
        routeOverlays.add(MapSetup.marker(binding.mapView, result.branch.getLocation(),
                R.drawable.ic_map_marker_branch, Marker.ANCHOR_BOTTOM, result.branch.getName()));
        routeOverlays.add(MapSetup.marker(binding.mapView, result.from, R.drawable.ic_map_user_location,
                Marker.ANCHOR_CENTER, getString(R.string.map_cd_my_location)));
        overlays.addAll(routeOverlays);
        binding.mapView.invalidate();

        List<GeoPoint> geo = new ArrayList<>();
        for (LatLng point : result.route.getPoints()) {
            geo.add(MapSetup.toGeo(point));
        }
        MapSetup.runWhenLaidOut(binding.mapView, () -> fit(geo));
    }

    /** Khung nhìn ôm cả đường đi, chừa thêm phía dưới vì bảng thông tin che một phần bản đồ. */
    private void fit(@NonNull List<GeoPoint> points) {
        if (binding == null) {
            return;
        }
        BoundingBox box = BoundingBox.fromGeoPoints(points);
        double latSpan = box.getLatNorth() - box.getLatSouth();
        double lonSpan = box.getLonEast() - box.getLonWest();
        if (latSpan < MIN_SPAN_DEGREES && lonSpan < MIN_SPAN_DEGREES) {
            binding.mapView.getController().setZoom(CLOSE_ZOOM);
            binding.mapView.getController().setCenter(box.getCenter());
            return;
        }
        double extra = Math.max(latSpan, lonSpan * 0.5) * 0.9;
        BoundingBox padded = new BoundingBox(box.getLatNorth() + latSpan * 0.15, box.getLonEast(),
                box.getLatSouth() - extra, box.getLonWest());
        int margin = getResources().getDimensionPixelSize(R.dimen.mav_space_3xl);
        binding.mapView.zoomToBoundingBox(padded, false, margin);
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
        binding.mapView.onDetach();
        routeOverlays.clear();
        super.onDestroyView();
        binding = null;
    }
}
