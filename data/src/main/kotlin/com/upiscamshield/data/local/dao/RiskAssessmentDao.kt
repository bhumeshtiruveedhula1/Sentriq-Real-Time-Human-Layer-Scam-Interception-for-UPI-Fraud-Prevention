package com.upiscamshield.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.upiscamshield.data.local.entity.RiskAssessmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RiskAssessmentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: RiskAssessmentEntity)

    @Query("SELECT * FROM risk_assessments ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<RiskAssessmentEntity>>

    @Query("SELECT * FROM risk_assessments ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<RiskAssessmentEntity>

    @Query("DELETE FROM risk_assessments")
    suspend fun clearAll()
}
