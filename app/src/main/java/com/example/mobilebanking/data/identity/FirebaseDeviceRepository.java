package com.example.mobilebanking.data.identity;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import android.os.Build;
import android.util.Log;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.identity.Device;
import com.example.mobilebanking.domain.repository.identity.DeviceRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thiết bị thật ở users/{uid}/devices/{deviceId} (B1): deviceModel, registeredAt, lastActiveAt, trusted, smartOtpActivated.
 * Thiết bị chưa có document, hoặc có nhưng trusted=false, là thiết bị lạ: đăng nhập phải xác thực vân tay và tạo lại PIN.
 * Hàm chờ mạng chỉ gọi ở luồng nền; ở luồng chính {@link #getDevices} trả bản đã nạp gần nhất.
 */
public class FirebaseDeviceRepository implements DeviceRepository {

    private static final String TAG = "FirebaseDevices";

    private final FirebaseFirestore db;
    private final String currentDeviceId;
    private final Clock clock;
    private final Map<String, List<Device>> cache = new ConcurrentHashMap<>();
    /** Thiết bị hiện tại đã được tin cậy chưa, theo lần biết gần nhất: khóa là userId. Cho phép hỏi ở luồng chính. */
    private final Map<String, Boolean> currentTrust = new ConcurrentHashMap<>();

    public FirebaseDeviceRepository(@NonNull FirebaseFirestore db, @NonNull String currentDeviceId,
                                    @NonNull Clock clock) {
        this.db = db;
        this.currentDeviceId = currentDeviceId;
        this.clock = clock;
    }

    @NonNull
    private com.google.firebase.firestore.CollectionReference collection(@NonNull String userId) {
        return db.collection(FirestoreMappers.USERS).document(userId).collection("devices");
    }

    @NonNull
    private String modelName() {
        String model = Build.MODEL;
        return model == null || model.isEmpty() ? "Thiết bị của bạn" : model;
    }

    @NonNull
    @Override
    public List<Device> getDevices(@NonNull String userId) {
        if (!FirebaseEnv.isMainThread()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(collection(userId).get());
                List<Device> list = new ArrayList<>();
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    Map<String, Object> data = doc.getData();
                    if (data == null || !Boolean.TRUE.equals(data.get("trusted"))) {
                        continue; // đã bị thu hồi: không còn là "đã đăng nhập"
                    }
                    Instant last = FirestoreMappers.instant(data.get("lastActiveAt"));
                    list.add(new Device(doc.getId(), FirestoreMappers.str(data, "deviceModel"), "",
                            last == null ? clock.instant() : last, doc.getId().equals(currentDeviceId),
                            true, Boolean.TRUE.equals(data.get("smartOtpActivated"))));
                }
                Collections.sort(list, (a, b) -> a.isCurrent() != b.isCurrent() ? (a.isCurrent() ? -1 : 1)
                        : b.getLastActiveAt().compareTo(a.getLastActiveAt()));
                if (list.isEmpty() || !list.get(0).isCurrent()) {
                    list.add(0, new Device(currentDeviceId, modelName(), "", clock.instant(), true, true, false));
                }
                cache.put(userId, list);
                return new ArrayList<>(list);
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được thiết bị, dùng bộ nhớ đệm", e);
            }
        }
        List<Device> cached = cache.get(userId);
        if (cached != null) {
            return new ArrayList<>(cached);
        }
        List<Device> only = new ArrayList<>();
        only.add(new Device(currentDeviceId, modelName(), "", clock.instant(), true, true, false));
        return only;
    }

    @NonNull
    @Override
    public RemoveResult remove(@NonNull String userId, @NonNull String deviceId) {
        if (deviceId.equals(currentDeviceId)) {
            return RemoveResult.CURRENT_DEVICE;
        }
        DocumentSnapshot doc = FirebaseEnv.await(collection(userId).document(deviceId).get());
        if (!doc.exists()) {
            return RemoveResult.NOT_FOUND;
        }
        // Xóa hẳn document: thiết bị đó thành "lạ" ở lần đăng nhập sau, phải xác thực vân tay và tạo PIN lại
        FirebaseEnv.await(collection(userId).document(deviceId).delete());
        cache.remove(userId);
        return RemoveResult.REMOVED;
    }

    @Override
    public boolean isTrusted(@NonNull String userId, @NonNull String deviceId) {
        DocumentSnapshot doc = FirebaseEnv.await(collection(userId).document(deviceId).get());
        boolean trusted = doc.exists() && Boolean.TRUE.equals(doc.get("trusted"));
        if (deviceId.equals(currentDeviceId)) {
            currentTrust.put(userId, trusted);
        }
        return trusted;
    }

    @Override
    public boolean isTrustedNow(@NonNull String userId, @NonNull String deviceId) {
        if (!FirebaseEnv.isMainThread()) {
            try {
                return isTrusted(userId, deviceId);
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được trạng thái tin cậy, dùng giá trị đã biết", e);
            }
        }
        return deviceId.equals(currentDeviceId) && Boolean.TRUE.equals(currentTrust.get(userId));
    }

    @Override
    public void trust(@NonNull String userId, @NonNull Device device) {
        register(userId, device.getId(), device.getName(), false);
    }

    @Override
    public void register(@NonNull String userId, @NonNull String deviceId, @NonNull String deviceModel,
                         boolean smartOtpActivated) {
        DocumentSnapshot existing = FirebaseEnv.await(collection(userId).document(deviceId).get());
        Map<String, Object> data = new LinkedHashMap<>();
        Instant now = clock.instant();
        data.put("deviceModel", deviceModel);
        data.put("trusted", true);
        data.put("smartOtpActivated", smartOtpActivated);
        data.put("lastActiveAt", FirestoreMappers.timestamp(now));
        if (!existing.exists()) {
            data.put("registeredAt", FirestoreMappers.timestamp(now));
            FirebaseEnv.await(collection(userId).document(deviceId).set(data));
        } else {
            FirebaseEnv.await(collection(userId).document(deviceId).set(data, SetOptions.merge()));
        }
        if (deviceId.equals(currentDeviceId)) {
            currentTrust.put(userId, true);
        }
        cache.remove(userId);
    }

    @Override
    public void setSmartOtpActivated(@NonNull String userId, @NonNull String deviceId, boolean activated) {
        collection(userId).document(deviceId).update("smartOtpActivated", activated)
                .addOnFailureListener(e -> Log.w(TAG, "Không ghi được smartOtpActivated", e));
        cache.remove(userId);
    }

    @Override
    public void touch(@NonNull String userId, @NonNull String deviceId) {
        collection(userId).document(deviceId).update("lastActiveAt", FirestoreMappers.timestamp(clock.instant()))
                .addOnFailureListener(e -> Log.w(TAG, "Không ghi được lastActiveAt", e));
    }

    @Override
    public void revokeAllTrust(@NonNull String userId) {
        QuerySnapshot snapshot = FirebaseEnv.await(collection(userId).get());
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            if (Boolean.TRUE.equals(doc.get("trusted"))) {
                FirebaseEnv.await(collection(userId).document(doc.getId()).update("trusted", false));
            }
        }
        currentTrust.put(userId, false);
        cache.remove(userId);
    }
}
