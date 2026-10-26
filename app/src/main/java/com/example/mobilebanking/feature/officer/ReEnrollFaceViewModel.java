package com.example.mobilebanking.feature.officer;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.mobilebanking.core.Event;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.KycRecord;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.usecase.ReEnrollFaceUseCase;

import java.time.Instant;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Trạng thái màn "Đăng ký lại khuôn mặt" và việc lưu hồ sơ sau khi quét (gắn với officer_graph để lý do cán bộ đã nhập
 * còn nguyên khi sang màn quét rồi quay lại). Việc ghi chạy nền; vector và ảnh chỉ đi qua bộ nhớ.
 */
public class ReEnrollFaceViewModel extends ViewModel {

    private static final String TAG = "ReEnrollFaceVM";

    /** Hồ sơ khuôn mặt hiện có của khách: {@code enrolledAt} null nghĩa là chưa đăng ký. */
    public static final class Info {
        @Nullable
        public final Instant enrolledAt;

        Info(@Nullable Instant enrolledAt) {
            this.enrolledAt = enrolledAt;
        }
    }

    /** Cùng màn quét dùng cho hai luồng: đăng ký lại cho khách có sẵn, hoặc bước 3 của tạo khách mới. */
    public enum Mode { RE_ENROLL, CREATE }

    private final AuthRepository auth;
    private final ReEnrollFaceUseCase useCase;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final MutableLiveData<Info> info = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<Event<ReEnrollFaceUseCase.Result>> results = new MutableLiveData<>();

    private String customerUid = "";
    private String reason = "";
    private Mode mode = Mode.RE_ENROLL;

    public ReEnrollFaceViewModel(@NonNull AuthRepository auth, @NonNull ReEnrollFaceUseCase useCase) {
        this.auth = auth;
        this.useCase = useCase;
    }

    @NonNull
    public LiveData<Info> getInfo() {
        return info;
    }

    @NonNull
    public LiveData<Boolean> getBusy() {
        return busy;
    }

    @NonNull
    public LiveData<Event<ReEnrollFaceUseCase.Result>> getResults() {
        return results;
    }

    @NonNull
    public Mode getMode() {
        return mode;
    }

    /** Bước 3 của tạo khách: chưa có khách trong hệ thống, không có lý do, kết quả quét giao cho luồng tạo khách. */
    public void startCreateFlow() {
        mode = Mode.CREATE;
        customerUid = "";
        reason = "";
    }

    /** Chọn khách và đọc hồ sơ khuôn mặt hiện tại; khách khác với lần trước thì xóa lý do đã nhập. */
    public void load(@NonNull Customer customer) {
        mode = Mode.RE_ENROLL;
        if (!customer.getUid().equals(customerUid)) {
            customerUid = customer.getUid();
            reason = "";
            info.setValue(null);
        }
        executor.execute(() -> {
            KycRecord current = useCase.current(customerUid);
            info.postValue(new Info(current == null ? null : current.getEnrolledAt()));
        });
    }

    @NonNull
    public String getReason() {
        return reason;
    }

    public void setReason(@NonNull String reason) {
        this.reason = reason;
    }

    /** Lỗi của lý do hoặc quyền; null nếu được phép quét. */
    @Nullable
    public ReEnrollFaceUseCase.Error validate(@Nullable String reasonInput) {
        User officer = auth.getCurrentUser();
        if (officer == null) {
            return ReEnrollFaceUseCase.Error.FORBIDDEN;
        }
        return useCase.validate(officer, customerUid, reasonInput);
    }

    /** Lưu hồ sơ khuôn mặt vừa quét (ghi đè kyc/{uid}) và ghi audit RE_ENROLL_FACE. */
    public void submit(@NonNull float[] embedding, @Nullable String faceJpegBase64, @NonNull String modelVersion) {
        User officer = auth.getCurrentUser();
        if (officer == null || Boolean.TRUE.equals(busy.getValue())) {
            return;
        }
        busy.setValue(true);
        final String uid = customerUid;
        final String why = reason;
        executor.execute(() -> {
            ReEnrollFaceUseCase.Result result;
            try {
                result = useCase.execute(officer, uid, why, embedding, faceJpegBase64, modelVersion);
            } catch (RuntimeException e) {
                Log.w(TAG, "Đăng ký lại khuôn mặt lỗi", e);
                result = new ReEnrollFaceUseCase.Result(null, ReEnrollFaceUseCase.Error.SERVICE_UNAVAILABLE);
            }
            busy.postValue(false);
            results.postValue(new Event<>(result));
        });
    }

    @Override
    protected void onCleared() {
        executor.shutdownNow();
    }
}
