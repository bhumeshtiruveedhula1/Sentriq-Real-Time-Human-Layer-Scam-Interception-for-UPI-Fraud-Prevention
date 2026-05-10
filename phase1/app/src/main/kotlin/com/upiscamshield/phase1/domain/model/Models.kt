package com.upiscamshield.phase1.domain.model

/**
 * PaymentDetails
 *
 * Represents the state of the mock UPI payment being made.
 * This is what the "attacker" is trying to trick the user into executing.
 *
 * Stage 1: Static mock data only.
 * Stage 4+: Will be wired to real state changes from UI interaction.
 */
data class PaymentDetails(
    val recipientName: String,
    val recipientUpiId: String,
    val amount: String,
    val note: String = ""
)

/**
 * RiskLevel — the output of the scam detection pipeline.
 *
 * Deliberately simple for Phase 1.
 * Does NOT map to a numerical score yet — that comes in Stage 3.
 */
enum class RiskLevel {
    NONE,    // No threat detected — normal state
    LOW,     // Mild signals — informational nudge only
    HIGH     // Clear scam indicators — full intervention
}

/**
 * ScamSignal — a single detected scam indicator from the speech pipeline.
 *
 * @param matchedPhrase The exact phrase or keyword that was matched
 * @param category      Which type of scam this suggests
 * @param confidence    Raw confidence value [0.0, 1.0]
 */
data class ScamSignal(
    val matchedPhrase: String,
    val category: ScamCategory,
    val confidence: Float
)

/**
 * ScamCategory — broad classification of scam types.
 * Kept minimal for Phase 1. Expand in Phase 2+.
 */
enum class ScamCategory(val label: String) {
    OTP_REQUEST("OTP Request"),
    IMPERSONATION("Bank/Authority Impersonation"),
    REFUND_TRICK("Fake Refund"),
    URGENCY_PRESSURE("Urgency / Pressure"),
    UNKNOWN("Unknown")
}

/**
 * DetectionResult — the complete output of the scam detection engine
 * for a single transcript chunk.
 *
 * @param riskLevel     Aggregated risk level for this chunk
 * @param signals       All individual signals that contributed to this result
 * @param transcript    The original transcript text that was analyzed
 */
data class DetectionResult(
    val riskLevel: RiskLevel,
    val signals: List<ScamSignal>,
    val transcript: String
) {
    val isActionable: Boolean get() = riskLevel != RiskLevel.NONE
    val topSignal: ScamSignal? get() = signals.maxByOrNull { it.confidence }
}
