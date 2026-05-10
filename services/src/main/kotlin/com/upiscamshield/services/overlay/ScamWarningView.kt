package com.upiscamshield.services.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.style.StyleSpan
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.upiscamshield.domain.model.RiskLevel

/**
 * ScamWarningView
 *
 * A programmatic View (no XML layout dependency) displayed as the
 * system overlay warning when a scam risk is detected.
 *
 * Design philosophy:
 *  - HIGH risk: Red, prominent, full-screen with clear messaging
 *  - MEDIUM risk: Amber, bottom sheet style, informational
 *  - Always gives user two clear choices: "Go Back" or "I'm Aware, Proceed"
 *
 * Uses programmatic layout to avoid requiring layout XML in the services module.
 */
class ScamWarningView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    private var onProceedAction: (() -> Unit)? = null
    private var onCancelAction: (() -> Unit)? = null

    private val titleView = TextView(context)
    private val subtitleView = TextView(context)
    private val reasonsView = TextView(context)
    private val btnCancel = Button(context)
    private val btnProceed = Button(context)

    init {
        orientation = VERTICAL
        setPadding(dp(24), dp(32), dp(24), dp(24))
        elevation = dp(16).toFloat()

        // Add children
        addView(buildTitleSection())
        addView(reasonsView.also { buildReasonsStyle(it) })
        addView(buildButtonRow())
    }

    fun configure(
        riskLevel: RiskLevel,
        reasons: List<String>,
        category: String,
        config: OverlayConfig
    ) {
        applyRiskStyle(riskLevel)
        titleView.text = getTitleForRisk(riskLevel)
        subtitleView.text = "Possible scam: $category"
        reasonsView.text = reasons.joinToString("\n") { "• $it" }

        btnCancel.text = "Go Back (Safe)"
        btnProceed.text = if (riskLevel == RiskLevel.HIGH) "Proceed at Risk" else "Continue"
        btnCancel.setOnClickListener { onCancelAction?.invoke() }
        btnProceed.setOnClickListener { onProceedAction?.invoke() }
    }

    fun setOnProceedListener(action: () -> Unit) { onProceedAction = action }
    fun setOnCancelListener(action: () -> Unit) { onCancelAction = action }

    // ─── Private builders ────────────────────────────────────────────────────

    private fun applyRiskStyle(level: RiskLevel) {
        val (bgColor, titleColor) = when (level) {
            RiskLevel.HIGH -> Color.parseColor("#CC1A0A") to Color.WHITE
            RiskLevel.MEDIUM -> Color.parseColor("#E65100") to Color.WHITE
            RiskLevel.LOW -> Color.parseColor("#1B5E20") to Color.WHITE
        }
        setBackgroundColor(bgColor)
        titleView.setTextColor(titleColor)
        subtitleView.setTextColor(Color.argb(200, 255, 255, 255))
        reasonsView.setTextColor(Color.argb(220, 255, 255, 255))
    }

    private fun getTitleForRisk(level: RiskLevel) = when (level) {
        RiskLevel.HIGH -> "⚠️ HIGH RISK: Possible Scam!"
        RiskLevel.MEDIUM -> "⚠️ Caution: Suspicious Activity"
        RiskLevel.LOW -> "ℹ️ Stay Alert"
    }

    private fun buildTitleSection(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = VERTICAL
            addView(titleView.also {
                it.textSize = 20f
                it.setTypeface(null, Typeface.BOLD)
                it.setPadding(0, 0, 0, dp(4))
            })
            addView(subtitleView.also {
                it.textSize = 14f
                it.setPadding(0, 0, 0, dp(12))
            })
        }
    }

    private fun buildReasonsStyle(tv: TextView) {
        tv.textSize = 13f
        tv.setPadding(0, 0, 0, dp(20))
        tv.lineHeight = dp(22)
    }

    private fun buildButtonRow(): LinearLayout {
        return LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.END
            addView(btnProceed.also {
                it.setTextColor(Color.argb(180, 255, 255, 255))
                it.setBackgroundColor(Color.TRANSPARENT)
                it.textSize = 13f
            })
            addView(btnCancel.also {
                it.setBackgroundColor(Color.WHITE)
                it.setTextColor(Color.parseColor("#CC1A0A"))
                it.setTypeface(null, Typeface.BOLD)
                it.textSize = 14f
                val lp = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT)
                lp.marginStart = dp(12)
                it.layoutParams = lp
            })
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
