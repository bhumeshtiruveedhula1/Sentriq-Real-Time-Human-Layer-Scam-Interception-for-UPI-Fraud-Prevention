package com.upiscamshield.services.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.upiscamshield.domain.model.BehaviorSignal
import com.upiscamshield.domain.model.BehaviorType
import com.upiscamshield.intelligence.behavior.BehaviorAnalyzer
import com.upiscamshield.services.context.ContextTriggerManager
import com.upiscamshield.services.context.ForegroundAppService
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

/**
 * AccessibilityMonitorService
 *
 * Monitors UI events within UPI applications to detect behavioral anomalies
 * associated with social engineering attacks.
 *
 * Signals captured:
 *  1. TYPE_VIEW_CLICKED — tracks payment button interaction timing
 *  2. TYPE_VIEW_TEXT_CHANGED — monitors amount field edits
 *  3. TYPE_WINDOW_STATE_CHANGED — detects screen navigation speed
 *  4. TYPE_VIEW_FOCUSED — detects erratic focus patterns
 *
 * The service is PASSIVE — it only observes and publishes [BehaviorSignal]s.
 * No UI interaction or modification is performed here.
 *
 * IMPORTANT: Accessibility service XML config must declare:
 *   - packageNames: all UPI packages
 *   - eventTypes: TYPE_VIEW_CLICKED | TYPE_VIEW_TEXT_CHANGED |
 *                 TYPE_WINDOW_STATE_CHANGED | TYPE_VIEW_FOCUSED
 *   - accessibilityFeedbackType: FEEDBACK_GENERIC
 *   - notificationTimeout: 100
 */
@AndroidEntryPoint
class AccessibilityMonitorService : AccessibilityService() {

    @Inject lateinit var contextTriggerManager: ContextTriggerManager
    @Inject lateinit var behaviorAnalyzer: BehaviorAnalyzer

    // Navigation timing state
    private var lastWindowChangeMs: Long = 0L
    private var paymentScreenEntryMs: Long = 0L
    private var amountChangeCount: Int = 0
    private var lastAmountChangeMs: Long = 0L

    override fun onServiceConnected() {
        Timber.d("AccessibilityMonitorService connected")
        serviceInfo = buildServiceInfo()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return

        // Only process events when pipeline is armed
        if (!contextTriggerManager.shouldActivatePipeline()) return

        // Only process events from known UPI packages
        val pkg = event.packageName?.toString() ?: return
        if (pkg !in ForegroundAppService.UPI_PACKAGES) return

        when (event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> handleWindowChange(event, pkg)
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> handleTextChange(event)
            AccessibilityEvent.TYPE_VIEW_CLICKED -> handleClick(event)
            AccessibilityEvent.TYPE_VIEW_FOCUSED -> handleFocusChange(event)
        }
    }

    override fun onInterrupt() {
        Timber.d("AccessibilityMonitorService interrupted")
    }

    // ─── Event Handlers ───────────────────────────────────────────────────────

    private fun handleWindowChange(event: AccessibilityEvent, pkg: String) {
        val now = System.currentTimeMillis()
        val timeSinceLastChange = now - lastWindowChangeMs

        // Detect if this looks like a payment confirmation screen
        val isPaymentScreen = detectPaymentScreen(event.source)
        if (isPaymentScreen) {
            paymentScreenEntryMs = now

            // Check if navigation was suspiciously fast (< 5s between screens)
            if (lastWindowChangeMs > 0L && timeSinceLastChange < RAPID_NAV_THRESHOLD_MS) {
                val signal = BehaviorSignal(
                    type = BehaviorType.RAPID_PAYMENT_NAVIGATION,
                    value = normalizeSpeed(timeSinceLastChange),
                    detail = "Navigated to payment in ${timeSinceLastChange}ms"
                )
                behaviorAnalyzer.onBehaviorSignal(signal)
                Timber.w("BEHAVIOR: Rapid payment navigation in ${timeSinceLastChange}ms")
            }
        }

        lastWindowChangeMs = now
    }

    private fun handleTextChange(event: AccessibilityEvent) {
        val now = System.currentTimeMillis()

        // Detect amount field changes
        val nodeInfo = event.source ?: return
        val isAmountField = isLikelyAmountField(nodeInfo)
        if (!isAmountField) return

        amountChangeCount++

        // Multiple changes in quick succession
        val timeSinceLast = now - lastAmountChangeMs
        if (lastAmountChangeMs > 0L && timeSinceLast < AMOUNT_CHANGE_THRESHOLD_MS && amountChangeCount > 2) {
            val signal = BehaviorSignal(
                type = BehaviorType.MULTIPLE_AMOUNT_CHANGES,
                value = minOf(amountChangeCount / 5f, 1.0f),
                detail = "$amountChangeCount amount changes in ${timeSinceLast}ms"
            )
            behaviorAnalyzer.onBehaviorSignal(signal)
        }

        // Amount changed while call is active
        if (contextTriggerManager.latestContext.value?.callActive == true) {
            val signal = BehaviorSignal(
                type = BehaviorType.AMOUNT_ENTERED_WHILE_ON_CALL,
                value = 0.8f,
                detail = "Amount field edited during active phone call"
            )
            behaviorAnalyzer.onBehaviorSignal(signal)
        }

        lastAmountChangeMs = now
    }

    private fun handleClick(event: AccessibilityEvent) {
        val node = event.source ?: return
        val isConfirmButton = isLikelyConfirmButton(node)

        if (isConfirmButton && contextTriggerManager.latestContext.value?.callActive == true) {
            val signal = BehaviorSignal(
                type = BehaviorType.CONFIRM_BUTTON_PRESSED_ON_CALL,
                value = 1.0f,
                detail = "Payment confirm pressed during active call"
            )
            behaviorAnalyzer.onBehaviorSignal(signal)
            Timber.w("CRITICAL: Payment confirm tapped while call active!")
        }
    }

    private fun handleFocusChange(event: AccessibilityEvent) {
        // Detect erratic focus — rapid sequential focus changes without user intent
        // This is a heuristic; implementation would track focus history
    }

    // ─── Heuristics ───────────────────────────────────────────────────────────

    private fun detectPaymentScreen(node: AccessibilityNodeInfo?): Boolean {
        node ?: return false
        val text = node.text?.toString()?.lowercase() ?: ""
        val contentDesc = node.contentDescription?.toString()?.lowercase() ?: ""
        val keywords = listOf("pay", "send", "transfer", "confirm", "proceed")
        return keywords.any { text.contains(it) || contentDesc.contains(it) }
    }

    private fun isLikelyAmountField(node: AccessibilityNodeInfo): Boolean {
        val hint = node.hintText?.toString()?.lowercase() ?: ""
        val desc = node.contentDescription?.toString()?.lowercase() ?: ""
        return hint.contains("amount") || desc.contains("amount") ||
               hint.contains("₹") || node.inputType and 0x00000002 != 0  // TYPE_CLASS_NUMBER
    }

    private fun isLikelyConfirmButton(node: AccessibilityNodeInfo): Boolean {
        val text = node.text?.toString()?.lowercase() ?: ""
        val desc = node.contentDescription?.toString()?.lowercase() ?: ""
        return text in setOf("pay", "send", "confirm", "proceed", "ok", "done") ||
               desc.contains("pay now") || desc.contains("confirm payment")
    }

    /**
     * Normalize navigation speed: faster = higher anomaly score.
     * Maps [0ms, RAPID_NAV_THRESHOLD_MS] → [1.0, 0.0]
     */
    private fun normalizeSpeed(durationMs: Long): Float =
        (1.0f - (durationMs.toFloat() / RAPID_NAV_THRESHOLD_MS)).coerceIn(0f, 1f)

    // ─── Service Info ─────────────────────────────────────────────────────────

    private fun buildServiceInfo(): AccessibilityServiceInfo {
        return AccessibilityServiceInfo().apply {
            eventTypes =
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_CLICKED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED

            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            packageNames = ForegroundAppService.UPI_PACKAGES.toTypedArray()
            notificationTimeout = 100
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    companion object {
        private const val RAPID_NAV_THRESHOLD_MS = 5_000L      // 5 seconds
        private const val AMOUNT_CHANGE_THRESHOLD_MS = 10_000L  // 10 seconds
    }
}
