package com.upiscamshield.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.upiscamshield.data.local.converter.Converters
import com.upiscamshield.data.local.dao.RiskAssessmentDao
import com.upiscamshield.data.local.entity.RiskAssessmentEntity

@Database(
    entities = [RiskAssessmentEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ScamShieldDatabase : RoomDatabase() {
    abstract fun riskAssessmentDao(): RiskAssessmentDao
}
