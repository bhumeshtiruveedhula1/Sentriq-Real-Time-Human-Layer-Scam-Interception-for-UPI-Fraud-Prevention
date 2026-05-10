package com.upiscamshield.services.context

import android.app.ActivityManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.IBinder
import com.upiscamshield.core.di.ApplicationScope
import com.upiscamshield.core.notification.NotificationHelper
import com.upiscamshield.domain.model.ContextSnapshot
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * ForegroundAppService
 *
 * A long-lived foreground service that continuously monitors which app
 * is in the foreground. When a known UPI application is detected AND
 * a phone call is active, it arms the scam detection pipeline by
 * publishing a [ContextSnapshot] to [ContextTriggerManager].
 *
 * Polling interval: 500ms (balances responsiveness vs. battery)
 *
 * Known UPI packages monitored:
 *  - Google Pay (Tez)
 *  - PhonePe
 *  - Paytm
 *  - BHIM
 *  - Amazon Pay
 *  - BHIM SBI Pay
 */
@AndroidEntryPoint
class ForegroundAppService : Service() {

    @Inject lateinit var contextTriggerManager: ContextTriggerManager
    @Inject lateinit var callStateMonitor: CallStateMonitor
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    private var pollingJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            NotificationHelper.FOREGROUND_SERVICE_ID,
            notificationHelper.buildServiceNotification()
        )
        startPolling()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        pollingJob?.cancel()
        super.onDestroy()
    }

    // ─── Private ─────────────────────────────────────────────────────────────

    private fun startPolling() {
        pollingJob = appScope.launch {
            while (true) {
                val foregroundPackage = getForegroundPackage()
                val isUpiApp = foregroundPackage in UPI_PACKAGES
                val callState = callStateMonitor.currentState()

                val snapshot = ContextSnapshot(
                    upiPackage = if (isUpiApp) foregroundPackage else null,
                    callActive = callState.isActive,
                    callDurationMs = callState.durationMs,
                    screenOn = true // Managed separately via BroadcastReceiver
                )

                contextTriggerManager.updateContext(snapshot)

                if (isUpiApp && callState.isActive) {
                    Timber.d("HIGH-RISK CONTEXT: UPI=$foregroundPackage, Call active")
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    /**
     * Uses UsageStatsManager to determine the current foreground application.
     * Requires PACKAGE_USAGE_STATS permission (granted via Settings on Android 5+).
     * Falls back to ActivityManager on older APIs.
     */
    private fun getForegroundPackage(): String? {
        return try {
            val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - 10_000L,
                now
            )
            stats?.maxByOrNull { it.lastTimeUsed }?.packageName
        } catch (e: Exception) {
            Timber.e(e, "Failed to get foreground package via UsageStatsManager")
            getForegroundPackageLegacy()
        }
    }

    @Suppress("DEPRECATION")
    private fun getForegroundPackageLegacy(): String? {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return am.runningAppProcesses
            ?.firstOrNull { it.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND }
            ?.pkgList
            ?.firstOrNull()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 500L

        /** Canonical set of UPI application package names to monitor. */
        val UPI_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user",  // Google Pay
            "com.phonepe.app",                          // PhonePe
            "net.one97.paytm",                          // Paytm
            "in.org.npci.upiapp",                       // BHIM
            "com.amazon.mShop.android.shopping",        // Amazon Pay
            "com.sbi.upi",                              // BHIM SBI Pay
            "com.axis.mobile",                          // Axis Mobile
            "com.icicibank.pockets",                    // ICICI Pockets
            "com.csam.icici.bank.imobile",              // ICICI iMobile
            "com.snapwork.hdfc",                        // HDFC PayZapp
        )

        fun startService(context: Context) {
            val intent = Intent(context, ForegroundAppService::class.java)
            context.startForegroundService(intent)
        }

        fun stopService(context: Context) {
            context.stopService(Intent(context, ForegroundAppService::class.java))
        }
    }
}
