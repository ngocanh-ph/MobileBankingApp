package com.example.mobilebanking.domain.usecase;

import androidx.annotation.NonNull;

import com.example.mobilebanking.domain.model.AuditAction;
import com.example.mobilebanking.domain.model.InterestRate;
import com.example.mobilebanking.domain.model.User;
import com.example.mobilebanking.domain.repository.AuditLogRepository;
import com.example.mobilebanking.domain.repository.InterestRateRepository;
import com.example.mobilebanking.domain.rules.RoleGuard;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

/** Cán bộ chỉnh lãi suất tiết kiệm của một kỳ hạn; ghi audit log UPDATE_INTEREST_RATE kèm giá trị trước và sau. */
public class UpdateInterestRateUseCase {

    public static final double MAX_RATE_PERCENT = 20;

    private final InterestRateRepository rates;
    private final AuditTrail audit;
    private final Clock clock;

    public UpdateInterestRateUseCase(@NonNull InterestRateRepository rates, @NonNull AuditLogRepository auditLogs,
                                     @NonNull Clock clock) {
        this.rates = rates;
        this.audit = new AuditTrail(auditLogs, clock);
        this.clock = clock;
    }

    @NonNull
    public OfficerResult<InterestRate> execute(@NonNull User actor, int termMonths, double annualRatePercent) {
        if (!RoleGuard.canAccessOfficer(actor)) {
            return OfficerResult.fail(OfficerError.FORBIDDEN);
        }
        if (Double.isNaN(annualRatePercent) || annualRatePercent <= 0 || annualRatePercent > MAX_RATE_PERCENT) {
            return OfficerResult.fail(OfficerError.INVALID_RATE);
        }
        InterestRate old = rates.find(termMonths);
        if (old == null || !rates.update(termMonths, annualRatePercent, actor.getId(), clock.instant())) {
            return OfficerResult.fail(OfficerError.RATE_NOT_FOUND);
        }
        Map<String, String> before = new LinkedHashMap<>();
        before.put("annualRatePercent", Double.toString(old.getAnnualRatePercent()));
        Map<String, String> after = new LinkedHashMap<>();
        after.put("annualRatePercent", Double.toString(annualRatePercent));
        audit.record(actor.getId(), AuditAction.UPDATE_INTEREST_RATE, Integer.toString(termMonths), before, after);
        return OfficerResult.ok(rates.find(termMonths));
    }
}
