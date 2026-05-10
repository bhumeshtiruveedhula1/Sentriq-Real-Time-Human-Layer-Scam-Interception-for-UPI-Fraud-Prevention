package com.upiscamshield.domain.usecase

import com.upiscamshield.domain.model.RiskAssessment
import com.upiscamshield.domain.model.RiskInput
import com.upiscamshield.domain.model.RiskLevel
import com.upiscamshield.domain.model.ScamCategory
import javax.inject.Inject

/**
 * Core use case: aggregate all signals and produce a [RiskAssessment].
 *
 * Scoring strategy (weighted sum):
 *   - intentScore contributes 40%
 *   - behaviorScore contributes 35%
 *   - callActiveWithUpi contributes 20%
 *   - rapid navigation bonus contributes 5%
 *
 * Thresholds:
 *   - composite >= 0.70 → HIGH
 *   - composite >= 0.40 → MEDIUM
 *   - else              → LOW
 */
class ComputeRiskUseCase @Inject constructor() {

    companion object {
        private const val WEIGHT_INTENT = 0.40f
        private const val WEIGHT_BEHAVIOR = 0.35f
        private const val WEIGHT_CALL_CONTEXT = 0.20f
        private const val WEIGHT_RAPID_NAV = 0.05f

        private const val THRESHOLD_HIGH = 0.70f
        private const val THRESHOLD_MEDIUM = 0.40f

        // If payment navigation happens within 30s of call start → red flag
        private const val RAPID_NAV_THRESHOLD_MS = 30_000L
    }

    fun execute(input: RiskInput): RiskAssessment {
        val callScore = if (input.callActiveWithUpi) 1.0f else 0.0f

        val rapidNavScore = when {
            input.callActiveWithUpi &&
            input.msFromCallStart in 0L..RAPID_NAV_THRESHOLD_MS -> 1.0f
            else -> 0.0f
        }

        val composite = (input.intentScore * WEIGHT_INTENT) +
            (input.behaviorScore * WEIGHT_BEHAVIOR) +
            (callScore * WEIGHT_CALL_CONTEXT) +
            (rapidNavScore * WEIGHT_RAPID_NAV)

        val level = when {
            composite >= THRESHOLD_HIGH -> RiskLevel.HIGH
            composite >= THRESHOLD_MEDIUM -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }

        val reasons = buildTriggerReasons(input, composite, rapidNavScore)

        return RiskAssessment(
            level = level,
            compositeScore = composite,
            triggerReasons = reasons,
            scamCategory = input.scamCategory
        )
    }

    private fun buildTriggerReasons(
        input: RiskInput,
        composite: Float,
        rapidNavScore: Float
    ): List<String> = buildList {
        if (input.intentScore >= 0.5f) {
            add("Scam speech pattern detected (${input.scamCategory.displayName})")
        }
        if (input.behaviorScore >= 0.5f) {
            add("Abnormal payment interaction detected")
        }
        if (input.callActiveWithUpi) {
            add("Phone call active while using UPI app")
        }
        if (rapidNavScore > 0f) {
            add("Payment initiated within 30s of call start")
        }
        if (input.scamCategory != ScamCategory.UNKNOWN) {
            add("Category: ${input.scamCategory.displayName}")
        }
    }
}
