package com.example.mobilebanking.domain.rules.banking;

import com.example.mobilebanking.domain.model.banking.Statement;
import com.example.mobilebanking.domain.model.banking.Transaction;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.mobilebanking.domain.model.banking.DateUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Dựng sao kê (Java thuần): từ giao dịch SUCCESS của một tài khoản tính số dư đầu kỳ, số dư cuối kỳ, tổng thu, tổng chi
 * và các dòng. Số dư sau mỗi dòng lấy từ {@code toBalanceAfter} (dòng vào) hoặc {@code fromBalanceAfter} (dòng ra) khi
 * có; dòng nào thiếu thì suy ngược từ số dư hiện tại của tài khoản. Nhờ vậy sao kê luôn khớp:
 * số dư đầu + tổng thu - tổng chi = số dư cuối. Dòng chi gồm cả phí. Giao dịch ở hai phía của một lần chuyển nội bộ
 * xuất hiện ở sao kê của tài khoản tương ứng (dòng ra ở bên gửi, dòng vào ở bên nhận).
 */
public final class StatementBuilder {

    private StatementBuilder() {
    }

    /**
     * @param accountNumber  tài khoản cần sao kê
     * @param currentBalance số dư hiện tại (mốc để suy các số dư còn thiếu)
     * @param transactions   mọi giao dịch (có thể của nhiều tài khoản; chỉ lấy dòng của {@code accountNumber})
     * @param from           ngày đầu kỳ (gồm)
     * @param to             ngày cuối kỳ (gồm)
     */
    @NonNull
    public static Statement build(@NonNull String accountNumber, long currentBalance,
                                  @NonNull List<Transaction> transactions, @NonNull LocalDate from,
                                  @NonNull LocalDate to) {
        List<Transaction> rows = new ArrayList<>();
        for (Transaction transaction : transactions) {
            if (transaction.getAccountNumber().equals(accountNumber)
                    && transaction.getStatus() == Transaction.Status.SUCCESS) {
                rows.add(transaction);
            }
        }
        rows.sort(Comparator.comparing(Transaction::getCreatedAt).thenComparing(Transaction::getId));

        int n = rows.size();
        long[] signed = new long[n];
        long[] after = new long[n];
        for (int i = 0; i < n; i++) {
            Transaction row = rows.get(i);
            signed[i] = row.getDirection() == Transaction.Direction.IN ? row.getAmount()
                    : -Math.addExact(row.getAmount(), row.getFee());
        }
        // Suy ngược từ số dư hiện tại; dòng có số dư lưu sẵn thì dùng số đó
        long next = currentBalance;
        for (int i = n - 1; i >= 0; i--) {
            Long stored = storedBalance(rows.get(i));
            after[i] = stored != null ? stored : next;
            next = after[i] - signed[i];
        }
        long before0 = n > 0 ? after[0] - signed[0] : currentBalance;

        int lastBefore = -1;
        int lastInOrBefore = -1;
        List<Statement.Line> lines = new ArrayList<>();
        long income = 0;
        long expense = 0;
        for (int i = 0; i < n; i++) {
            Transaction row = rows.get(i);
            LocalDate day = DateUtils.toLocalDate(row.getCreatedAt());
            if (day.isBefore(from)) {
                lastBefore = i;
            }
            if (!day.isAfter(to)) {
                lastInOrBefore = i;
            }
            if (day.isBefore(from) || day.isAfter(to)) {
                continue;
            }
            boolean incoming = row.getDirection() == Transaction.Direction.IN;
            long amount = Math.abs(signed[i]);
            if (incoming) {
                income = Math.addExact(income, amount);
            } else {
                expense = Math.addExact(expense, amount);
            }
            lines.add(new Statement.Line(row.getCreatedAt(), row.getDescription(), amount, incoming, after[i],
                    row.getRefCode()));
        }
        long opening = lastBefore >= 0 ? after[lastBefore] : before0;
        long closing = lastInOrBefore >= 0 ? after[lastInOrBefore] : before0;
        return new Statement(accountNumber, from, to, opening, closing, income, expense, lines);
    }

    @Nullable
    private static Long storedBalance(Transaction row) {
        return row.getDirection() == Transaction.Direction.IN ? row.getToBalanceAfter() : row.getFromBalanceAfter();
    }
}
