package com.mavbank.data;

import com.mavbank.domain.banking.*;
import com.mavbank.domain.branches.BranchDirectory;
import com.mavbank.domain.officer.OfficerRepository;
import com.mavbank.data.officer.DemoOfficerRepository;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module @InstallIn(SingletonComponent.class)
public final class DemoBankModule {
    @Provides @Singleton public static DemoBankData data() { return new DemoBankData(); }
    @Provides public static UserRepository users(DemoBankData data) { return data; }
    @Provides public static IdentityRepository identity(DemoBankData data) { return data; }
    @Provides public static BiometricStatusRepository biometrics(DemoBankData data) { return data; }
    @Provides public static BankingRepository banking(DemoBankData data) { return data; }
    @Provides public static MoneyCommandGateway commands(DemoBankData data) { return data; }
    @Provides public static UtilityCatalog utilities(DemoBankData data) { return data; }
    @Provides public static BranchDirectory branches(DemoBankData data) { return data; }
    @Provides @Singleton public static DemoOfficerRepository officerData(DemoBankData bank) { return new DemoOfficerRepository(bank); }
    @Provides public static OfficerRepository officers(DemoOfficerRepository data) { return data; }
}
