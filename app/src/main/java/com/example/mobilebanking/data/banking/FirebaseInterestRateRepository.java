package com.example.mobilebanking.data.banking;

import com.example.mobilebanking.data.firebase.FirebaseDataException;
import com.example.mobilebanking.data.firebase.FirebaseEnv;
import com.example.mobilebanking.data.firebase.FirestoreMappers;
import com.example.mobilebanking.data.firebase.FirestoreQueryLiveData;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.Transformations;

import com.example.mobilebanking.domain.model.banking.InterestRate;
import com.example.mobilebanking.domain.repository.banking.InterestRateRepository;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * interestRates/{kỳ hạn tháng} (B6); kỳ hạn 0 là lãi suất không kỳ hạn. Cán bộ chỉnh, mỗi lần chỉnh use case ghi
 * audit log. Chỉ sửa được kỳ hạn đã có.
 */
public class FirebaseInterestRateRepository implements InterestRateRepository {

    private static final String TAG = "FirebaseRates";

    private final FirebaseFirestore db;
    private final Map<Integer, InterestRate> cache = new ConcurrentHashMap<>();
    private final LiveData<List<InterestRate>> live;

    public FirebaseInterestRateRepository(@NonNull FirebaseFirestore db) {
        this.db = db;
        FirestoreQueryLiveData<InterestRate> source = new FirestoreQueryLiveData<>(
                db.collection(FirestoreMappers.INTEREST_RATES),
                doc -> doc.getData() == null ? null : FirestoreMappers.interestRate(doc.getData()), this::remember);
        this.live = Transformations.map(source, resource -> resource.data == null
                ? Collections.<InterestRate>emptyList() : sorted(resource.data));
    }

    private void remember(@NonNull List<InterestRate> rates) {
        cache.clear();
        for (InterestRate rate : rates) {
            cache.put(rate.getTermMonths(), rate);
        }
    }

    @NonNull
    private static List<InterestRate> sorted(@NonNull List<InterestRate> rates) {
        List<InterestRate> copy = new ArrayList<>(rates);
        Collections.sort(copy, (a, b) -> Integer.compare(a.getTermMonths(), b.getTermMonths()));
        return copy;
    }

    @NonNull
    @Override
    public LiveData<List<InterestRate>> ratesLive() {
        return live;
    }

    @NonNull
    @Override
    public List<InterestRate> getRates() {
        if (!FirebaseEnv.isMainThread()) {
            try {
                QuerySnapshot snapshot = FirebaseEnv.await(db.collection(FirestoreMappers.INTEREST_RATES).get());
                List<InterestRate> fresh = new ArrayList<>();
                for (DocumentSnapshot doc : snapshot.getDocuments()) {
                    InterestRate rate = doc.getData() == null ? null : FirestoreMappers.interestRate(doc.getData());
                    if (rate != null) {
                        fresh.add(rate);
                    }
                }
                remember(fresh);
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được lãi suất, dùng bộ nhớ đệm", e);
            }
        }
        return sorted(new ArrayList<>(cache.values()));
    }

    @Nullable
    @Override
    public InterestRate find(int termMonths) {
        if (!FirebaseEnv.isMainThread()) {
            try {
                DocumentSnapshot doc = FirebaseEnv.await(db.collection(FirestoreMappers.INTEREST_RATES)
                        .document(String.valueOf(termMonths)).get());
                InterestRate rate = doc.exists() && doc.getData() != null
                        ? FirestoreMappers.interestRate(doc.getData()) : null;
                if (rate != null) {
                    cache.put(termMonths, rate);
                } else {
                    cache.remove(termMonths);
                }
                return rate;
            } catch (FirebaseDataException e) {
                Log.w(TAG, "Không đọc được lãi suất, dùng bộ nhớ đệm", e);
            }
        }
        return cache.get(termMonths);
    }

    @Override
    public boolean update(int termMonths, double annualRatePercent, @NonNull String updatedBy, @NonNull Instant at) {
        InterestRate current = find(termMonths);
        if (current == null) {
            return false;
        }
        Map<String, Object> changes = new LinkedHashMap<>();
        changes.put("annualRate", annualRatePercent);
        changes.put("updatedBy", updatedBy);
        changes.put("updatedAt", FirestoreMappers.timestamp(at));
        FirebaseEnv.await(db.collection(FirestoreMappers.INTEREST_RATES).document(String.valueOf(termMonths))
                .update(changes));
        cache.put(termMonths, new InterestRate(termMonths, annualRatePercent, updatedBy, at));
        return true;
    }
}
