package com.multiclone.app.di

import android.content.Context
import androidx.room.Room
import com.multiclone.app.data.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    const val DB_NAME = "multiclone.db"

    @Provides @Singleton
    fun database(@ApplicationContext c: Context): AppDatabase =
        Room.databaseBuilder(c, AppDatabase::class.java, DB_NAME).build()

    @Provides fun appDao(db: AppDatabase): AppDao = db.appDao()
    @Provides fun instanceDao(db: AppDatabase): InstanceDao = db.instanceDao()
    @Provides fun settingsDao(db: AppDatabase): SettingsDao = db.settingsDao()
}
