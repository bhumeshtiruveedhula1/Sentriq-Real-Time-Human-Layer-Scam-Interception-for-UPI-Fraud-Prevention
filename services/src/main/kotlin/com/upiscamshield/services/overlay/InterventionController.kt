package com.upiscamshield.services.overlay

import com.upiscamshield.domain.model.RiskLevel
import com.upiscamshield.domain.repository.RiskAuditRepository
import com.upiscamshield.intelligence.risk.RiskEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * InterventionController
 *
 * Bridge between the [RiskEngine] and [InterventionOverlayManager].
 *
 * Responsibilities:
 *  1. Subscribe to [RiskEngine.riskAssessments]
 *  2. Filter assessments to only actionable levels (MEDIUM, HIGH)
 *  3. Debounce: don't show overlay again within DEBOUNCE_MS of last show
 *  4. Trigger overlay via [InterventionOverlayManager]
 *  5. Log all assessments to [RiskAuditRepository]
 *
 * De-bouncing rationale: ASR may produce multiple final results in
 * quick succession (e.g., sentence boundaries). Without debounce,
 * the overlay could flash repeatedly.
 */
@Singleton
class InterventionController @Inject constructor(
    private val riskEngine: RiskEngine,
    private val overlayManager: InterventionOverlayManager,
    private val auditRepository: RiskAuditRepository
) {
    private var lastInterventionMs: Long = 0L

    companion object {
        private const val DEBOUNCE_MS = 15_000L  // 15s between interventions
    }

    /**
     * Start observing the risk engine. Call once from Application scope.
     */
    fun startObserving(scope: CoroutineScope) {
        scope.launch {
            riskEngine.riskAssessments.collect { assessment ->
                // Always audit-log
                launch { auditRepository.saveAssessment(assessment) }

                if (!assessment.level.isActionable()) return@collect
                if (isDebounced()) return@collect

                lastInterventionMs = System.currentTimeMillis()

                Timber.w("INTERVENTION: Showing overlay for ${assessment.level} risk")

                overlayManager.show(
                    assessment = assessment,
                    onProceed = {
                        Timber.w("User overrode ${assessment.level} warning and proceeded")
                    },
                    onCancel = {
                        Timber.i("User heeded warning, payment cancelled")
                    }
                )
            }
        }
    }

    private fun isDebounced(): Boolean {
        val elapsed = System.currentTimeMillis() - lastInterventionMs
        return elapsed < DEBOUNCE_MS
    }
}
