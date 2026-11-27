package com.example.mobilebanking.domain.service.history;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.common.DateUtils;
import com.example.mobilebanking.domain.model.transaction.Transaction;
import com.example.mobilebanking.domain.rules.TextNormalizer;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Lọc, tìm kiếm và nhóm theo ngày lịch sử giao dịch cho màn Lịch sử (Figma: chip Tất cả, Chuyển đi, Nhận, Hóa đơn).
 * Thuần Java. Mới nhất trước; tìm theo nội dung, mã tham chiếu hoặc số tiền (không phân biệt hoa thường và dấu).
 */
public final class TransactionHistory {

    /** Lọc theo loại. */
    public enum TypeFilter { ALL, OUTGOING, INCOMING, BILLS }

    /** Lọc theo khoảng thời gian. */
    public enum RangeFilter { ALL, LAST_7_DAYS, LAST_30_DAYS, THIS_MONTH }

    /** Các giao dịch của một ngày. */
    public static final class DayGroup {
        private final LocalDate date;
        private final List<Transaction> transactions;

        DayGroup(@NonNull LocalDate date, @NonNull List<Transaction> transactions) {
            this.date = date;
            this.transactions = Collections.unmodifiableList(transactions);
        }

        @NonNull
        public LocalDate getDate() {
            return date;
        }

        @NonNull
        public List<Transaction> getTransactions() {
            return transactions;
        }
    }

    private TransactionHistory() {
    }

    @NonNull
    public static List<Transaction> filter(@NonNull List<Transaction> all, @NonNull TypeFilter type,
                                           @NonNull RangeFilter range, @NonNull String query,
                                           @NonNull LocalDate today) {
        return filter(all, type, range, query, today, null);
    }

    /** Như trên, thêm lọc theo một tháng (giờ Việt Nam); {@code month} null thì không lọc theo tháng. */
    @NonNull
    public static List<Transaction> filter(@NonNull List<Transaction> all, @NonNull TypeFilter type,
                                           @NonNull RangeFilter range, @NonNull String query,
                                           @NonNull LocalDate today, @Nullable YearMonth month) {
        String needle = TextNormalizer.forSearch(query);
        List<Transaction> result = new ArrayList<>();
        for (Transaction transaction : all) {
            if (matchesType(transaction, type) && matchesRange(transaction, range, today)
                    && matchesMonth(transaction, month) && matchesQuery(transaction, needle)) {
                result.add(transaction);
            }
        }
        result.sort(Comparator.comparing(Transaction::getCreatedAt).reversed()
                .thenComparing(Transaction::getId, Comparator.reverseOrder()));
        return result;
    }

    /** Nhóm theo ngày (giờ Việt Nam), ngày mới nhất trước; đầu vào phải đã sắp mới nhất trước (như {@link #filter}). */
    @NonNull
    public static List<DayGroup> groupByDay(@NonNull List<Transaction> sortedNewestFirst) {
        List<DayGroup> groups = new ArrayList<>();
        LocalDate currentDay = null;
        List<Transaction> bucket = null;
        for (Transaction transaction : sortedNewestFirst) {
            LocalDate day = DateUtils.toLocalDate(transaction.getCreatedAt());
            if (!day.equals(currentDay)) {
                bucket = new ArrayList<>();
                groups.add(new DayGroup(day, bucket));
                currentDay = day;
            }
            bucket.add(transaction);
        }
        return groups;
    }

    private static boolean matchesType(Transaction transaction, TypeFilter type) {
        switch (type) {
            case OUTGOING:
                return transaction.getDirection() == Transaction.Direction.OUT;
            case INCOMING:
                return transaction.getDirection() == Transaction.Direction.IN;
            case BILLS:
                return transaction.getType() == Transaction.Type.BILL_PAYMENT;
            default:
                return true;
        }
    }

    private static boolean matchesRange(Transaction transaction, RangeFilter range, LocalDate today) {
        LocalDate day = DateUtils.toLocalDate(transaction.getCreatedAt());
        switch (range) {
            case LAST_7_DAYS:
                return !day.isBefore(today.minusDays(6)) && !day.isAfter(today);
            case LAST_30_DAYS:
                return !day.isBefore(today.minusDays(29)) && !day.isAfter(today);
            case THIS_MONTH:
                return day.getYear() == today.getYear() && day.getMonth() == today.getMonth();
            default:
                return true;
        }
    }

    private static boolean matchesMonth(Transaction transaction, @Nullable YearMonth month) {
        return month == null || YearMonth.from(DateUtils.toLocalDate(transaction.getCreatedAt())).equals(month);
    }

    private static boolean matchesQuery(Transaction transaction, String needle) {
        if (needle.isEmpty()) {
            return true;
        }
        String ref = transaction.getRefCode() == null ? "" : transaction.getRefCode();
        String haystack = TextNormalizer.forSearch(transaction.getDescription() + " " + ref + " "
                + transaction.getAmount());
        return haystack.contains(needle);
    }
}
