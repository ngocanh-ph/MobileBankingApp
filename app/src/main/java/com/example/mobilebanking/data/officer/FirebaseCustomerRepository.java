package com.example.mobilebanking.data.officer;

import com.example.mobilebanking.data.identity.LoginEmail;
import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.firebase.FirestoreQueryLiveData;
import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.security.DeviceId;
import com.example.mobilebanking.domain.model.officer.AuditLog;
import com.example.mobilebanking.domain.model.officer.Customer;
import com.example.mobilebanking.domain.model.officer.CustomerStatus;
import com.example.mobilebanking.domain.repository.officer.CustomerRepository;
import com.example.mobilebanking.domain.rules.officer.CustomerValidator;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hồ sơ khách hàng trên Firestore (users có role CUSTOMER, B1). Hàm đồng bộ chạy ở luồng nền thì đọc thẳng từ server;
 * chạy ở luồng chính thì chỉ đọc bộ nhớ đệm (được nạp khi đăng nhập, khi cán bộ mở danh sách khách, hoặc sau mỗi lần
 * đọc) để không chặn giao diện.
 */
public class FirebaseCustomerRepository implements CustomerRepository {

    private static final String TAG = "FirebaseCustomers";

    private final Context context;
    private final FirebaseFirestore db;
    private final Map<String, Customer> cache = new ConcurrentHashMap<>();
    private final LiveData<List<Customer>> live;

    public FirebaseCustomerRepository(@NonNull Context context, @NonNull FirebaseFirestore db) {
        this.context = context.getApplicationContext();
        this.db = db;
        Query query = db.collection(FirestoreMappers.USERS).whereEqualTo("role", "CUSTOMER");
        FirestoreQueryLiveData<Customer> source = new FirestoreQueryLiveData<>(query,
                doc -> FirestoreMappers.customer(doc.getId(), dataOf(doc)), this::remember);
        this.live = Transformations.map(source, resource -> {
            List<Customer> sorted = new ArrayList<>(resource.data == null
                    ? Collections.<Customer>emptyList() : resource.data);
            sortNewestFirst(sorted);
            return sorted;
        });
    }

    /** Nạp hồ sơ vào bộ nhớ đệm (ví dụ ngay khi khách đăng nhập) để màn hình ở luồng chính đọc được. */
    public void prime(@NonNull Customer customer) {
        cache.put(customer.getUid(), customer);
    }

    private void remember(@NonNull List<Customer> customers) {
        for (Customer customer : customers) {
            cache.put(customer.getUid(), customer);
        }
    }

    @NonNull
    private static Map<String, Object> dataOf(@NonNull DocumentSnapshot doc) {
        Map<String, Object> data = doc.getData();
        return data == null ? Collections.<String, Object>emptyMap() : data;
    }

    private static void sortNewestFirst(@NonNull List<Customer> customers) {
        Collections.sort(customers, (a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
    }

    @NonNull
    @Override
    public LiveData<List<Customer>> customersLive() {
        return live;
    }

    @NonNull
    @Override
    public List<Customer> getCustomers() {
        if (!FirebaseEnv.isMainThread()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(
                        db.collection(FirestoreMappers.USERS).whereEqualTo("role", "CUSTOMER").get());
                List<Customer> fresh = new ArrayList<>();
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    Customer customer = FirestoreMappers.customer(doc.getId(), dataOf(doc));
                    if (customer != null) {
                        fresh.add(customer);
                    }
                }
                remember(fresh);
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được danh sách khách, dùng bộ nhớ đệm", e);
            }
        }
        List<Customer> result = new ArrayList<>(cache.values());
        sortNewestFirst(result);
        return result;
    }

    @Nullable
    @Override
    public Customer findByUid(@NonNull String uid) {
        if (!FirebaseEnv.isMainThread()) {
            try {
                DocumentSnapshot doc = FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(uid).get());
                Customer customer = doc.exists() ? FirestoreMappers.customer(uid, dataOf(doc)) : null;
                if (customer != null) {
                    cache.put(uid, customer);
                }
                return customer;
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được hồ sơ khách, dùng bộ nhớ đệm", e);
            }
        }
        return cache.get(uid);
    }

    @Nullable
    @Override
    public Customer findByPhone(@NonNull String phone) {
        return findByField("phone", CustomerValidator.normalizeDigits(phone));
    }

    @Nullable
    @Override
    public Customer findByNationalId(@NonNull String nationalId) {
        return findByField("nationalId", CustomerValidator.normalizeDigits(nationalId));
    }

    @Nullable
    private Customer findByField(@NonNull String field, @NonNull String value) {
        if (!FirebaseEnv.isMainThread()) {
            // Lỗi mạng ở đây phải nổi lên: trả null sẽ khiến use case coi như chưa trùng
            QuerySnapshot snapshot = FirebaseEnv.await(db.collection(FirestoreMappers.USERS)
                    .whereEqualTo("role", "CUSTOMER").whereEqualTo(field, value).limit(1).get());
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                Customer customer = FirestoreMappers.customer(doc.getId(), dataOf(doc));
                if (customer != null) {
                    cache.put(customer.getUid(), customer);
                    return customer;
                }
            }
            return null;
        }
        for (Customer customer : cache.values()) {
            String actual = "phone".equals(field) ? customer.getPhone() : customer.getNationalId();
            if (actual.equals(value)) {
                return customer;
            }
        }
        return null;
    }

    /** CIF lớn nhất hiện có cộng 1 (7 chữ số). Hai cán bộ tạo đồng thời có thể trùng CIF: chấp nhận ở quy mô đồ án. */
    @NonNull
    @Override
    public String nextCif() {
        QuerySnapshot snapshot = FirebaseEnv.await(db.collection(FirestoreMappers.USERS)
                .orderBy("cif", Query.Direction.DESCENDING).limit(1).get());
        long last = 0;
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            try {
                last = Long.parseLong(FirestoreMappers.str(dataOf(doc), "cif"));
            } catch (NumberFormatException e) {
                last = 0;
            }
        }
        return String.format(Locale.ROOT, "%07d", last + 1);
    }

    @Override
    public void create(@NonNull Customer customer, @NonNull String tempPassword) {
        register(customer, tempPassword);
    }

    /**
     * Tạo user Auth bằng FirebaseApp phụ (cán bộ giữ nguyên phiên), rồi ghi users/{uid} và kyc/{uid} trong cùng một
     * batch bằng phiên cán bộ. Batch lỗi thì xóa user Auth vừa tạo để không để lại tài khoản mồ côi.
     */
    @NonNull
    @Override
    public Customer register(@NonNull Customer customer, @NonNull String tempPassword) {
        FirebaseAuth secondary = FirebaseEnv.secondaryAuth(context);
        AuthResult created = FirebaseEnv.await(secondary.createUserWithEmailAndPassword(
                LoginEmail.fromLoginId(customer.getPhone()), tempPassword));
        FirebaseUser authUser = created.getUser();
        if (authUser == null) {
            secondary.signOut();
            throw new FirebaseDataException(new IllegalStateException("Firebase không trả về user vừa tạo"));
        }
        String uid = authUser.getUid();
        Customer saved = new Customer(uid, customer.getCif(), customer.getFullName(), customer.getNationalId(),
                customer.getPhone(), customer.getDateOfBirth(), customer.getAddress(), customer.getEmail(),
                customer.getStatus(), customer.getKycStatus(), customer.getCreatedAt(), customer.getCreatedBy());
        try {
            WriteBatch batch = db.batch();
            batch.set(db.collection(FirestoreMappers.USERS).document(uid), FirestoreMappers.customerDoc(saved, true));
            batch.set(db.collection(FirestoreMappers.KYC).document(uid),
                    FirestoreMappers.kycStubDoc(saved.getCreatedBy(), saved.getCreatedAt()));
            FirebaseEnv.await(batch.commit());
        } catch (RuntimeException e) {
            try {
                FirebaseEnv.await(authUser.delete());
            } catch (RuntimeException cleanup) {
                Log.w(TAG, "Không xóa được user Auth mồ côi " + uid, cleanup);
            }
            throw e;
        } finally {
            secondary.signOut();
        }
        cache.put(uid, saved);
        return saved;
    }

    /**
     * Cập nhật hồ sơ liên hệ. Lưu ý: email đăng nhập của Firebase Auth (số điện thoại lúc tạo, đuôi mavbank.app) không
     * đổi theo, vì client không có quyền đổi email của user khác; khách vẫn đăng nhập bằng số điện thoại cũ.
     */
    @Override
    public boolean unlock(@NonNull String uid) {
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("status", CustomerStatus.ACTIVE.name());
        changes.put("failedAuthCount", 0L);
        changes.put("lockedUntil", null);
        // Dấu "cán bộ đã mở khóa": app của khách chỉ xóa bộ đếm cục bộ khi thấy mốc này mới hơn lần sai gần nhất (Rules v3.1)
        changes.put("unlockedAt", com.google.firebase.firestore.FieldValue.serverTimestamp());
        try {
            FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(uid).update(changes));
        } catch (FirebaseDataException e) {
            if (e.getCause() instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) e.getCause()).getCode() == FirebaseFirestoreException.Code.NOT_FOUND) {
                return false;
            }
            throw e;
        }
        Customer current = cache.get(uid);
        if (current != null) {
            cache.put(uid, current.withStatus(CustomerStatus.ACTIVE));
        }
        return true;
    }

    @Override
    public boolean lock(@NonNull String uid) {
        try {
            FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(uid)
                    .update("status", CustomerStatus.LOCKED.name()));
        } catch (FirebaseDataException e) {
            if (e.getCause() instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) e.getCause()).getCode() == FirebaseFirestoreException.Code.NOT_FOUND) {
                return false;
            }
            throw e;
        }
        Customer current = cache.get(uid);
        if (current != null) {
            cache.put(uid, current.withStatus(CustomerStatus.LOCKED));
        }
        return true;
    }

    @Override
    public boolean updateContact(@NonNull String uid, @NonNull String phone, @NonNull String email,
                                 @NonNull String address) {
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("phone", phone);
        changes.put("email", email);
        changes.put("address", address);
        try {
            FirebaseEnv.await(db.collection(FirestoreMappers.USERS).document(uid).update(changes));
        } catch (FirebaseDataException e) {
            if (e.getCause() instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) e.getCause()).getCode() == FirebaseFirestoreException.Code.NOT_FOUND) {
                return false;
            }
            throw e;
        }
        Customer current = cache.get(uid);
        if (current != null) {
            cache.put(uid, current.withContact(phone, email, address));
        }
        return true;
    }

    /** Một batch: users/{uid} chỉ đổi email và address, kèm auditLogs/{id}; Rules đối chiếu hai document với nhau. */
    @Override
    public boolean updateOwnContact(@NonNull String uid, @NonNull String email, @NonNull String address,
                                    @NonNull AuditLog audit) {
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("email", email);
        changes.put("address", address);
        WriteBatch batch = db.batch();
        batch.update(db.collection(FirestoreMappers.USERS).document(uid), changes);
        batch.set(db.collection(FirestoreMappers.AUDIT_LOGS).document(audit.getId()),
                FirestoreMappers.auditDoc(audit, DeviceId.get(context)));
        try {
            FirebaseEnv.await(batch.commit());
        } catch (FirebaseDataException e) {
            if (e.getCause() instanceof FirebaseFirestoreException
                    && ((FirebaseFirestoreException) e.getCause()).getCode() == FirebaseFirestoreException.Code.NOT_FOUND) {
                return false;
            }
            throw e;
        }
        Customer current = cache.get(uid);
        if (current != null) {
            cache.put(uid, current.withContact(current.getPhone(), email, address));
        }
        return true;
    }
}
