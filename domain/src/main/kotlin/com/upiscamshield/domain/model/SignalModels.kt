package com.upiscamshield.domain.model

/**
 * A chunk of recognized speech from the ASR pipeline.
 *
 * @param text      The recognized text (may be partial or final)
 * @param isFinal   True for final recognition result, false for intermediate partials
 * @param confidence Confidence score from ASR [0.0, 1.0]
 * @param timestamp Epoch ms of recognition
 */
data class TranscriptChunk(
    val text: String,
    val isFinal: Boolean,
    val confidence: Float = 1.0f,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Result of NLP intent analysis on a transcript.
 */
data class IntentScore(
    val score: Float,                  // [0.0, 1.0] — higher = more likely scam
    val category: ScamCategory,
    val matchedPattern: String?,       // The closest scam phrase matched
    val similarity: Float,             // Cosine similarity to the matched pattern
    val transcript: String
)

/**
 * A behavioral signal from the Accessibility layer.
 */
data class BehaviorSignal(
    val type: BehaviorType,
    val value: Float,                  // Normalized anomaly magnitude [0.0, 1.0]
    val detail: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

enum class BehaviorType {
    RAPID_PAYMENT_NAVIGATION,          // Navigated to payment screen faster than usual
    AMOUNT_ENTERED_WHILE_ON_CALL,      // Amount field touched while call active
    HESITATION_DETECTED,               // Unusual pause/backspace pattern
    MULTIPLE_AMOUNT_CHANGES,           // User changed payment amount rapidly
    CONFIRM_BUTTON_PRESSED_ON_CALL,    // Payment confirmed during call
    ACCESSIBILITY_FOCUS_ANOMALY        // Focus jumping erratically
}

/**
 * Context snapshot from the Context Trigger layer.
 */
data class ContextSnapshot(
    val upiPackage: String?,           // e.g. "com.google.android.apps.nbu.paisa.user"
    val callActive: Boolean,
    val callDurationMs: Long,
    val screenOn: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
