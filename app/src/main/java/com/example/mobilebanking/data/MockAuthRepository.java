package com.example.mobilebanking.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.core.security.DeviceId;
import com.example.mobilebanking.domain.model.Customer;
import com.example.mobilebanking.domain.model.LoginResult;
import com.example.mobilebanking.domain.model.Role;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuthRepository;
import com.example.mobilebanking.domain.rules.AuthValidator;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Bản mock của AuthRepository, chưa nối Firebase.
 * <ul>
 *   <li>Khách hàng: 0901234567 (hoặc CCCD 079201001234) / Mav@12345</li>
 *   <li>Cán bộ: officer01 / Mav@12345 (không phải xác thực thiết bị và Smart OTP)</li>
 *   <li>Khách do cán bộ tạo trong phiên: số điện thoại (hoặc CCCD) / mật khẩu tạm hiện ở màn Thành công</li>
 *   <li>OTP thiết bị mới và OTP đặt lại mật khẩu cố định: 123456</li>
 * </ul>
 * Thiết bị tin cậy và PIN Smart OTP (chỉ lưu băm có salt) giữ trong SharedPreferences nên
 * lần đăng nhập sau trên cùng máy vào thẳng Home. Bản thật sẽ lưu khóa trong Android Keystore.
 */
public class MockAuthRepository implements AuthRepository {

    public static final String MOCK_PASSWORD = "Mav@12345";
    public static final String MOCK_OTP = MockOtpVerifier.ACCEPTED_CODE;
    public static final String CUSTOMER_UID = "cus-0901234567";

    private static final String PREFS = "mav_mock_auth";
    private static final long LATENCY_MS = 800;

    private static final String MSG_WRONG_CREDENTIALS = "Thông tin đăng nhập hoặc mật khẩu không đúng.";
    private static final String MSG_WRONG_OTP = "Mã OTP không đúng. Vui lòng kiểm tra lại.";
    private static final String MSG_UNKNOWN_USER = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";

    private static final class Account {
        final User user;
        final List<String> loginIds;

        Account(User user, String... loginIds) {
            this.user = user;
            this.loginIds = Arrays.asList(loginIds);
        }
    }

    private final Context context;
    private final MockCustomerRepository customers;
    private final SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Account> accounts = Arrays.asList(
            new Account(new User(CUSTOMER_UID, "Phạm Ngọc Anh", "0901234567", Role.CUSTOMER, "0012345"),
                    "0901234567", "079201001234"),
            new Account(new User("off-officer01", "Trần Minh Quân", null, Role.OFFICER, null),
                    "officer01"));
    private User sessionUser;

    public MockAuthRepository(@NonNull Context context, @NonNull MockCustomerRepository customers) {
        this.context = context.getApplicationContext();
        this.customers = customers;
        this.prefs = this.context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @NonNull
    @Override
    public LiveData<Resource<LoginResult>> login(@NonNull String loginId, @NonNull String password) {
        return async(() -> {
            User user = authenticate(loginId, password);
            if (user == null) {
                return Resource.error(MSG_WRONG_CREDENTIALS);
            }
            LoginResult result;
            if (user.getRole() == Role.OFFICER) {
                result = new LoginResult(user, false, false);
            } else {
                result = new LoginResult(user, !isTrustedDevice(user.getId()), !hasSmartOtp(user.getId()));
            }
            if (result.isComplete()) {
                sessionUser = user;
            }
            return Resource.success(result);
        });
    }

    @NonNull
    @Override
    public LiveData<Resource<Boolean>> requestPasswordReset(@NonNull String phone) {
        // Luôn thành công với số hợp lệ để không tiết lộ số nào đã đăng ký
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
            if (!MOCK_OTP.equals(otp)) {
                return Resource.error(MSG_WRONG_OTP);
            }
            trustDevice(userId);
            LoginResult result = new LoginResult(user, false, !hasSmartOtp(userId));
            if (result.isComplete()) {
                sessionUser = user;
            }
            return Resource.success(result);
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
            if (AuthValidator.validatePin(pin) != null) {
                return Resource.error("Mã PIN phải gồm 6 chữ số.");
            }
            prefs.edit().putString(pinKey(userId), hashPin(pin)).apply();
            sessionUser = user;
            return Resource.success(true);
        });
    }

    @Override
    public void logout() {
        sessionUser = null;
    }

    @Nullable
    @Override
    public User getCurrentUser() {
        return sessionUser;
    }

    // ---- helpers ----

    private <T> LiveData<Resource<T>> async(Supplier<Resource<T>> work) {
        MutableLiveData<Resource<T>> live = new MutableLiveData<>(Resource.loading());
        handler.postDelayed(() -> live.setValue(work.get()), LATENCY_MS);
        return live;
    }

    @Nullable
    private Account findAccount(String loginId) {
        String id = AuthValidator.normalizeLoginId(loginId).toLowerCase(Locale.ROOT);
        for (Account account : accounts) {
            for (String candidate : account.loginIds) {
                if (candidate.toLowerCase(Locale.ROOT).equals(id)) {
                    return account;
                }
            }
        }
        return null;
    }

    /** Tài khoản mẫu dùng mật khẩu cố định; khách do cán bộ tạo dùng mật khẩu tạm của họ. */
    @Nullable
    private User authenticate(String loginId, String password) {
        Account account = findAccount(loginId);
        if (account != null && MOCK_PASSWORD.equals(password)) {
            return account.user;
        }
        Customer customer = customers.verifyTempCredentials(loginId, password);
        return customer == null ? null : toUser(customer);
    }

    @Nullable
    private User findUser(String userId) {
        for (Account account : accounts) {
            if (account.user.getId().equals(userId)) {
                return account.user;
            }
        }
        Customer customer = customers.findByUid(userId);
        return customer == null || !customer.isEligibleForAccounts() ? null : toUser(customer);
    }

    private static User toUser(Customer customer) {
        return new User(customer.getUid(), customer.getFullName(), customer.getPhone(), Role.CUSTOMER,
                customer.getCif());
    }

    private String trustedKey(String userId) {
        return "trusted_" + userId;
    }

    private String pinKey(String userId) {
        return "pin_" + userId + "_" + DeviceId.get(context);
    }

    private boolean isTrustedDevice(String userId) {
        return prefs.getStringSet(trustedKey(userId), new HashSet<>()).contains(DeviceId.get(context));
    }

    private void trustDevice(String userId) {
        Set<String> devices = new HashSet<>(prefs.getStringSet(trustedKey(userId), new HashSet<>()));
        devices.add(DeviceId.get(context));
        prefs.edit().putStringSet(trustedKey(userId), devices).apply();
    }

    private boolean hasSmartOtp(String userId) {
        return prefs.contains(pinKey(userId));
    }

    /** Băm SHA-256 có salt ngẫu nhiên, lưu dạng Base64(salt + hash). Không bao giờ lưu PIN thô. */
    private static String hashPin(String pin) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(salt);
            byte[] hash = digest.digest(pin.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[salt.length + hash.length];
            System.arraycopy(salt, 0, out, 0, salt.length);
            System.arraycopy(hash, 0, out, salt.length, hash.length);
            return Base64.encodeToString(out, Base64.NO_WRAP);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 không khả dụng", e);
        }
    }
}
