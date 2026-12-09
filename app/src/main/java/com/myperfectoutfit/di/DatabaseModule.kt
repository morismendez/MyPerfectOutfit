package com.myperfectoutfit.di

import android.content.Context
import com.myperfectoutfit.data.local.AppDatabase
import com.myperfectoutfit.data.local.dao.BagDao
import com.myperfectoutfit.data.local.dao.ChatMessageDao
import com.myperfectoutfit.data.local.dao.CustomCategoryDao
import com.myperfectoutfit.data.local.dao.DressDao
import com.myperfectoutfit.data.local.dao.FragranceDao
import com.myperfectoutfit.data.local.dao.JacketDao
import com.myperfectoutfit.data.local.dao.OutfitHistoryDao
import com.myperfectoutfit.data.local.dao.PantDao
import com.myperfectoutfit.data.local.dao.PlannedOutfitDao
import com.myperfectoutfit.data.local.dao.ShirtDao
import com.myperfectoutfit.data.local.dao.ShoeDao
import com.myperfectoutfit.data.local.dao.SkirtDao
import com.myperfectoutfit.data.local.dao.StyleRuleDao
import com.myperfectoutfit.data.local.dao.SuitcaseDao
import com.myperfectoutfit.data.local.dao.TieDao
import com.myperfectoutfit.data.local.dao.UserDao
import com.myperfectoutfit.data.local.dao.WatchDao
import com.myperfectoutfit.data.local.dao.BatchImportDao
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
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return AppDatabase.getInstance(context)
    }

    @Provides
    fun provideUserDao(db: AppDatabase): UserDao = db.userDao()

    @Provides
    fun provideShirtDao(db: AppDatabase): ShirtDao = db.shirtDao()

    @Provides
    fun providePantDao(db: AppDatabase): PantDao = db.pantDao()

    @Provides
    fun provideTieDao(db: AppDatabase): TieDao = db.tieDao()

    @Provides
    fun provideShoeDao(db: AppDatabase): ShoeDao = db.shoeDao()

    @Provides
    fun provideWatchDao(db: AppDatabase): WatchDao = db.watchDao()

    @Provides
    fun provideFragranceDao(db: AppDatabase): FragranceDao = db.fragranceDao()

    @Provides
    fun provideJacketDao(db: AppDatabase): JacketDao = db.jacketDao()

    @Provides
    fun provideBagDao(db: AppDatabase): BagDao = db.bagDao()

    @Provides
    fun provideDressDao(db: AppDatabase): DressDao = db.dressDao()

    @Provides
    fun provideSkirtDao(db: AppDatabase): SkirtDao = db.skirtDao()

    @Provides
    fun provideCustomCategoryDao(db: AppDatabase): CustomCategoryDao = db.customDao()

    @Provides
    fun provideStyleRuleDao(db: AppDatabase): StyleRuleDao = db.ruleDao()

    @Provides
    fun provideHistoryDao(db: AppDatabase): OutfitHistoryDao = db.historyDao()

    @Provides
    fun providePlannedOutfitDao(db: AppDatabase): PlannedOutfitDao = db.plannedOutfitDao()

    @Provides
    fun provideSuitcaseDao(db: AppDatabase): SuitcaseDao = db.suitcaseDao()

    @Provides
    fun provideChatMessageDao(db: AppDatabase): ChatMessageDao = db.chatMessageDao()

    @Provides
    fun provideBatchImportDao(db: AppDatabase): BatchImportDao = db.batchImportDao()
}
