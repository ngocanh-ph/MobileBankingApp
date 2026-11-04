package com.mavbank.data;

import com.google.firebase.firestore.FirebaseFirestore;
import com.mavbank.domain.banking.*;
import com.mavbank.domain.branches.BranchDirectory;
import com.mavbank.domain.officer.OfficerRepository;
import com.mavbank.data.officer.FirebaseOfficerRepository;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module @InstallIn(SingletonComponent.class)
public final class FirebaseBankModule {
    @Provides @Singleton public static FirebaseBankData data() { return new FirebaseBankData(FirebaseFirestore.getInstance()); }
    @Provides public static UserRepository users(FirebaseBankData data) { return data; }
    @Provides public static IdentityRepository identity(FirebaseBankData data) { return data; }
    @Provides public static BiometricStatusRepository biometrics(FirebaseBankData data) { return data; }
    @Provides public static BankingRepository banking(FirebaseBankData data) { return data; }
    @Provides public static MoneyCommandGateway commands(FirebaseBankData data) { return data; }
    @Provides public static UtilityCatalog utilities(FirebaseBankData data) { return data; }
    @Provides public static BranchDirectory branches(FirebaseBankData data) { return data; }
    @Provides @Singleton public static OfficerRepository officers() { return new FirebaseOfficerRepository(FirebaseFirestore.getInstance()); }
}
