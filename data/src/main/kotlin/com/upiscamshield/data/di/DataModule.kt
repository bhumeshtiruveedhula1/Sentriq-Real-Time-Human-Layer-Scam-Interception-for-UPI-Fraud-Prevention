package com.upiscamshield.data.di

import android.content.Context
import androidx.room.Room
import com.upiscamshield.data.local.ScamShieldDatabase
import com.upiscamshield.data.local.dao.RiskAssessmentDao
import com.upiscamshield.data.repository.RiskAuditRepositoryImpl
import com.upiscamshield.domain.repository.RiskAuditRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    /** Bind the concrete implementation to the domain interface. */
    @Binds
    @Singleton
    abstract fun bindRiskAuditRepository(
        impl: RiskAuditRepositoryImpl
    ): RiskAuditRepository

    companion object {

        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): ScamShieldDatabase =
            Room.databaseBuilder(
                context,
                ScamShieldDatabase::class.java,
                "scam_shield.db"
            )
            .fallbackToDestructiveMigration()
            .build()

        @Provides
        @Singleton
        fun provideRiskAssessmentDao(db: ScamShieldDatabase): RiskAssessmentDao =
            db.riskAssessmentDao()
    }
}
