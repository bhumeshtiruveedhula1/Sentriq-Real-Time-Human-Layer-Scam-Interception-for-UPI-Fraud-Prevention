package com.upiscamshield.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.upiscamshield.domain.model.RiskLevel
import com.upiscamshield.domain.model.ScamCategory

@Entity(tableName = "risk_assessments")
data class RiskAssessmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val riskLevel: RiskLevel,
    val compositeScore: Float,
    val scamCategory: ScamCategory,
    val triggerReasons: String,   // Serialized as JSON string via TypeConverter
    val timestamp: Long
)
