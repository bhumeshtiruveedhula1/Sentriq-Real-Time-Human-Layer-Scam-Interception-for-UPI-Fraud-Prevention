package com.upiscamshield.services.context

import com.upiscamshield.domain.model.ContextSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * ContextTriggerManager
 *
 * A singleton coordinator that:
 *  1. Receives [ContextSnapshot] updates from [ForegroundAppService]
 *  2. Determines if the system should be ARMED (monitoring active)
 *  3. Exposes state via [StateFlow] for downstream consumers
 *
 * The system is armed when BOTH conditions are met:
 *  - A recognized UPI app is in the foreground
 *  - A phone call is currently active
 *
 * Downstream services subscribe to [isArmed] and [latestContext] flows.
 */
@Singleton
class ContextTriggerManager @Inject constructor() {

    private val _latestContext = MutableStateFlow<ContextSnapshot?>(null)
    val latestContext: StateFlow<ContextSnapshot?> = _latestContext.asStateFlow()

    private val _isArmed = MutableStateFlow(false)
    val isArmed: StateFlow<Boolean> = _isArmed.asStateFlow()

    /**
     * Called by [ForegroundAppService] on every polling tick.
     * Updates internal state and recalculates armed status.
     */
    fun updateContext(snapshot: ContextSnapshot) {
        _latestContext.value = snapshot
        _isArmed.value = evaluateArmedCondition(snapshot)
    }

    /**
     * Disarms the system (e.g., when call ends or UPI app leaves foreground).
     */
    fun disarm() {
        _isArmed.value = false
    }

    /**
     * Exposed for the Audio and Accessibility services to check before
     * activating expensive pipelines.
     */
    fun shouldActivatePipeline(): Boolean = _isArmed.value

    // ─── Private ────────────────────────────────────────────────────────────

    private fun evaluateArmedCondition(snapshot: ContextSnapshot): Boolean {
        val upiActive = snapshot.upiPackage != null
        val callActive = snapshot.callActive
        return upiActive && callActive
    }
}
