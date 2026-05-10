package com.upiscamshield

import android.app.Application
import com.upiscamshield.core.di.ApplicationScope
import com.upiscamshield.intelligence.asr.VoskAsrEngine
import com.upiscamshield.intelligence.nlp.IntentAnalyzer
import com.upiscamshield.intelligence.risk.RiskEngine
import com.upiscamshield.services.audio.AudioCaptureService
import com.upiscamshield.services.context.ForegroundAppService
import com.upiscamshield.services.overlay.InterventionController
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import timber.log.Timber
import javax.inject.Inject

/**
 * UpiScamShieldApp
 *
 * Application entry point. Responsibilities:
 *  1. Initialize Hilt (via @HiltAndroidApp)
 *  2. Bootstrap the ML models (Vosk + ONNX) on a background coroutine
 *  3. Start the Risk Engine observation pipeline
 *  4. Start the Intervention Controller
 *  5. Launch the ForegroundAppService
 *
 * Initialization sequence matters:
 *   VoskAsrEngine.init → IntentAnalyzer.init → RiskEngine.startObserving
 *   → InterventionController.startObserving → Services start
 *
 * Note: Heavy ML model loading is done on Dispatchers.IO via the app scope
 * to avoid ANR on the main thread.
 */
@HiltAndroidApp
class UpiScamShieldApp : Application() {

    @Inject lateinit var voskAsrEngine: VoskAsrEngine
    @Inject lateinit var intentAnalyzer: IntentAnalyzer
    @Inject lateinit var riskEngine: RiskEngine
    @Inject lateinit var interventionController: InterventionController
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()

        initLogging()
        bootstrapPipeline()
    }

    private fun initLogging() {
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
        Timber.i("UpiScamShieldApp starting...")
    }

    private fun bootstrapPipeline() {
        // Step 1: Initialize ML models (background, non-blocking)
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            Timber.d("Initializing Vosk ASR model...")
            voskAsrEngine.initialize()

            Timber.d("Initializing Intent Analyzer (ONNX)...")
            intentAnalyzer.initialize()

            Timber.i("ML models ready — starting pipeline")

            // Step 2: Wire the reactive pipeline
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                riskEngine.startObserving(appScope)
                interventionController.startObserving(appScope)

                // Step 3: Start the context monitoring service
                ForegroundAppService.startService(applicationContext)
                AudioCaptureService.startService(applicationContext)

                Timber.i("UpiScamShield pipeline fully armed")
            }
        }
    }
}
