package com.faceconnect.app.di

import android.content.Context
import androidx.room.Room
import com.faceconnect.app.data.local.AppDatabase
import com.faceconnect.app.data.local.MIGRATION_5_6
import com.faceconnect.app.data.local.UserDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "faceconnect.db")
            .addMigrations(MIGRATION_5_6)
            // Only for very old test versions (before v5) that can't be upgraded.
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideUserDao(db: AppDatabase): UserDao = db.userDao()
}
