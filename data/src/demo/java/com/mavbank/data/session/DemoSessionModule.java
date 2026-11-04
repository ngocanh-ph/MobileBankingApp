package com.mavbank.data.session;

import com.mavbank.domain.session.SessionRepository;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public final class DemoSessionModule {
    @Provides @Singleton
    public static SessionRepository sessionRepository() { return new MutableSessionRepository(); }
}
