package com.example.mobilebanking.feature.ekyc;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;

import com.example.mobilebanking.R;
import com.example.mobilebanking.core.ServiceLocator;
import com.example.mobilebanking.core.ui.SystemBars;
import com.example.mobilebanking.databinding.FragmentEkycLabBinding;
import com.example.mobilebanking.domain.face.FaceFrame;
import com.example.mobilebanking.domain.face.ImageNormalization;
import com.example.mobilebanking.domain.face.LabMeasurement;
import com.example.mobilebanking.domain.face.LabReport;
import com.example.mobilebanking.domain.face.LivenessSession;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** eKYC Lab (chỉ bản debug): đo cosine giữa hai ảnh, thời gian suy luận và thử liveness trên camera thật. */
public class EkycLabFragment extends Fragment {

    private FragmentEkycLabBinding binding;
    private EkycLabViewModel viewModel;
    private FaceCameraController camera;
    private CameraPermissionHelper permission;
    private boolean front = true;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        permission = new CameraPermissionHelper(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentEkycLabBinding.inflate(inflater, container, false);
        SystemBars.applyInsetsPadding(binding.getRoot());
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this, ServiceLocator.viewModelFactory()).get(EkycLabViewModel.class);
        viewModel.getState().observe(getViewLifecycleOwner(), this::render);
        binding.btnCapture.setOnClickListener(v -> viewModel.requestCapture());
        binding.btnReset.setOnClickListener(v -> viewModel.resetCaptures());
        binding.btnSame.setOnClickListener(v -> labelPair(LabMeasurement.Label.SAME));
        binding.btnDifferent.setOnClickListener(v -> labelPair(LabMeasurement.Label.DIFFERENT));
        binding.btnNormalization.setOnClickListener(v -> viewModel.cycleNormalization());
        binding.btnExport.setOnClickListener(v -> exportCsv());
        binding.btnLiveness.setOnClickListener(v -> viewModel.startLiveness());
        binding.btnSwitchCamera.setOnClickListener(v -> {
            front = !front;
            startCamera();
        });
        permission.ensure(this::startCamera, () -> NavHostFragment.findNavController(this).popBackStack());
    }

    private void labelPair(@NonNull LabMeasurement.Label label) {
        viewModel.labelPair(label, String.valueOf(binding.etNote.getText()));
    }

    /** Ghi CSV vào thư mục cache của app; lấy ra bằng adb (xem TEST_CHECKLIST mục J). */
    private void exportCsv() {
        String name = "ekyc_lab_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".csv";
        File file = new File(requireContext().getCacheDir(), name);
        try (FileOutputStream out = new FileOutputStream(file)) {
            // BOM để Excel đọc đúng tiếng Việt trong cột ghi chú
            out.write("\uFEFF".getBytes(StandardCharsets.UTF_8));
            out.write(viewModel.exportCsv().getBytes(StandardCharsets.UTF_8));
            binding.tvExportInfo.setText(getString(R.string.lab_export_done, file.getAbsolutePath(), name));
        } catch (IOException e) {
            binding.tvExportInfo.setText(getString(R.string.lab_export_failed, e.getMessage()));
        }
    }

    private void startCamera() {
        if (binding == null) {
            return;
        }
        stopCamera();
        camera = new FaceCameraController(requireContext(), front);
        camera.setFrameListener((bitmap, ts) -> viewModel.onCameraFrame(bitmap, ts));
        camera.start(getViewLifecycleOwner(), binding.previewView, message -> {
            if (binding != null) {
                binding.tvProblem.setText(getString(R.string.camera_open_failed, message));
                binding.tvProblem.setVisibility(View.VISIBLE);
            }
        });
    }

    private void stopCamera() {
        if (camera != null) {
            camera.stop();
            camera = null;
        }
    }

    @Override
    public void onDestroyView() {
        stopCamera();
        super.onDestroyView();
        binding = null;
    }

    private void render(@NonNull EkycLabViewModel.State s) {
        if (binding == null) {
            return;
        }
        binding.tvModel.setText(s.modelReady
                ? getString(R.string.lab_model_ready, s.modelVersion, s.threshold)
                : getString(R.string.lab_model_missing));
        binding.btnNormalization.setText(getString(R.string.lab_normalization, normalizationName(s.normalization)));
        FaceFrame f = s.lastFrame;
        binding.tvMetrics.setText(s.hasFace
                ? getString(R.string.lab_live_metrics, f.leftEyeOpen, f.rightEyeOpen, f.smile, f.yaw)
                : getString(R.string.lab_no_face));

        boolean both = s.faceA != null && s.faceB != null;
        binding.btnCapture.setEnabled(s.modelReady && !s.capturePending);
        binding.btnCapture.setText(s.capturePending ? R.string.lab_capture_pending
                : both ? R.string.lab_capture_again
                : s.faceA == null ? R.string.lab_capture_first : R.string.lab_capture_second);
        binding.pairLabelRow.setVisibility(s.pendingScore == null ? View.GONE : View.VISIBLE);
        binding.tvPairScore.setVisibility(s.pendingScore == null ? View.GONE : View.VISIBLE);
        if (s.pendingScore != null) {
            binding.tvPairScore.setText(getString(R.string.lab_pair_score, s.pendingScore));
        }
        binding.ivFaceA.setImageBitmap(s.faceA);
        binding.ivFaceB.setImageBitmap(s.faceB);

        switch (s.problem) {
            case NO_FACE:
                showProblem(R.string.lab_problem_no_face);
                break;
            case MULTIPLE_FACES:
                showProblem(R.string.lab_problem_multiple);
                break;
            default:
                binding.tvProblem.setVisibility(View.GONE);
                break;
        }

        binding.tvLog.setText(logText(s.measurements));
        binding.tvSummary.setText(summaryText(s));
        binding.tvLiveness.setText(livenessText(s));
    }

    private String normalizationName(ImageNormalization n) {
        switch (n) {
            case MEAN_127_STD_128:
                return getString(R.string.lab_norm_128);
            case MEAN_127_STD_127:
                return getString(R.string.lab_norm_127);
            default:
                return getString(R.string.lab_norm_255);
        }
    }

    private void showProblem(int res) {
        binding.tvProblem.setText(res);
        binding.tvProblem.setVisibility(View.VISIBLE);
    }

    /** Bảng số đo, dòng mới nhất ở trên cùng; font monospace để các cột thẳng hàng. */
    private String logText(List<LabMeasurement> list) {
        if (list.isEmpty()) {
            return getString(R.string.lab_log_empty);
        }
        StringBuilder sb = new StringBuilder(getString(R.string.lab_table_header));
        for (int i = list.size() - 1; i >= 0; i--) {
            LabMeasurement m = list.get(i);
            sb.append('\n').append(getString(R.string.lab_log_line, i + 1, m.normalization,
                    getString(m.label == LabMeasurement.Label.SAME ? R.string.lab_label_same_short
                            : R.string.lab_label_different_short),
                    m.score, getString(m.isMatch() ? R.string.lab_verdict_match : R.string.lab_verdict_mismatch),
                    m.detectMs, m.embedMs));
        }
        return sb.toString();
    }

    private String summaryText(EkycLabViewModel.State s) {
        if (s.measurements.isEmpty()) {
            return "";
        }
        LabReport.Summary r = LabReport.summary(s.measurements);
        return getString(R.string.lab_summary, r.sameCount, r.sameMin, r.sameMean, r.differentCount,
                r.differentMax, r.differentMean, s.threshold, r.falseRejects, r.falseAccepts);
    }

    private String livenessText(EkycLabViewModel.State s) {
        if (s.action == null || s.livenessState == null) {
            return "";
        }
        if (s.livenessState == LivenessSession.State.PASSED) {
            return getString(R.string.lab_liveness_passed);
        }
        if (s.livenessState == LivenessSession.State.TIMED_OUT) {
            return getString(R.string.lab_liveness_timeout);
        }
        int actionRes;
        switch (s.action) {
            case BLINK:
                actionRes = R.string.lab_liveness_blink;
                break;
            case TURN_LEFT:
                actionRes = R.string.lab_liveness_turn_left;
                break;
            case TURN_RIGHT:
                actionRes = R.string.lab_liveness_turn_right;
                break;
            default:
                actionRes = R.string.lab_liveness_smile;
                break;
        }
        long seconds = (s.remainingMs + 999) / 1000;
        return String.format(Locale.US, "%s", getString(R.string.lab_liveness_progress, getString(actionRes),
                Math.min(s.livenessStep + 1, s.livenessTotal), s.livenessTotal, seconds));
    }
}
