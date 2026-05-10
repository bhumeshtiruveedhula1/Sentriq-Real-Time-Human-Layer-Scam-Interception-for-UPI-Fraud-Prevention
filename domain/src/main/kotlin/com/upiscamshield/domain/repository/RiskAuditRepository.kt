package com.upiscamshield.domain.repository

import com.upiscamshield.domain.model.RiskAssessment
import kotlinx.coroutines.flow.Flow

/**
 * Contract for persisting and querying risk assessment audit logs.
 * Implementation lives in the :data module.
 */
interface RiskAuditRepository {

    /** Persist a completed risk assessment to local storage. */
    suspend fun saveAssessment(assessment: RiskAssessment)

    /** Observe all stored assessments ordered by timestamp descending. */
    fun observeAssessments(): Flow<List<RiskAssessment>>

    /** Retrieve the last N assessments. */
    suspend fun getRecentAssessments(limit: Int = 50): List<RiskAssessment>

    /** Clear all audit history (user-triggered). */
    suspend fun clearHistory()
}
