package com.example.mobilebanking.data.firebase;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.security.DeviceId;
import com.example.mobilebanking.core.security.SmartOtpBiometrics;
import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.DeviceRepository;
import com.example.mobilebanking.domain.repository.SecurityNotifier;
import com.example.mobilebanking.domain.model.AuditLog;
import com.example.mobilebanking.data.SecurityPreferences;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.rules.AuthValidator;
import com.example.mobilebanking.domain.security.CredentialStore;
import com.example.mobilebanking.domain.usecase.SmartOtpManager;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * Đăng nhập bằng Firebase Auth Email/Password với email giả "<sđt>@mavbank.app" (xem {@link LoginEmail}); hồ sơ, vai trò
 * và cờ mustChangePassword đọc từ users/{uid}. Các bước còn lại của luồng đăng nhập giữ nguyên bản mock vì chưa có
 * dịch vụ thật miễn phí cho chúng: OTP thiết bị mới cố định 123456, thiết bị tin cậy và PIN Smart OTP ở SharedPreferences.
 *
 * <p>Khác bản mock:
 * <ul>
 *   <li>Chỉ đăng nhập bằng số điện thoại (khách) hoặc tên đăng nhập (cán bộ); CCCD không ánh xạ được sang email.</li>
 *   <li>Đăng xuất chỉ xóa phiên trong app; token Firebase Auth được giữ lại khi khách đã bật đăng nhập sinh trắc
 *   học (token đó là thứ {@link #loginWithBiometric} dùng để mở lại phiên), ngược lại thì đăng xuất hẳn khỏi Firebase.</li>
 *   <li>Quên mật khẩu vẫn là mô phỏng: email giả không có hộp thư thật.</li>
 * </ul>
 */
public class FirebaseAuthRepository implements AuthRepository {

    private static final String TAG = "FirebaseAuth";
    private static final String PREFS = "mav_firebase_auth";

    private static final String MSG_WRONG_CREDENTIALS = "Thông tin đăng nhập hoặc mật khẩu không đúng.";
    private static final String MSG_WRONG_OTP = "Mã OTP không đúng. Vui lòng kiểm tra lại.";
    private static final String MSG_MUST_CHANGE_PASSWORD = "Bạn cần đổi mật khẩu tạm trước khi tiếp tục.";
    private static final String MSG_BIOMETRIC_UNAVAILABLE = "Vui lòng đăng nhập bằng mật khẩu.";
    private static final String MSG_UNKNOWN_USER = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";
    private static final String MSG_PHONE_ONLY = "Vui lòng đăng nhập bằng số điện thoại.";
    private static final String MSG_NETWORK = "Không kết nối được máy chủ. Kiểm tra mạng và thử lại.";
    private static final String MSG_TOO_MANY = "Bạn đã thử quá nhiều lần. Vui lòng thử lại sau.";
    private static final String MSG_ACCOUNT_LOCKED = "Tài khoản đã bị khóa vì nhập sai quá nhiều lần. Vui lòng đến quầy để được mở khóa.";
    private static final String MSG_USE_BIOMETRIC = "Thiết bị mới được xác thực bằng vân tay, không dùng mã OTP.";
    private static final String MSG_GENERIC = "Không thể thực hiện lúc này. Vui lòng thử lại.";

    private final Context context;
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;
    private final FirebaseCustomerRepository customers;
    private final CredentialStore credentials;
    private final SmartOtpManager smartOtp;
    private final SecurityPreferences security;
    private final DeviceRepository devices;
    private final SecurityNotifier notifier;
    private final AuditLogRepository auditLog;
    private final java.util.Set<String> pendingNewDevice = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, User> knownUsers = new HashMap<>();
    private volatile User sessionUser;

    public FirebaseAuthRepository(@NonNull Context context, @NonNull FirebaseAuth auth,
                                  @NonNull FirebaseFirestore db, @NonNull FirebaseCustomerRepository customers,
                                  @NonNull CredentialStore credentials, @NonNull SmartOtpManager smartOtp,
                                  @NonNull SecurityPreferences security, @NonNull DeviceRepository devices,
                                  @NonNull SecurityNotifier notifier, @NonNull AuditLogRepository auditLog) {
        this.context = context.getApplicationContext();
        this.auth = auth;
        this.db = db;
        this.customers = customers;
        this.credentials = credentials;
        this.smartOtp = smartOtp;
        this.security = security;
        this.devices = devices;
        this.notifier = notifier;
        this.auditLog = auditLog;
    }

    @NonNull
    @Override
    public LiveData<Resource<LoginResult>> login(@NonNull String loginId, @NonNull String password) {
        return async(() -> {
            if (!LoginEmail.isSupportedLoginId(loginId)) {
                return Resource.error(MSG_PHONE_ONLY);
            }
            AuthResult signedIn;
            try {
                signedIn = FirebaseEnv.await(auth.signInWithEmailAndPassword(LoginEmail.fromLoginId(loginId), password));
            } catch (FirebaseDataException e) {
                return Resource.error(messageOf(e));
            }
            FirebaseUser firebaseUser = signedIn.getUser();
            if (firebaseUser == null) {
                return Resource.error(MSG_WRONG_CREDENTIALS);
            }
            User user;
            try {
                user = loadUser(firebaseUser.getUid());
            } catch (AccountLockedException e) {
                auth.signOut();
                return Resource.error(MSG_ACCOUNT_LOCKED);
            }
            if (user == null) {
                auth.signOut();
                return Resource.error(MSG_WRONG_CREDENTIALS);
            }
            LoginResult result;
            if (user.getRole() == Role.OFFICER) {
                result = new LoginResult(user, false, false);
            } else {
                result = new LoginResult(user, !devices.isTrusted(user.getId(), DeviceId.get(context)),
                        !smartOtp.isActive(user.getId()),
                        credentials.mustChangePassword(user.getId()));
            }
            if (result.isComplete()) {
                sessionUser = user;
                devices.touch(user.getId(), DeviceId.get(context));
            }
            return Resource.success(result);
        });
    }

    /** Mô phỏng: luôn thành công với số hợp lệ để không lộ số nào đã đăng ký (email giả không gửi được thư thật). */
    @NonNull
    @Override
    public LiveData<Resource<Boolean>> requestPasswordReset(@NonNull String phone) {
        return async(() -> AuthValidator.validatePhone(phone) == null
                ? Resource.success(true)
                : Resource.error("Số điện thoại không hợp lệ."));
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> requestDeviceOtp(@NonNull String userId) {
        return async(() -> Resource.success(true));
    }

    @NonNull
    @Override
    public LiveData<Resource<LoginResult>> verifyDeviceOtp(@NonNull String userId, @NonNull String otp) {
        return async(() -> {
            User user = findUser(userId);
            if (user == null) {
                return Resource.error(MSG_UNKNOWN_USER);
            }
            if (credentials.mustChangePassword(userId)) {
                return Resource.error(MSG_MUST_CHANGE_PASSWORD);
            }
            // Không còn OTP gửi qua SMS (không có dịch vụ miễn phí): thiết bị mới xác thực bằng vân tay
            return Resource.error(MSG_USE_BIOMETRIC);
        });
    }

    /**
     * Thiết bị lạ: vân tay đã được hệ điều hành xác minh. Khách chưa được tin cậy cho tới khi tạo PIN Smart OTP mới ở
     * bước kế tiếp; Smart OTP cũ còn trên máy (thiết bị từng bị thu hồi) bị hủy để buộc tạo lại secret và PIN.
     */
    @NonNull
    @Override
    public LiveData<Resource<LoginResult>> verifyDeviceBiometric(@NonNull String userId) {
        return async(() -> {
            User user = findUser(userId);
            if (user == null) {
                return Resource.error(MSG_UNKNOWN_USER);
            }
            if (credentials.mustChangePassword(userId)) {
                return Resource.error(MSG_MUST_CHANGE_PASSWORD);
            }
            if (smartOtp.isActive(userId)) {
                smartOtp.deactivate(userId, true);
                SmartOtpBiometrics.deleteKey(context, userId);
                security.setOtpBiometricEnabled(userId, false);
            }
            pendingNewDevice.add(userId);
            return Resource.success(new LoginResult(user, false, true));
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> setupSmartOtp(@NonNull String userId, @NonNull String pin) {
        return async(() -> {
            User user = findUser(userId);
            if (user == null) {
                return Resource.error(MSG_UNKNOWN_USER);
            }
            if (credentials.mustChangePassword(userId)) {
                return Resource.error(MSG_MUST_CHANGE_PASSWORD);
            }
            if (!smartOtp.activate(userId, pin)) {
                return Resource.error("Mã PIN chưa hợp lệ: phải gồm 6 chữ số, không toàn số giống nhau và không là dãy liên tiếp.");
            }
            String deviceId = DeviceId.get(context);
            boolean newDevice = pendingNewDevice.contains(userId);
            try {
                devices.register(userId, deviceId, deviceModel(), true);
            } catch (FirebaseDataException e) {
                smartOtp.deactivate(userId, true);
                return Resource.error(MSG_NETWORK);
            }
            if (newDevice) {
                pendingNewDevice.remove(userId);
                auditLog.append(new AuditLog(java.util.UUID.randomUUID().toString(), userId, AuditAction.TRUST_DEVICE,
                        deviceId, java.util.Collections.singletonMap("trusted", "false"),
                        java.util.Collections.singletonMap("deviceModel", deviceModel()), java.time.Instant.now()));
                notifier.alert(userId, "Đăng nhập thiết bị mới", "Tài khoản được đăng nhập trên " + deviceModel()
                        + ". Nếu không phải bạn, hãy liên hệ quầy giao dịch để khóa tài khoản.");
            }
            sessionUser = user;
            return Resource.success(true);
        });
    }

    /**
     * Mở lại phiên bằng token Firebase Auth còn lưu trên máy: chỉ khi token đó đúng là của {@code loginId}, thiết bị
     * còn tin cậy, đã có Smart OTP và không bị buộc đổi mật khẩu. Việc xác minh vân tay/khuôn mặt do hệ điều hành làm
     * ở màn hình trước khi gọi.
     */
    @NonNull
    @Override
    public LiveData<Resource<LoginResult>> loginWithBiometric(@NonNull String loginId) {
        return async(() -> {
            FirebaseUser current = auth.getCurrentUser();
            if (current == null || !LoginEmail.isSupportedLoginId(loginId)
                    || !LoginEmail.fromLoginId(loginId).equalsIgnoreCase(current.getEmail())) {
                return Resource.error(MSG_BIOMETRIC_UNAVAILABLE);
            }
            User user = loadUser(current.getUid());
            if (user == null || user.getRole() != Role.CUSTOMER || !devices.isTrusted(user.getId(), DeviceId.get(context))
                    || !smartOtp.isActive(user.getId()) || credentials.mustChangePassword(user.getId())) {
                return Resource.error(MSG_BIOMETRIC_UNAVAILABLE);
            }
            sessionUser = user;
            return Resource.success(new LoginResult(user, false, false, false));
        });
    }

    @Override
    public boolean hasResumableSession() {
        return auth.getCurrentUser() != null;
    }

    @Override
    public void signOutLocal() {
        sessionUser = null;
        auth.signOut();
    }

    @Override
    public void completeLogin(@NonNull String userId) {
        executor.execute(() -> {
            User user = findUser(userId);
            if (user != null && !credentials.mustChangePassword(userId)) {
                sessionUser = user;
            }
        });
    }

    @Override
    public void logout() {
        User leaving = sessionUser;
        sessionUser = null;
        String phone = leaving == null ? null : leaving.getPhone();
        boolean keepToken = phone != null && security.isBiometricLoginEnabled(phone);
        if (!keepToken) {
            auth.signOut();
        }
    }

    @Nullable
    @Override
    public User getCurrentUser() {
        return sessionUser;
    }

    // ---- helpers ----

    private <T> LiveData<Resource<T>> async(Supplier<Resource<T>> work) {
        MutableLiveData<Resource<T>> live = new MutableLiveData<>(Resource.loading());
        executor.execute(() -> {
            Resource<T> result;
            try {
                result = work.get();
            } catch (RuntimeException e) {
                Log.w(TAG, "Tác vụ xác thực lỗi", e);
                result = Resource.error(messageOf(e));
            }
            live.postValue(result);
        });
        return live;
    }

    @NonNull
    private static String messageOf(@NonNull Throwable error) {
        Throwable cause = error instanceof FirebaseDataException && error.getCause() != null ? error.getCause() : error;
        if (cause instanceof FirebaseTooManyRequestsException) {
            return MSG_TOO_MANY;
        }
        if (cause instanceof FirebaseNetworkException) {
            return MSG_NETWORK;
        }
        if (cause instanceof FirebaseAuthException) {
            return MSG_WRONG_CREDENTIALS;
        }
        return MSG_GENERIC;
    }

    /**
     * Đọc users/{uid} thành User; khách chưa đủ điều kiện (chưa eKYC, không hoạt động) trả null. Nạp luôn hồ sơ khách
     * vào bộ nhớ đệm để màn Thông tin cá nhân ở luồng chính đọc được.
     */
    @Nullable
    private User loadUser(@NonNull String uid) {
        DocumentSnapshot doc = FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(uid).get());
        Map<String, Object> data = doc.getData();
        if (!doc.exists() || data == null) {
            return null;
        }
        Role role = FirestoreMappers.role(data);
        User user = FirestoreMappers.user(uid, data);
        if (role == null || user == null) {
            return null;
        }
        if (role == Role.CUSTOMER) {
            if ("LOCKED".equals(data.get("status"))) {
                throw new AccountLockedException();
            }
            Customer customer = FirestoreMappers.customer(uid, data);
            if (customer == null || !customer.isEligibleForAccounts()) {
                return null;
            }
            customers.prime(customer);
        }
        synchronized (knownUsers) {
            knownUsers.put(uid, user);
        }
        return user;
    }

    @Nullable
    private User findUser(@NonNull String userId) {
        synchronized (knownUsers) {
            User known = knownUsers.get(userId);
            if (known != null) {
                return known;
            }
        }
        FirebaseUser current = auth.getCurrentUser();
        return current != null && current.getUid().equals(userId) ? loadUser(userId) : null;
    }

    @NonNull
    private static String deviceModel() {
        String model = android.os.Build.MODEL;
        return model == null || model.isEmpty() ? "Thiết bị của bạn" : model;
    }

    /** Tài khoản đã bị khóa (users.status LOCKED): không đăng nhập được cho tới khi cán bộ mở khóa. */
    private static final class AccountLockedException extends RuntimeException {
    }
}
