package com.upiscamshield.domain.model

/**
 * Canonical risk levels output by the Risk Engine.
 * These drive the Intervention Layer decisions.
 */
enum class RiskLevel(val score: Float) {
    LOW(0f),
    MEDIUM(0.5f),
    HIGH(1.0f);

    fun isActionable(): Boolean = this == MEDIUM || this == HIGH
    fun requiresBlock(): Boolean = this == HIGH
}

/**
 * Aggregated input to the Risk Engine.
 *
 * @param intentScore       NLP-derived scam intent probability [0.0, 1.0]
 * @param behaviorScore     Behavioral anomaly score [0.0, 1.0]
 * @param callActiveWithUpi True when a phone call is active AND UPI is in foreground
 * @param msFromCallStart   Time elapsed since call started (ms), -1 if no call
 * @param scamCategory      Detected scam category from NLP layer
 */
data class RiskInput(
    val intentScore: Float,
    val behaviorScore: Float,
    val callActiveWithUpi: Boolean,
    val msFromCallStart: Long = -1L,
    val scamCategory: ScamCategory = ScamCategory.UNKNOWN
)

/**
 * Full risk assessment result produced by the Risk Engine.
 */
data class RiskAssessment(
    val level: RiskLevel,
    val compositeScore: Float,
    val triggerReasons: List<String>,
    val scamCategory: ScamCategory,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Categorised scam types detected from speech analysis.
 */
enum class ScamCategory(val displayName: String) {
    UNKNOWN("Unknown"),
    OTP_FRAUD("OTP Fraud"),
    KYC_SCAM("KYC Expiry Scam"),
    REFUND_TRICK("Fake Refund"),
    LOTTERY_SCAM("Lottery / Prize"),
    BANK_IMPERSONATION("Bank Officer Impersonation"),
    TECH_SUPPORT("Fake Tech Support"),
    INVESTMENT_FRAUD("Investment / Doubling Scheme")
}
