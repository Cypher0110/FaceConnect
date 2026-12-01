package com.faceconnect.app.di

import com.faceconnect.app.data.repository.LocalAuthRepository
import com.faceconnect.app.data.repository.LocalUserRepository
import com.faceconnect.app.domain.repository.AuthRepository
import com.faceconnect.app.domain.repository.UserRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Phase 2 (backend): point these bindings at Retrofit-backed repositories. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: LocalAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindUserRepository(impl: LocalUserRepository): UserRepository
}
