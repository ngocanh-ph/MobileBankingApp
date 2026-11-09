package com.example.mobilebanking.presentation.feature.map;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.example.mobilebanking.R;
import com.example.mobilebanking.app.ServiceLocator;
import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.databinding.FragmentRouteBinding;
import com.example.mobilebanking.domain.model.branch.LatLng;
import com.example.mobilebanking.domain.model.branch.Route;
import com.example.mobilebanking.domain.service.map.RouteFormat;
import com.example.mobilebanking.presentation.common.util.SystemBars;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.Dot;
import com.google.android.gms.maps.model.Gap;
import com.google.android.gms.maps.model.JointType;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.PatternItem;
import com.google.android.gms.maps.model.PolylineOptions;

import java.util.Arrays;
import java.util.List;

/**
 * Chỉ đường đi bộ (Figma: Chỉ đường đi bộ): đường chấm xanh như Google Maps từ vị trí của bạn tới chi nhánh, thời gian,
 * khoảng cách và giờ mở cửa. Dùng Google Routes API; không có key, mất mạng hoặc lỗi thì dùng ước tính đường thẳng và
 * báo "Đang dùng ước tính".
 */
public class RouteFragment extends Fragment {

    private static final double MIN_SPAN_DEGREES = 1e-4;
    private static final float CLOSE_ZOOM = 18f;

    private FragmentRouteBinding binding;
    private RouteViewModel viewModel;
    private GoogleMap map;
    private RouteViewModel.Result pendingResult;
    private LatLngBounds pendingBounds;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRouteBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        SupportMapFragment mapFragment = (SupportMapFragment) getChildFragmentManager()
                .findFragmentById(R.id.mapFragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this::onMapReady);
        }

        Bundle args = requireArguments();
        String branchId = args.getString(BranchMapFragment.ARG_BRANCH_ID, "");
        LatLng from = new LatLng(args.getFloat(BranchMapFragment.ARG_FROM_LAT),
                args.getFloat(BranchMapFragment.ARG_FROM_LON));

        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(RouteViewModel.class);
        viewModel.getResult().observe(getViewLifecycleOwner(), this::render);
        viewModel.load(branchId, from);
    }

    private void onMapReady(@NonNull GoogleMap googleMap) {
        map = googleMap;
        map.getUiSettings().setZoomControlsEnabled(false);
        map.getUiSettings().setMapToolbarEnabled(false);
        // Camera ôm đường đi cần khung bản đồ đã có kích thước thật: nếu chưa có thì làm khi bản đồ tải xong
        map.setOnMapLoadedCallback(() -> {
            if (pendingBounds != null) {
                fitCamera(pendingBounds);
            }
        });
        if (pendingResult != null) {
            drawRoute(pendingResult);
        }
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
        pendingResult = result;
        if (map != null) {
            drawRoute(result);
        }
    }

    private void drawRoute(@NonNull RouteViewModel.Result result) {
        map.clear();
        List<LatLng> points = result.route.getPoints();
        float width = getResources().getDimension(R.dimen.mav_stroke_route);
        List<PatternItem> dotted = Arrays.asList(new Dot(), new Gap(width));
        PolylineOptions line = new PolylineOptions()
                .width(width)
                .color(ContextCompat.getColor(requireContext(), R.color.mav_map_route))
                .pattern(dotted)
                .jointType(JointType.ROUND);
        LatLngBounds.Builder bounds = new LatLngBounds.Builder();
        for (LatLng point : points) {
            line.add(MapIcons.toMaps(point));
            bounds.include(MapIcons.toMaps(point));
        }
        map.addPolyline(line);
        map.addMarker(new MarkerOptions()
                .position(MapIcons.toMaps(result.branch.getLocation()))
                .title(result.branch.getName())
                .snippet(result.branch.getAddress()));
        int size = getResources().getDimensionPixelSize(R.dimen.mav_size_map_user_marker);
        map.addMarker(new MarkerOptions()
                .position(MapIcons.toMaps(result.from))
                .icon(MapIcons.fromVector(requireContext(), R.drawable.ic_map_user_location, size))
                .anchor(0.5f, 0.5f)
                .zIndex(10f)
                .title(getString(R.string.map_cd_my_location)));
        pendingBounds = bounds.build();
        fitCamera(pendingBounds);
    }

    /** Khung nhìn ôm cả đường đi; hai điểm quá gần nhau thì phóng sát. */
    private void fitCamera(@NonNull LatLngBounds bounds) {
        if (map == null || binding == null) {
            return;
        }
        View mapView = binding.mapFragment;
        if (mapView.getWidth() == 0 || mapView.getHeight() == 0) {
            return; // chưa đo xong: onMapLoaded sẽ gọi lại
        }
        double latSpan = bounds.northeast.latitude - bounds.southwest.latitude;
        double lonSpan = bounds.northeast.longitude - bounds.southwest.longitude;
        if (latSpan < MIN_SPAN_DEGREES && lonSpan < MIN_SPAN_DEGREES) {
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(bounds.getCenter(), CLOSE_ZOOM));
            return;
        }
        int padding = getResources().getDimensionPixelSize(R.dimen.mav_space_3xl);
        map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, mapView.getWidth(), mapView.getHeight(), padding));
    }

    @Override
    public void onDestroyView() {
        map = null;
        pendingResult = null;
        pendingBounds = null;
        super.onDestroyView();
        binding = null;
    }
}
