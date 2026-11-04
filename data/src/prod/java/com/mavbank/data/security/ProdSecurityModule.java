package com.mavbank.data.security;

import com.mavbank.data.FirebaseBankData;
import com.mavbank.domain.security.SecurityGateway;
import com.mavbank.domain.security.TransactionAuthPolicy;
import com.mavbank.domain.security.UnavailableTransactionAuthPolicy;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module @InstallIn(SingletonComponent.class)
public final class ProdSecurityModule {
    @Provides @Singleton public static SecurityGateway security(FirebaseBankData bank) { return new FirebaseSecurityGateway(bank); }
    @Provides @Singleton public static TransactionAuthPolicy policy() {
        return new UnavailableTransactionAuthPolicy();
    }
}
