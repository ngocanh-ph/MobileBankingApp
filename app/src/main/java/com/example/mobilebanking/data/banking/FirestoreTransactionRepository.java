package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreQueryLiveData;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.banking.MonthlySummary;
import com.example.mobilebanking.domain.model.banking.Transaction;
import com.example.mobilebanking.domain.repository.banking.TransactionRepository;
import com.example.mobilebanking.domain.usecase.banking.StatsUseCase;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Lịch sử giao dịch đọc từ transactions/{txnId} (B4). Security Rules chỉ cho đọc khi uid nằm trong
 * {@code participantUids}, và Rules không phải bộ lọc nên truy vấn BẮT BUỘC có điều kiện
 * {@code participantUids array-contains uid}; sau đó mỗi document được tách thành các dòng của từng tài khoản và lọc theo
 * số tài khoản ở phía máy khách. Vì chỉ có MỘT điều kiện array-contains nên không cần index tổng hợp trên console (đổi lại
 * đọc mọi giao dịch của người dùng mỗi lần; xem BACKLOG về phân trang).
 */
public class FirestoreTransactionRepository implements TransactionRepository {

    private static final String TAG = "FirestoreHistory";

    private static final Comparator<Transaction> NEWEST_FIRST = Comparator.comparing(Transaction::getCreatedAt)
            .reversed().thenComparing(Transaction::getId, Comparator.reverseOrder());

    private final FirebaseFirestore db;
    private final StatsUseCase stats;
    private final Supplier<String> currentUid;
    private final Object cacheLock = new Object();
    private List<Transaction> cache = new ArrayList<>();

    /** @param currentUid uid đang đăng nhập (phải trùng request.auth.uid); null nếu chưa đăng nhập */
    public FirestoreTransactionRepository(@NonNull FirebaseFirestore db, @NonNull StatsUseCase stats,
                                          @NonNull Supplier<String> currentUid) {
        this.db = db;
        this.stats = stats;
        this.currentUid = currentUid;
    }

    @Nullable
    private Query mine() {
        String uid = currentUid.get();
        return uid == null ? null
                : db.collection(TransactionDocs.COLLECTION).whereArrayContains("participantUids", uid);
    }

    @NonNull
    private static List<Transaction> linesOf(@NonNull DocumentSnapshot doc, @NonNull Set<String> wanted) {
        List<Transaction> result = new ArrayList<>();
        Map<String, Object> data = doc.getData();
        if (data == null) {
            return result;
        }
        for (Transaction line : TransactionDocs.lines(doc.getId(), data)) {
            if (wanted.contains(line.getAccountNumber())) {
                result.add(line);
            }
        }
        return result;
    }

    @NonNull
    private LiveData<Resource<List<Transaction>>> live(@NonNull Collection<String> accountNumbers) {
        Query query = mine();
        if (query == null) {
            return new MutableLiveData<>(Resource.<List<Transaction>>error("Chưa đăng nhập."));
        }
        Set<String> wanted = new HashSet<>(accountNumbers);
        FirestoreQueryLiveData<List<Transaction>> source = new FirestoreQueryLiveData<>(query,
                doc -> linesOf(doc, wanted), null);
        return Transformations.map(source, resource -> FirestoreQueryLiveData.map(resource, docs -> {
            List<Transaction> all = new ArrayList<>();
            for (List<Transaction> lines : docs) {
                all.addAll(lines);
            }
            all.sort(NEWEST_FIRST);
            synchronized (cacheLock) {
                cache = new ArrayList<>(all);
            }
            return all;
        }));
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Transaction>>> getRecentTransactions(@NonNull String accountNumber, int limit) {
        return Transformations.map(live(Collections.singleton(accountNumber)),
                resource -> FirestoreQueryLiveData.map(resource, all ->
                        all.size() > limit ? new ArrayList<>(all.subList(0, limit)) : all));
    }

    @NonNull
    @Override
    public LiveData<Resource<List<Transaction>>> getTransactionsOf(@NonNull Collection<String> accountNumbers) {
        return live(accountNumbers);
    }

    @NonNull
    @Override
    public List<Transaction> findTransactionsNow(@NonNull Collection<String> accountNumbers) {
        Set<String> wanted = new HashSet<>(accountNumbers);
        List<Transaction> result = new ArrayList<>();
        Query query = mine();
        boolean fresh = false;
        if (query != null && !FirebaseEnv.isMainThread() && !wanted.isEmpty()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(query.get());
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    result.addAll(linesOf(doc, wanted));
                }
                fresh = true;
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được lịch sử giao dịch, dùng bộ nhớ đệm", e);
            }
        }
        if (!fresh) {
            synchronized (cacheLock) {
                for (Transaction line : cache) {
                    if (wanted.contains(line.getAccountNumber())) {
                        result.add(line);
                    }
                }
            }
        }
        result.sort(NEWEST_FIRST);
        Collections.reverse(result); // cũ trước
        return result;
    }

    @NonNull
    @Override
    public LiveData<Resource<MonthlySummary>> getMonthlySummary(@NonNull String accountNumber) {
        return Transformations.map(live(Collections.singleton(accountNumber)),
                resource -> FirestoreQueryLiveData.map(resource, all ->
                        stats.monthSummary(Collections.singleton(accountNumber), all, stats.currentMonth())));
    }
}
