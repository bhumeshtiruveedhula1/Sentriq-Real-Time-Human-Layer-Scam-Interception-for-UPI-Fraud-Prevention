package com.upiscamshield.services.audio

import android.Manifest
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.upiscamshield.core.di.ApplicationScope
import com.upiscamshield.intelligence.asr.VoskAsrEngine
import com.upiscamshield.services.context.ContextTriggerManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * AudioCaptureService
 *
 * A foreground service (type: microphone) that captures audio from the
 * microphone in PCM 16kHz mono format and feeds it to [VoskAsrEngine].
 *
 * Lifecycle:
 *  - Only captures when [ContextTriggerManager.isArmed] == true
 *  - Automatically pauses recording when context disarms
 *  - Uses AudioRecord for raw PCM access (NOT MediaRecorder)
 *
 * Android 14+: Declares foregroundServiceType="microphone" in manifest.
 *
 * Battery note: AudioRecord is ~3-5% CPU overhead on modern SoCs.
 * This is acceptable for a short-lived fraud-detection window.
 */
@AndroidEntryPoint
class AudioCaptureService : Service() {

    @Inject lateinit var contextTriggerManager: ContextTriggerManager
    @Inject lateinit var voskAsrEngine: VoskAsrEngine
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope

    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        observeContextAndCapture()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        captureJob?.cancel()
        releaseAudioRecord()
        super.onDestroy()
    }

    // ─── Private ──────────────────────────────────────────────────────────────

    private fun observeContextAndCapture() {
        appScope.launch {
            contextTriggerManager.isArmed.collect { armed ->
                if (armed) {
                    Timber.d("AudioCaptureService: context armed, starting capture")
                    startCapture()
                } else {
                    Timber.d("AudioCaptureService: context disarmed, pausing capture")
                    pauseCapture()
                }
            }
        }
    }

    private fun startCapture() {
        if (!hasAudioPermission()) {
            Timber.w("RECORD_AUDIO permission not granted — cannot start capture")
            return
        }

        captureJob?.cancel()
        captureJob = appScope.launch {
            val record = buildAudioRecord() ?: return@launch
            audioRecord = record

            record.startRecording()
            val buffer = ShortArray(BUFFER_SIZE_SHORTS)

            while (isActive && contextTriggerManager.isArmed.value) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    voskAsrEngine.feedAudio(buffer.copyOf(read))
                }
            }

            record.stop()
        }
    }

    private fun pauseCapture() {
        captureJob?.cancel()
        captureJob = null
        releaseAudioRecord()
        voskAsrEngine.reset()
    }

    private fun buildAudioRecord(): AudioRecord? {
        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT
        )
        if (minBuffer == AudioRecord.ERROR_BAD_VALUE) {
            Timber.e("AudioRecord config unsupported on this device")
            return null
        }
        return AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            CHANNEL_CONFIG,
            AUDIO_FORMAT,
            maxOf(minBuffer, BUFFER_SIZE_BYTES)
        )
    }

    private fun releaseAudioRecord() {
        audioRecord?.apply {
            stop()
            release()
        }
        audioRecord = null
    }

    private fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    companion object {
        const val SAMPLE_RATE = 16_000         // Vosk requires 16kHz
        const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

        // 160ms window — Vosk optimal chunk for streaming recognition
        const val CHUNK_DURATION_MS = 160
        const val BUFFER_SIZE_SHORTS = SAMPLE_RATE * CHUNK_DURATION_MS / 1000
        const val BUFFER_SIZE_BYTES = BUFFER_SIZE_SHORTS * 2  // Short = 2 bytes

        fun startService(context: Context) {
            context.startForegroundService(Intent(context, AudioCaptureService::class.java))
        }

        fun stopService(context: Context) {
            context.stopService(Intent(context, AudioCaptureService::class.java))
        }
    }
}
