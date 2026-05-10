package com.upiscamshield.phase1

import android.app.Application

/**
 * ScamShieldApp
 *
 * Minimal Application class for Phase 1.
 * No dependency injection framework — we deliberately keep this simple
 * until we validate the core thesis works.
 *
 * Phase 1 mantra: make it work → make it right → make it fast.
 */
class ScamShieldApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Deliberately empty for Stage 1.
        // Vosk model loading happens in the ViewModel, triggered by UI.
    }
}
