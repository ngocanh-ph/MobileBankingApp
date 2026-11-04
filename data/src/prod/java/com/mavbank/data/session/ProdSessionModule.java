package com.mavbank.data.session;

import com.mavbank.domain.session.SessionRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import dagger.Module;
import dagger.Provides;
import dagger.hilt.InstallIn;
import dagger.hilt.components.SingletonComponent;
import javax.inject.Singleton;

@Module
@InstallIn(SingletonComponent.class)
public final class ProdSessionModule {
    @Provides @Singleton
    public static SessionRepository sessionRepository() { return new FirebaseSessionRepository(FirebaseAuth.getInstance(), FirebaseFirestore.getInstance()); }
}
