package com.mavbank.platform.branches;

import android.content.Context;
import com.mavbank.domain.branches.BranchGateway;
import com.mavbank.domain.branches.BranchDirectory;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.android.qualifiers.ApplicationContext;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module @InstallIn(SingletonComponent.class)
public final class BranchModule {
    @Provides @Singleton public static BranchGateway gateway(@ApplicationContext Context context, BranchDirectory directory) {
        return new AndroidBranchGateway(context, directory);
    }
}
