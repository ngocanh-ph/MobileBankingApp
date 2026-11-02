package com.example.mobilebanking.domain.usecase.officer;

import com.example.mobilebanking.domain.model.officer.AuditAction;
import com.example.mobilebanking.domain.model.officer.OfficerError;
import com.example.mobilebanking.domain.model.officer.OfficerResult;
import com.example.mobilebanking.domain.repository.officer.AuditLogRepository;
import com.example.mobilebanking.domain.rules.identity.AuditTrail;
import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.banking.Account;
import com.example.mobilebanking.domain.model.banking.AccountStatus;
import com.example.mobilebanking.domain.model.banking.AccountType;
import com.example.mobilebanking.domain.model.banking.InterestRate;
import com.example.mobilebanking.domain.model.banking.Notification;
import com.example.mobilebanking.domain.model.identity.User;
import com.example.mobilebanking.domain.repository.banking.AccountRepository;
import com.example.mobilebanking.domain.repository.banking.InterestRateRepository;
import com.example.mobilebanking.domain.repository.banking.TransferLedger;
import com.example.mobilebanking.domain.rules.identity.RoleGuard;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Cán bộ chỉnh lãi suất tiết kiệm (màn "Lãi suất tiết kiệm" lưu một lần cho cả bảng kỳ hạn). Mỗi kỳ hạn đổi ghi một audit
 * log UPDATE_INTEREST_RATE kèm giá trị trước và sau, và mỗi khách đang có sổ tiết kiệm nhận một thông báo RATE_CHANGED.
 * Lãi suất mới chỉ áp cho sổ mở SAU khi lưu: sổ đang gửi đã chốt lãi suất trong {@link Account#getAnnualRatePercent()}
 * lúc mở nên không bị đụng tới.
 */
public class UpdateInterestRateUseCase {

    public static final double MAX_RATE_PERCENT = 20;

    private final InterestRateRepository rates;
    private final AccountRepository accounts;
    private final TransferLedger ledger;
    private final AuditTrail audit;
    private final Clock clock;

    public UpdateInterestRateUseCase(@NonNull InterestRateRepository rates, @NonNull AuditLogRepository auditLogs,
                                     @NonNull AccountRepository accounts, @NonNull TransferLedger ledger,
                                     @NonNull Clock clock) {
        this.rates = rates;
        this.accounts = accounts;
        this.ledger = ledger;
        this.audit = new AuditTrail(auditLogs, clock);
        this.clock = clock;
    }

    /** Chỉnh một kỳ hạn. */
    @NonNull
    public OfficerResult<InterestRate> execute(@NonNull User actor, int termMonths, double annualRatePercent) {
        OfficerResult<List<InterestRate>> result = executeAll(actor,
                Collections.singletonMap(termMonths, annualRatePercent));
        if (!result.isSuccess()) {
            return OfficerResult.fail(result.getError());
        }
        return OfficerResult.ok(rates.find(termMonths));
    }

    /**
     * Lưu cả bảng lãi suất: kiểm tra hết trước, có lỗi thì không đổi gì. Chỉ các kỳ hạn có giá trị khác hiện tại mới
     * được ghi; trả về danh sách kỳ hạn đã đổi (rỗng nếu không có gì khác, khi đó không ghi audit và không thông báo).
     */
    @NonNull
    public OfficerResult<List<InterestRate>> executeAll(@NonNull User actor,
                                                        @NonNull Map<Integer, Double> newRates) {
        if (!RoleGuard.canAccessOfficer(actor)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        Map<Integer, InterestRate> changed = new TreeMap<>();
        for (Map.Entry<Integer, Double> entry : newRates.entrySet()) {
            double value = entry.getValue();
            if (Double.isNaN(value) || value <= 0 || value > MAX_RATE_PERCENT) {
                return OfficerResult.fail(OfficerError.INVALID_RATE);
            }
            InterestRate old = rates.find(entry.getKey());
            if (old == null) {
                return OfficerResult.fail(OfficerError.RATE_NOT_FOUND);
            }
            if (Double.compare(old.getAnnualRatePercent(), value) != 0) {
                changed.put(entry.getKey(), old);
            }
        }
        List<InterestRate> applied = new ArrayList<>();
        Map<Integer, Double> appliedNew = new TreeMap<>();
        Instant now = clock.instant();
        for (Map.Entry<Integer, InterestRate> entry : changed.entrySet()) {
            int term = entry.getKey();
            double value = newRates.get(term);
            if (!rates.update(term, value, actor.getId(), now)) {
                return OfficerResult.fail(OfficerError.RATE_NOT_FOUND);
            }
            Map<String, String> before = new LinkedHashMap<>();
            before.put("annualRatePercent", Double.toString(entry.getValue().getAnnualRatePercent()));
            Map<String, String> after = new LinkedHashMap<>();
            after.put("annualRatePercent", Double.toString(value));
            audit.record(actor.getId(), AuditAction.UPDATE_INTEREST_RATE, Integer.toString(term), before, after);
            applied.add(rates.find(term));
            appliedNew.put(term, value);
        }
        if (!applied.isEmpty()) {
            notifySavers(changed, appliedNew, now);
        }
        return OfficerResult.ok(applied);
    }

    /** Mỗi khách có sổ tiết kiệm đang hoạt động nhận một thông báo RATE_CHANGED liệt kê các kỳ hạn đổi. */
    private void notifySavers(@NonNull Map<Integer, InterestRate> old, @NonNull Map<Integer, Double> now,
                              @NonNull Instant at) {
        Set<String> owners = new LinkedHashSet<>();
        for (Account account : accounts.getAllAccountsNow()) {
            if (account.getType() == AccountType.SAVING && account.getStatus() == AccountStatus.ACTIVE) {
                owners.add(account.getOwnerUid());
            }
        }
        StringBuilder body = new StringBuilder();
        for (Map.Entry<Integer, Double> entry : now.entrySet()) {
            if (body.length() > 0) {
                body.append("; ");
            }
            int term = entry.getKey();
            body.append(term == 0 ? "Không kỳ hạn" : term + " tháng").append(": ")
                    .append(percent(old.get(term).getAnnualRatePercent())).append(" → ")
                    .append(percent(entry.getValue())).append("%/năm");
        }
        body.append(". Sổ đang gửi giữ lãi suất đã chốt.");
        String id = "ntf-rate-" + at.toEpochMilli();
        for (String owner : owners) {
            ledger.addNotification(owner, new Notification(id, Notification.Type.RATE_CHANGED,
                    "Lãi suất tiết kiệm thay đổi", body.toString(), at, false, null));
        }
    }

    /** "5,2" (dấu phẩy thập phân kiểu Việt Nam), bỏ phần lẻ .0. */
    @NonNull
    private static String percent(double value) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(new Locale("vi", "VN"))).format(value);
    }
}
