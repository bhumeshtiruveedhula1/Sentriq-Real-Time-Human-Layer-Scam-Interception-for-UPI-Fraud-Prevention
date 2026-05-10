package com.upiscamshield.intelligence.risk

import com.upiscamshield.domain.model.IntentScore
import com.upiscamshield.domain.model.RiskAssessment
import com.upiscamshield.domain.model.RiskInput
import com.upiscamshield.domain.usecase.ComputeRiskUseCase
import com.upiscamshield.intelligence.behavior.BehaviorAnalyzer
import com.upiscamshield.intelligence.nlp.IntentAnalyzer
import com.upiscamshield.services.context.ContextTriggerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * RiskEngine
 *
 * The central orchestrator that:
 *  1. Subscribes to [IntentAnalyzer.intentScores] (NLP pipeline output)
 *  2. Reads [BehaviorAnalyzer.behaviorScore] (Accessibility pipeline output)
 *  3. Reads [ContextTriggerManager.latestContext] (call + UPI context)
 *  4. Combines all signals via [ComputeRiskUseCase]
 *  5. Emits [RiskAssessment] events on [riskAssessments]
 *
 * The engine is triggered by new IntentScores (final ASR results) since
 * those represent complete utterances. Behavior and context are sampled
 * at the moment of each NLP event.
 *
 * Output consumers:
 *  - [InterventionController] subscribes to act on HIGH/MEDIUM risk
 *  - Dashboard ViewModel for monitoring UI
 *  - RiskAuditRepository for logging
 */
@Singleton
class RiskEngine @Inject constructor(
    private val intentAnalyzer: IntentAnalyzer,
    private val behaviorAnalyzer: BehaviorAnalyzer,
    private val contextTriggerManager: ContextTriggerManager,
    private val computeRisk: ComputeRiskUseCase
) {
    private val _riskAssessments = MutableSharedFlow<RiskAssessment>(extraBufferCapacity = 8)
    val riskAssessments: SharedFlow<RiskAssessment> = _riskAssessments.asSharedFlow()

    /**
     * Start observing all input flows and emitting risk assessments.
     * Must be called once from a long-lived scope (e.g., Application scope).
     */
    fun startObserving(scope: CoroutineScope) {
        scope.launch {
            intentAnalyzer.intentScores.collect { intentScore ->
                processIntentScore(intentScore)
            }
        }
    }

    // ─── Private ──────────────────────────────────────────────────────────────

    private fun processIntentScore(intentScore: IntentScore) {
        val context = contextTriggerManager.latestContext.value
        val behaviorScore = behaviorAnalyzer.behaviorScore.value

        val riskInput = RiskInput(
            intentScore = intentScore.score,
            behaviorScore = behaviorScore,
            callActiveWithUpi = context?.callActive == true && context.upiPackage != null,
            msFromCallStart = context?.callDurationMs ?: -1L,
            scamCategory = intentScore.category
        )

        val assessment = computeRisk.execute(riskInput)

        _riskAssessments.tryEmit(assessment)

        Timber.i(
            "RiskEngine: [${assessment.level}] composite=${assessment.compositeScore} " +
            "intent=${intentScore.score} behavior=$behaviorScore " +
            "callContext=${riskInput.callActiveWithUpi}"
        )
    }
}
