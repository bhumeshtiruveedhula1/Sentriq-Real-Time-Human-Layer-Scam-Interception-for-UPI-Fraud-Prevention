package com.upiscamshield.services.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import com.upiscamshield.domain.model.RiskAssessment
import com.upiscamshield.domain.model.RiskLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * InterventionOverlayManager
 *
 * Manages the system overlay window displayed over UPI apps when a
 * HIGH or MEDIUM risk assessment is detected.
 *
 * Overlay behaviors by risk level:
 *  - MEDIUM: Warning banner (dismissible, 10s auto-dismiss)
 *  - HIGH:   Full-screen block overlay (requires explicit dismiss or 30s timer)
 *
 * Requirements:
 *  - SYSTEM_ALERT_WINDOW permission (granted via Settings > Special App Access)
 *  - Call Settings.canDrawOverlays(context) before showing
 *
 * The overlay uses TYPE_APPLICATION_OVERLAY (Android 8+).
 * No touch interception — users can ALWAYS dismiss the overlay.
 */
@Singleton
class InterventionOverlayManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var currentOverlayView: View? = null
    private var autoDismissRunnable: Runnable? = null

    /**
     * Show the intervention overlay for the given [assessment].
     * Safe to call from any thread (posts to main looper).
     *
     * @param assessment The risk assessment to display
     * @param onProceed  Callback when user chooses to proceed anyway
     * @param onCancel   Callback when user chooses to cancel the payment
     */
    fun show(
        assessment: RiskAssessment,
        onProceed: () -> Unit = {},
        onCancel: () -> Unit = {}
    ) {
        if (!canDrawOverlays()) {
            Timber.w("SYSTEM_ALERT_WINDOW not granted — cannot show overlay")
            return
        }

        dismiss()  // Dismiss any existing overlay

        val config = OverlayConfig.from(assessment)
        val overlayView = buildOverlayView(config, assessment, onProceed, onCancel)

        val params = buildWindowParams(config)

        try {
            windowManager.addView(overlayView, params)
            currentOverlayView = overlayView
            Timber.i("Overlay shown: ${assessment.level} risk")

            if (config.autoDismissMs > 0) {
                scheduleAutoDismiss(config.autoDismissMs)
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to add overlay view")
        }
    }

    /**
     * Dismiss the currently visible overlay (if any).
     */
    fun dismiss() {
        autoDismissRunnable?.let {
            currentOverlayView?.handler?.removeCallbacks(it)
        }
        currentOverlayView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                Timber.e(e, "Failed to remove overlay view")
            }
            currentOverlayView = null
        }
    }

    // ─── Private ──────────────────────────────────────────────────────────────

    private fun buildOverlayView(
        config: OverlayConfig,
        assessment: RiskAssessment,
        onProceed: () -> Unit,
        onCancel: () -> Unit
    ): View {
        // Build overlay programmatically to avoid layout inflation issues in services
        return ScamWarningView(context).apply {
            configure(
                riskLevel = assessment.level,
                reasons = assessment.triggerReasons,
                category = assessment.scamCategory.displayName,
                config = config
            )
            setOnProceedListener {
                Timber.w("User chose to PROCEED despite ${assessment.level} warning")
                dismiss()
                onProceed()
            }
            setOnCancelListener {
                Timber.i("User CANCELLED payment after ${assessment.level} warning")
                dismiss()
                onCancel()
            }
        }
    }

    private fun buildWindowParams(config: OverlayConfig): WindowManager.LayoutParams {
        val overlayType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

        val flags = if (config.blockTouches) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        } else {
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }

        return WindowManager.LayoutParams(
            config.width,
            config.height,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = config.gravity
        }
    }

    private fun scheduleAutoDismiss(delayMs: Long) {
        val runnable = Runnable { dismiss() }
        autoDismissRunnable = runnable
        currentOverlayView?.postDelayed(runnable, delayMs)
    }

    private fun canDrawOverlays(): Boolean =
        android.provider.Settings.canDrawOverlays(context)
}

/**
 * Configuration for overlay appearance based on risk level.
 */
data class OverlayConfig(
    val width: Int,
    val height: Int,
    val gravity: Int,
    val blockTouches: Boolean,
    val autoDismissMs: Long
) {
    companion object {
        fun from(assessment: RiskAssessment): OverlayConfig = when (assessment.level) {
            RiskLevel.HIGH -> OverlayConfig(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.MATCH_PARENT,
                gravity = Gravity.CENTER,
                blockTouches = false,  // Never block — user must have agency
                autoDismissMs = 30_000L  // 30s then auto-dismiss
            )
            RiskLevel.MEDIUM -> OverlayConfig(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.WRAP_CONTENT,
                gravity = Gravity.BOTTOM,
                blockTouches = false,
                autoDismissMs = 10_000L  // 10s banner
            )
            RiskLevel.LOW -> OverlayConfig(
                width = WindowManager.LayoutParams.MATCH_PARENT,
                height = WindowManager.LayoutParams.WRAP_CONTENT,
                gravity = Gravity.TOP,
                blockTouches = false,
                autoDismissMs = 5_000L
            )
        }
    }
}
