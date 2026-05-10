package com.upiscamshield.intelligence.asr

import android.content.Context
import com.upiscamshield.domain.model.TranscriptChunk
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import timber.log.Timber
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * VoskAsrEngine
 *
 * Wraps the Vosk offline speech recognition library for real-time,
 * on-device speech-to-text. Emits [TranscriptChunk] events via [SharedFlow].
 *
 * Model Setup:
 *  - Download vosk-model-small-en-in-0.4 (~40MB) or vosk-model-small-hi-0.22
 *  - Place in app's internal storage: /data/user/0/<pkg>/files/vosk-model/
 *  - ModelManager handles extraction from assets on first run
 *
 * Thread safety: [feedAudio] is called from a dedicated capture thread.
 * The Recognizer and Model are NOT thread-safe; ensure single-threaded access.
 *
 * Language support: en-IN (Indian English) and hi (Hindi) models recommended.
 */
@Singleton
class VoskAsrEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var model: Model? = null
    private var recognizer: Recognizer? = null
    private var isInitialized = false

    private val _transcripts = MutableSharedFlow<TranscriptChunk>(
        extraBufferCapacity = 32
    )
    val transcripts: SharedFlow<TranscriptChunk> = _transcripts.asSharedFlow()

    // ─── Lifecycle ────────────────────────────────────────────────────────────

    /**
     * Initialize the Vosk model. Call once at service startup.
     * Blocks the calling thread while the model loads (~200-500ms).
     *
     * @param modelDirName Name of the model directory inside app's files dir.
     */
    fun initialize(modelDirName: String = MODEL_DIR_NAME) {
        if (isInitialized) return

        try {
            val modelPath = File(context.filesDir, modelDirName)
            if (!modelPath.exists()) {
                Timber.e("Vosk model not found at: ${modelPath.absolutePath}")
                Timber.e("Please extract the Vosk model to app's files directory")
                return
            }

            model = Model(modelPath.absolutePath)
            recognizer = Recognizer(model, SAMPLE_RATE_HZ)
            isInitialized = true
            Timber.i("VoskAsrEngine initialized from: ${modelPath.absolutePath}")
        } catch (e: IOException) {
            Timber.e(e, "Failed to initialize Vosk model")
        }
    }

    /**
     * Feed a chunk of raw PCM audio to the recognizer.
     * Should be called from a single background thread.
     *
     * @param buffer PCM 16-bit signed, 16kHz mono samples
     */
    fun feedAudio(buffer: ShortArray) {
        if (!isInitialized || recognizer == null) return

        // Convert ShortArray to ByteArray (little-endian, as Vosk requires)
        val bytes = ByteArray(buffer.size * 2)
        for (i in buffer.indices) {
            bytes[i * 2] = (buffer[i].toInt() and 0xFF).toByte()
            bytes[i * 2 + 1] = (buffer[i].toInt() shr 8 and 0xFF).toByte()
        }

        val isFinal = recognizer!!.acceptWaveForm(bytes, bytes.size)

        if (isFinal) {
            val result = recognizer!!.result
            emitResult(result, isFinal = true)
        } else {
            val partial = recognizer!!.partialResult
            emitResult(partial, isFinal = false)
        }
    }

    /**
     * Reset the recognizer state (e.g., when call ends or session resets).
     */
    fun reset() {
        recognizer?.reset()
        Timber.d("VoskAsrEngine: recognizer state reset")
    }

    fun release() {
        recognizer?.close()
        model?.close()
        recognizer = null
        model = null
        isInitialized = false
    }

    // ─── Private ──────────────────────────────────────────────────────────────

    private fun emitResult(json: String, isFinal: Boolean) {
        try {
            val obj = JSONObject(json)
            val key = if (isFinal) "text" else "partial"
            val text = obj.optString(key, "").trim()

            if (text.isBlank()) return

            val chunk = TranscriptChunk(
                text = text,
                isFinal = isFinal,
                confidence = 1.0f // Vosk doesn't expose per-utterance confidence directly
            )

            _transcripts.tryEmit(chunk)

            if (isFinal) {
                Timber.d("ASR [FINAL]: $text")
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to parse Vosk result: $json")
        }
    }

    companion object {
        private const val SAMPLE_RATE_HZ = 16_000f
        const val MODEL_DIR_NAME = "vosk-model"
    }
}
