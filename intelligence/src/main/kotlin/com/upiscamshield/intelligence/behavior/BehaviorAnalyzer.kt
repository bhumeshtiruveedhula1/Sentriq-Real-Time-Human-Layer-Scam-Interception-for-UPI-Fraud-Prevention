package com.upiscamshield.intelligence.behavior

import com.upiscamshield.domain.model.BehaviorSignal
import com.upiscamshield.domain.model.BehaviorType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * BehaviorAnalyzer
 *
 * Receives raw [BehaviorSignal]s from [AccessibilityMonitorService] and
 * computes a rolling [behaviorScore] in [0.0, 1.0].
 *
 * Scoring strategy:
 *  - Each signal type has a base weight
 *  - Recent signals have higher impact (exponential decay over 30s)
 *  - Score is capped at 1.0 and decays toward 0 if no new signals
 *
 * The composite score is published via [behaviorScore] StateFlow for
 * the [RiskEngine] to consume.
 */
@Singleton
class BehaviorAnalyzer @Inject constructor() {

    private val signalHistory = mutableListOf<WeightedSignal>()
    private val _behaviorScore = MutableStateFlow(0f)
    val behaviorScore: StateFlow<Float> = _behaviorScore.asStateFlow()

    private data class WeightedSignal(
        val type: BehaviorType,
        val weight: Float,
        val timestamp: Long
    )

    companion object {
        private const val DECAY_WINDOW_MS = 30_000L  // 30 seconds

        /** Base weights for each behavioral signal type */
        val SIGNAL_WEIGHTS = mapOf(
            BehaviorType.CONFIRM_BUTTON_PRESSED_ON_CALL to 1.0f,
            BehaviorType.AMOUNT_ENTERED_WHILE_ON_CALL to 0.85f,
            BehaviorType.RAPID_PAYMENT_NAVIGATION to 0.70f,
            BehaviorType.MULTIPLE_AMOUNT_CHANGES to 0.60f,
            BehaviorType.HESITATION_DETECTED to 0.40f,
            BehaviorType.ACCESSIBILITY_FOCUS_ANOMALY to 0.30f
        )
    }

    /**
     * Ingest a new signal from the Accessibility layer.
     * Updates the rolling behavior score immediately.
     */
    fun onBehaviorSignal(signal: BehaviorSignal) {
        val baseWeight = SIGNAL_WEIGHTS[signal.type] ?: 0.3f
        val effectiveWeight = baseWeight * signal.value  // Scaled by magnitude

        val weighted = WeightedSignal(
            type = signal.type,
            weight = effectiveWeight,
            timestamp = signal.timestamp
        )

        synchronized(signalHistory) {
            signalHistory.add(weighted)
            pruneExpiredSignals()
            _behaviorScore.value = computeScore()
        }

        Timber.d("BehaviorAnalyzer: ${signal.type} w=$effectiveWeight → score=${_behaviorScore.value}")
    }

    /**
     * Reset all signals (e.g., when a session ends).
     */
    fun reset() {
        synchronized(signalHistory) {
            signalHistory.clear()
            _behaviorScore.value = 0f
        }
    }

    // ─── Private ──────────────────────────────────────────────────────────────

    private fun pruneExpiredSignals() {
        val cutoff = System.currentTimeMillis() - DECAY_WINDOW_MS
        signalHistory.removeAll { it.timestamp < cutoff }
    }

    /**
     * Weighted score with recency bias.
     * More recent signals contribute more than older ones.
     */
    private fun computeScore(): Float {
        if (signalHistory.isEmpty()) return 0f

        val now = System.currentTimeMillis()
        var weightedSum = 0f
        var totalWeight = 0f

        signalHistory.forEach { signal ->
            val age = now - signal.timestamp
            val recencyFactor = 1.0f - (age.toFloat() / DECAY_WINDOW_MS)
            val w = signal.weight * recencyFactor.coerceAtLeast(0.1f)
            weightedSum += w
            totalWeight += SIGNAL_WEIGHTS.values.max()  // Normalize to max possible
        }

        return (weightedSum / totalWeight.coerceAtLeast(1f)).coerceIn(0f, 1f)
    }
}
