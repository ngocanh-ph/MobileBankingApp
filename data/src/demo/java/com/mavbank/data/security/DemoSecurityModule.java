package com.mavbank.data.security;

import com.mavbank.domain.security.SecurityGateway;
import com.mavbank.domain.security.TransactionAuthPolicy;
import com.mavbank.domain.security.FixedTransactionAuthPolicy;
import com.mavbank.data.officer.DemoOfficerRepository;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module @InstallIn(SingletonComponent.class)
public final class DemoSecurityModule {
    @Provides @Singleton public static SecurityGateway security(DemoOfficerRepository officers) { return new DemoSecurityGateway(officers); }
    @Provides @Singleton public static TransactionAuthPolicy policy() { return new FixedTransactionAuthPolicy(10_000_000_00L); }
}
