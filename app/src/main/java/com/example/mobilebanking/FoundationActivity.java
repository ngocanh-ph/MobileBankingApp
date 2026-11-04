package com.example.mobilebanking;

import androidx.activity.ComponentActivity;
import com.mavbank.domain.session.SessionRepository;
import com.mavbank.domain.security.SecurityGateway;
import com.mavbank.domain.banking.BankingRepository;
import com.mavbank.domain.banking.UserRepository;
import com.mavbank.domain.banking.MoneyCommandGateway;
import com.mavbank.domain.banking.UtilityCatalog;
import com.mavbank.domain.branches.BranchGateway;
import com.mavbank.domain.security.TransactionAuthPolicy;
import com.mavbank.domain.officer.OfficerRepository;
import dagger.hilt.android.AndroidEntryPoint;
import javax.inject.Inject;

@AndroidEntryPoint
public class FoundationActivity extends ComponentActivity {
    @Inject SessionRepository sessionRepository;
    @Inject SecurityGateway securityGateway;
    @Inject BankingRepository bankingRepository;
    @Inject UserRepository userRepository;
    @Inject MoneyCommandGateway moneyCommandGateway;
    @Inject UtilityCatalog utilityCatalog;
    @Inject BranchGateway branchGateway;
    @Inject TransactionAuthPolicy transactionAuthPolicy;
    @Inject OfficerRepository officerRepository;

    @Override protected void onCreate(android.os.Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppShellKt.attach(this, sessionRepository, securityGateway, bankingRepository, userRepository, moneyCommandGateway, utilityCatalog, branchGateway, transactionAuthPolicy, officerRepository);
    }
}
