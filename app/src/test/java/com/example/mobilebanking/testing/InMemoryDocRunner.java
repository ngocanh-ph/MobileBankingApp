package com.example.mobilebanking.testing;

import com.example.mobilebanking.data.firebase.DocRunner;
import com.example.mobilebanking.data.firebase.DocStore;
import com.example.mobilebanking.domain.repository.banking.LedgerUnavailableException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Firestore giả trong bộ nhớ cho unit test, mô phỏng đúng các ràng buộc của {@code runTransaction} phía client:
 * <ul>
 *   <li>optimistic concurrency: nếu một document đã đọc bị ai đó sửa trước khi commit thì giao dịch bị CHẠY LẠI;</li>
 *   <li>mọi lần đọc phải trước lần ghi đầu tiên;</li>
 *   <li>{@code set} lên document đã tồn tại mà giao dịch chưa đọc là lỗi lập trình (ghi đè mù), {@code update} lên document
 *   chưa có cũng vậy;</li>
 *   <li>quá {@value #MAX_ATTEMPTS} lần thử lại thì thất bại như Firestore (LedgerUnavailableException).</li>
 * </ul>
 * Có hai móc để tạo tranh chấp: {@link #forcedConflicts} và {@link #beforeCommit} (mô phỏng "thiết bị khác" commit chen vào
 * giữa lúc đọc và lúc commit).
 */
public final class InMemoryDocRunner implements DocRunner {

    static final int MAX_ATTEMPTS = 5;

    private final Map<String, Map<String, Object>> docs = new TreeMap<>();
    private final Map<String, Integer> versions = new HashMap<>();

    /** Số lần tới giả lập tranh chấp (mỗi lần: bỏ kết quả giao dịch và chạy lại). */
    public int forcedConflicts;
    /** Tổng số lần {@code work} được chạy (kể cả chạy lại). */
    public int attempts;
    /** Chạy sau khi {@code work} xong và trước khi kiểm tra tranh chấp, chỉ một lần (hook tự xóa). */
    public Runnable beforeCommit;
    /** Tên các document đã ghi theo thứ tự commit gần nhất (để test kiểm tra tính nguyên tử). */
    public final List<String> lastCommittedPaths = new ArrayList<>();

    /** Một lệnh ghi của lần commit gần nhất: "set" (cả document) hoặc "update" (một số trường). */
    public static final class Write {
        public final String op;
        public final String path;
        public final Map<String, Object> data;

        Write(String op, String path, Map<String, Object> data) {
            this.op = op;
            this.path = path;
            this.data = data;
        }
    }

    /** Các lệnh ghi của lần commit gần nhất, theo thứ tự (set rồi update), để xuất fixture cho test Security Rules. */
    public final List<Write> lastWrites = new ArrayList<>();

    private final class Tx implements DocStore {
        private final Map<String, Integer> readVersions = new HashMap<>();
        private final Map<String, Map<String, Object>> pendingSets = new LinkedHashMap<>();
        private final Map<String, Map<String, Object>> pendingUpdates = new LinkedHashMap<>();
        private boolean wrote;

        @Override
        public Map<String, Object> get(String path) {
            if (wrote) {
                throw new IllegalStateException("Firestore cấm đọc sau khi đã ghi: " + path);
            }
            readVersions.put(path, versions.getOrDefault(path, 0));
            return copyOf(docs.get(path));
        }

        @Override
        public void set(String path, Map<String, Object> data) {
            if (docs.containsKey(path) && !readVersions.containsKey(path)) {
                throw new AssertionError("set() ghi đè mù lên document đã tồn tại mà giao dịch chưa đọc: " + path);
            }
            wrote = true;
            pendingSets.put(path, copyOf(data));
            pendingUpdates.remove(path);
        }

        @Override
        public void update(String path, Map<String, Object> changes) {
            if (!docs.containsKey(path) && !pendingSets.containsKey(path)) {
                throw new AssertionError("update() lên document chưa tồn tại: " + path);
            }
            wrote = true;
            Map<String, Object> merged = pendingUpdates.get(path);
            if (merged == null) {
                merged = new LinkedHashMap<>();
                pendingUpdates.put(path, merged);
            }
            merged.putAll(copyOf(changes));
        }

        boolean conflicts() {
            for (Map.Entry<String, Integer> read : readVersions.entrySet()) {
                if (versions.getOrDefault(read.getKey(), 0) != read.getValue()) {
                    return true;
                }
            }
            return false;
        }

        void commit() {
            lastCommittedPaths.clear();
            lastWrites.clear();
            for (Map.Entry<String, Map<String, Object>> entry : pendingSets.entrySet()) {
                docs.put(entry.getKey(), entry.getValue());
                lastWrites.add(new Write("set", entry.getKey(), copyOf(entry.getValue())));
                bump(entry.getKey());
            }
            for (Map.Entry<String, Map<String, Object>> entry : pendingUpdates.entrySet()) {
                Map<String, Object> target = docs.get(entry.getKey());
                if (target == null) {
                    throw new AssertionError("update() lên document chưa tồn tại: " + entry.getKey());
                }
                target.putAll(entry.getValue());
                lastWrites.add(new Write("update", entry.getKey(), copyOf(entry.getValue())));
                bump(entry.getKey());
            }
        }

        private void bump(String path) {
            versions.merge(path, 1, Integer::sum);
            lastCommittedPaths.add(path);
        }
    }

    @Override
    public synchronized <T> T run(Function<DocStore, T> work) {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            attempts++;
            Tx tx = new Tx();
            T result = work.apply(tx);
            if (beforeCommit != null) {
                Runnable hook = beforeCommit;
                beforeCommit = null;
                hook.run();
            }
            if (forcedConflicts > 0) {
                forcedConflicts--;
                continue;
            }
            if (tx.conflicts()) {
                continue;
            }
            tx.commit();
            return result;
        }
        throw new LedgerUnavailableException(new IllegalStateException("Quá số lần thử lại giao dịch"));
    }

    @Override
    public synchronized Map<String, Object> read(String path) {
        return copyOf(docs.get(path));
    }

    @Override
    public synchronized List<Entry> list(String collectionPath) {
        List<Entry> entries = new ArrayList<>();
        String prefix = collectionPath + "/";
        for (Map.Entry<String, Map<String, Object>> doc : docs.entrySet()) {
            String path = doc.getKey();
            if (path.startsWith(prefix) && path.indexOf('/', prefix.length()) < 0) {
                entries.add(new Entry(path.substring(prefix.length()), copyOf(doc.getValue())));
            }
        }
        return entries;
    }

    // ---- Tiện ích cho test ----

    /** Ghi thẳng một document (dữ liệu ban đầu, hoặc "thiết bị khác" ghi chen vào), tăng phiên bản. */
    public synchronized void put(String path, Map<String, Object> data) {
        docs.put(path, copyOf(data));
        versions.merge(path, 1, Integer::sum);
    }

    public synchronized Map<String, Object> doc(String path) {
        return copyOf(docs.get(path));
    }

    /** Bản sao toàn bộ document hiện có, theo đường dẫn tăng dần. */
    public synchronized Map<String, Map<String, Object>> snapshot() {
        Map<String, Map<String, Object>> copy = new TreeMap<>();
        for (Map.Entry<String, Map<String, Object>> entry : docs.entrySet()) {
            copy.put(entry.getKey(), copyOf(entry.getValue()));
        }
        return copy;
    }

    public synchronized boolean exists(String path) {
        return docs.containsKey(path);
    }

    /** Số document có đường dẫn bắt đầu bằng {@code prefix}. */
    public synchronized int count(String prefix) {
        int count = 0;
        for (String path : docs.keySet()) {
            if (path.startsWith(prefix)) {
                count++;
            }
        }
        return count;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> copyOf(Map<String, Object> source) {
        if (source == null) {
            return null;
        }
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Map) {
                value = copyOf((Map<String, Object>) value);
            } else if (value instanceof List) {
                value = new ArrayList<>((List<Object>) value);
            }
            copy.put(entry.getKey(), value);
        }
        return copy;
    }
}
