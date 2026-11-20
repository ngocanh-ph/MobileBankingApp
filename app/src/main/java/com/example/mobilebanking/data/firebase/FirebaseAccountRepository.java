package com.example.mobilebanking.data.firebase;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.common.Resource;
import com.example.mobilebanking.domain.model.account.Account;
import com.example.mobilebanking.domain.model.account.AccountStatus;
import com.example.mobilebanking.domain.model.loan.Installment;
import com.example.mobilebanking.domain.repository.AccountRepository;
import com.example.mobilebanking.domain.rules.TextNormalizer;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * accounts/{số tài khoản} (B3), accountDirectory/{số} (B3b) và accounts/{số}/installments/{kỳ}. Cán bộ mở tài khoản
 * bằng một batch ghi account cùng bản ghi accountDirectory. Số dư KHÔNG được sửa từ đây sau khi tạo: mọi thay đổi
 * tiền đi qua giao dịch ở khối sau (Security Rules cũng chặn).
 */
public class FirebaseAccountRepository implements AccountRepository {

    private static final String TAG = "FirebaseAccounts";
    private static final String NOT_FOUND = "Không tìm thấy tài khoản.";
    private static final int BATCH_LIMIT = 400;

    /** Tài khoản kèm thời điểm mở, để sắp theo thứ tự tạo (thanh toán trước, như thứ tự hiển thị của bản mock). */
    private static final class Stored {
        final Account account;
        final long openedAtMillis;

        Stored(Account account, long openedAtMillis) {
            this.account = account;
            this.openedAtMillis = openedAtMillis;
        }
    }

    private final FirebaseFirestore db;
    private final Clock clock;
    private final Map<String, Account> cache = new ConcurrentHashMap<>();

    public FirebaseAccountRepository(@NonNull FirebaseFirestore db, @NonNull Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    @Nullable
    private Stored stored(@NonNull DocumentSnapshot doc) {
        Map<String, Object> data = doc.getData();
        if (data == null) {
            return null;
        }
        Account account = FirestoreMappers.account(doc.getId(), data);
        if (account == null) {
            return null;
        }
        cache.put(account.getNumber(), account);
        Instant opened = FirestoreMappers.instant(data.get("openedAt"));
        return new Stored(account, opened == null ? 0 : opened.toEpochMilli());
    }

    @NonNull
    private static List<Account> ordered(@NonNull List<Stored> items) {
        List<Stored> sorted = new ArrayList<>(items);
        Collections.sort(sorted, (a, b) -> {
            int byType = a.account.getType().compareTo(b.account.getType());
            return byType != 0 ? byType : Long.compare(a.openedAtMillis, b.openedAtMillis);
        });
        List<Account> result = new ArrayList<>();
        for (Stored item : sorted) {
            result.add(item.account);
        }
        return result;
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Account>>> getAccounts(@NonNull String ownerUid) {
        Query query = db.collection(FirestoreMappers.ACCOUNTS).whereEqualTo("ownerUid", ownerUid);
        return Transformations.map(new FirestoreQueryLiveData<Stored>(query, this::stored, null),
                resource -> FirestoreQueryLiveData.map(resource, FirebaseAccountRepository::ordered));
    }

    @NonNull
    @Override
    public LiveData<Resource<Account>> getAccount(@NonNull String accountNumber) {
        return new FirestoreDocLiveData<Account>(db.collection(FirestoreMappers.ACCOUNTS).document(accountNumber),
                (id, data) -> {
                    Account account = data == null ? null : FirestoreMappers.account(id, data);
                    if (account != null) {
                        cache.put(id, account);
                    }
                    return account;
                }, NOT_FOUND, null);
    }

    @NonNull
    @Override
    public LiveData<List<Account>> accountsLive() {
        FirestoreQueryLiveData<Stored> all = new FirestoreQueryLiveData<>(db.collection(FirestoreMappers.ACCOUNTS),
                this::stored, null);
        return Transformations.map(all, resource -> resource.data == null
                ? Collections.<Account>emptyList() : ordered(resource.data));
    }

    @Nullable
    @Override
    public Account findAccountNow(@NonNull String accountNumber) {
        if (!FirebaseEnv.isMainThread()) {
            try {
                DocumentSnapshot doc = FirebaseEnv.await(
                        db.collection(FirestoreMappers.ACCOUNTS).document(accountNumber).get());
                Stored found = doc.exists() ? stored(doc) : null;
                if (found == null) {
                    cache.remove(accountNumber);
                }
                return found == null ? null : found.account;
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được tài khoản, dùng bộ nhớ đệm", e);
            }
        }
        return cache.get(accountNumber);
    }

    @NonNull
    @Override
    public List<Account> findAccountsByOwner(@NonNull String ownerUid) {
        if (!FirebaseEnv.isMainThread()) {
            try {
                return fetch(db.collection(FirestoreMappers.ACCOUNTS).whereEqualTo("ownerUid", ownerUid));
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được tài khoản của khách, dùng bộ nhớ đệm", e);
            }
        }
        List<Account> result = new ArrayList<>();
        for (Account account : cache.values()) {
            if (account.getOwnerUid().equals(ownerUid)) {
                result.add(account);
            }
        }
        Collections.sort(result, (a, b) -> a.getType() != b.getType() ? a.getType().compareTo(b.getType())
                : a.getNumber().compareTo(b.getNumber()));
        return result;
    }

    @NonNull
    @Override
    public List<Account> getAllAccountsNow() {
        if (!FirebaseEnv.isMainThread()) {
            try {
                return fetch(db.collection(FirestoreMappers.ACCOUNTS));
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được danh sách tài khoản, dùng bộ nhớ đệm", e);
            }
        }
        return new ArrayList<>(cache.values());
    }

    @NonNull
    private List<Account> fetch(@NonNull Query query) {
        QuerySnapshot snapshot = FirebaseEnv.await(query.get());
        List<Stored> items = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            Stored item = stored(doc);
            if (item != null) {
                items.add(item);
            }
        }
        return ordered(items);
    }

    /**
     * Ghi accounts/{số} và accountDirectory/{số} trong cùng một batch. Trả false nếu số đã tồn tại. Chỉ cán bộ làm
     * được (Security Rules); lỗi mạng hoặc quyền ném {@link FirebaseDataException}.
     */
    @Override
    public boolean createAccount(@NonNull Account account) {
        DocumentSnapshot existing = FirebaseEnv.await(
                db.collection(FirestoreMappers.ACCOUNTS).document(account.getNumber()).get());
        if (existing.exists()) {
            return false;
        }
        DocumentSnapshot owner = FirebaseEnv.await(
                db.collection(FirestoreMappers.USERS).document(account.getOwnerUid()).get());
        WriteBatch batch = db.batch();
        batch.set(db.collection(FirestoreMappers.ACCOUNTS).document(account.getNumber()),
                FirestoreMappers.accountDoc(account, clock.instant()));
        batch.set(db.collection(FirestoreMappers.ACCOUNT_DIRECTORY).document(account.getNumber()),
                FirestoreMappers.directoryDoc(directoryNameOf(owner), account.getType(), account.getStatus(), "MAV"));
        FirebaseEnv.await(batch.commit());
        cache.put(account.getNumber(), account);
        return true;
    }

    /** Đổi status ở accounts và accountDirectory trong một batch để tra cứu người nhận luôn khớp trạng thái thật. */
    @Override
    public boolean updateStatus(@NonNull String accountNumber, @NonNull AccountStatus status) {
        DocumentSnapshot existing = FirebaseEnv.await(
                db.collection(FirestoreMappers.ACCOUNTS).document(accountNumber).get());
        if (!existing.exists()) {
            return false;
        }
        WriteBatch batch = db.batch();
        batch.update(db.collection(FirestoreMappers.ACCOUNTS).document(accountNumber), "status", status.name());
        batch.update(db.collection(FirestoreMappers.ACCOUNT_DIRECTORY).document(accountNumber), "status",
                status.name());
        FirebaseEnv.await(batch.commit());
        Account cached = cache.get(accountNumber);
        if (cached != null) {
            cache.put(accountNumber, cached.withStatus(status));
        }
        return true;
    }

    /** Tên hiển thị khi tra cứu người nhận: IN HOA không dấu, như ngân hàng thật ("PHAM NGOC ANH"). */
    @NonNull
    static String directoryNameOf(@NonNull DocumentSnapshot owner) {
        return directoryNameOf(owner.getData());
    }

    /** Tên hiển thị ở accountDirectory: họ tên không dấu, viết hoa. */
    @NonNull
    static String directoryNameOf(@Nullable Map<String, Object> ownerData) {
        String fullName = ownerData == null ? "" : FirestoreMappers.str(ownerData, "fullName");
        return TextNormalizer.removeDiacritics(fullName).toUpperCase(Locale.ROOT);
    }

    @Override
    public void saveInstallments(@NonNull String accountNumber, @NonNull List<Installment> installments) {
        for (int from = 0; from < installments.size(); from += BATCH_LIMIT) {
            WriteBatch batch = db.batch();
            for (Installment installment : installments.subList(from,
                    Math.min(installments.size(), from + BATCH_LIMIT))) {
                batch.set(db.collection(FirestoreMappers.ACCOUNTS).document(accountNumber)
                                .collection(FirestoreMappers.INSTALLMENTS).document(String.valueOf(installment.getNo())),
                        FirestoreMappers.installmentDoc(installment));
            }
            FirebaseEnv.await(batch.commit());
        }
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Installment>>> getInstallments(@NonNull String accountNumber) {
        Query query = db.collection(FirestoreMappers.ACCOUNTS).document(accountNumber)
                .collection(FirestoreMappers.INSTALLMENTS);
        return Transformations.map(new FirestoreQueryLiveData<Installment>(query,
                        doc -> doc.getData() == null ? null : FirestoreMappers.installment(doc.getData()), null),
                resource -> FirestoreQueryLiveData.map(resource, items -> {
                    List<Installment> sorted = new ArrayList<>(items);
                    Collections.sort(sorted, (a, b) -> Integer.compare(a.getNo(), b.getNo()));
                    return sorted;
                }));
    }
}
