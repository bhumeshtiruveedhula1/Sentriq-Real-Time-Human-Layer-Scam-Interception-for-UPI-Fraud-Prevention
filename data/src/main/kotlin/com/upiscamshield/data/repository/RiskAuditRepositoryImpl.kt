package com.upiscamshield.data.repository

import com.upiscamshield.data.local.dao.RiskAssessmentDao
import com.upiscamshield.data.local.entity.RiskAssessmentEntity
import com.upiscamshield.domain.model.RiskAssessment
import com.upiscamshield.domain.repository.RiskAuditRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class RiskAuditRepositoryImpl @Inject constructor(
    private val dao: RiskAssessmentDao
) : RiskAuditRepository {

    override suspend fun saveAssessment(assessment: RiskAssessment) {
        dao.insert(assessment.toEntity())
    }

    override fun observeAssessments(): Flow<List<RiskAssessment>> =
        dao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getRecentAssessments(limit: Int): List<RiskAssessment> =
        dao.getRecent(limit).map { it.toDomain() }

    override suspend fun clearHistory() = dao.clearAll()

    // ─── Mapping ─────────────────────────────────────────────────────────────

    private fun RiskAssessment.toEntity() = RiskAssessmentEntity(
        riskLevel = level,
        compositeScore = compositeScore,
        scamCategory = scamCategory,
        triggerReasons = triggerReasons.joinToString("|"),
        timestamp = timestamp
    )

    private fun RiskAssessmentEntity.toDomain() = RiskAssessment(
        level = riskLevel,
        compositeScore = compositeScore,
        scamCategory = scamCategory,
        triggerReasons = triggerReasons.split("|").filter { it.isNotBlank() },
        timestamp = timestamp
    )
}
