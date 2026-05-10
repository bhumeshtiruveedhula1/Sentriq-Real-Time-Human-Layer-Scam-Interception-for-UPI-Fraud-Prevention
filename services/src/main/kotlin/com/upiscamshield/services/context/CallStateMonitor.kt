package com.upiscamshield.services.context

import android.content.Context
import android.telephony.TelephonyManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight wrapper around [TelephonyManager] to provide call state.
 *
 * Uses READ_PHONE_STATE (dangerous permission, requested at runtime).
 *
 * Note: On Android 12+, exact call durations are not available without
 * PROCESS_OUTGOING_CALLS which is deprecated. We track duration internally
 * from the moment we detect OFFHOOK state.
 */
@Singleton
class CallStateMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    data class CallState(
        val isActive: Boolean,
        val durationMs: Long
    )

    private var callStartTime: Long = -1L

    fun currentState(): CallState {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        val isActive = tm.callState == TelephonyManager.CALL_STATE_OFFHOOK ||
                       tm.callState == TelephonyManager.CALL_STATE_RINGING

        if (isActive && callStartTime < 0L) {
            callStartTime = System.currentTimeMillis()
        } else if (!isActive) {
            callStartTime = -1L
        }

        val duration = if (isActive && callStartTime > 0L) {
            System.currentTimeMillis() - callStartTime
        } else 0L

        return CallState(isActive = isActive, durationMs = duration)
    }
}
