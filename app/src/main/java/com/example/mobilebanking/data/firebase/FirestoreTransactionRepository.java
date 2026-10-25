package com.example.mobilebanking.data.firebase;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.core.Resource;
import com.example.mobilebanking.domain.model.MonthlySummary;
import com.example.mobilebanking.domain.model.Transaction;
import com.example.mobilebanking.domain.repository.TransactionRepository;
import com.example.mobilebanking.domain.stats.StatsUseCase;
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

/**
 * Lịch sử giao dịch đọc từ transactions/{txnId} (B4) qua {@code accountIds array-contains}: mỗi document khai ra một dòng
 * cho mỗi tài khoản của người xem (xem {@link TransactionDocs#lines}). Chỉ dùng điều kiện array-contains, sắp xếp và cắt
 * {@code limit} ở phía máy khách nên KHÔNG cần tạo index tổng hợp trên console (đổi lại đọc cả lịch sử của tài khoản mỗi
 * lần; xem BACKLOG về phân trang).
 */
public class FirestoreTransactionRepository implements TransactionRepository {

    private static final String TAG = "FirestoreHistory";
    /** Firestore giới hạn array-contains-any ở 10 giá trị; một khách có không quá 10 tài khoản. */
    private static final int MAX_ACCOUNTS_PER_QUERY = 10;

    private static final Comparator<Transaction> NEWEST_FIRST = Comparator.comparing(Transaction::getCreatedAt)
            .reversed().thenComparing(Transaction::getId, Comparator.reverseOrder());

    private final FirebaseFirestore db;
    private final StatsUseCase stats;
    private final Set<Transaction> cache = new HashSet<>();

    public FirestoreTransactionRepository(@NonNull FirebaseFirestore db, @NonNull StatsUseCase stats) {
        this.db = db;
        this.stats = stats;
    }

    @NonNull
    private Query queryFor(@NonNull Collection<String> accountNumbers) {
        List<String> limited = new ArrayList<>(accountNumbers);
        if (limited.size() > MAX_ACCOUNTS_PER_QUERY) {
            limited = limited.subList(0, MAX_ACCOUNTS_PER_QUERY);
        }
        return limited.size() == 1
                ? db.collection(TransactionDocs.COLLECTION).whereArrayContains("accountIds", limited.get(0))
                : db.collection(TransactionDocs.COLLECTION).whereArrayContainsAny("accountIds", limited);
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
        Set<String> wanted = new HashSet<>(accountNumbers);
        FirestoreQueryLiveData<List<Transaction>> source = new FirestoreQueryLiveData<>(queryFor(accountNumbers),
                doc -> linesOf(doc, wanted), null);
        return Transformations.map(source, resource -> FirestoreQueryLiveData.map(resource, docs -> {
            List<Transaction> all = new ArrayList<>();
            for (List<Transaction> lines : docs) {
                all.addAll(lines);
            }
            all.sort(NEWEST_FIRST);
            synchronized (cache) {
                cache.clear();
                cache.addAll(all);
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
        if (!FirebaseEnv.isMainThread() && !wanted.isEmpty()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(queryFor(accountNumbers).get());
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    result.addAll(linesOf(doc, wanted));
                }
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được lịch sử giao dịch, dùng bộ nhớ đệm", e);
                synchronized (cache) {
                    for (Transaction line : cache) {
                        if (wanted.contains(line.getAccountNumber())) {
                            result.add(line);
                        }
                    }
                }
            }
        } else {
            synchronized (cache) {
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
