package com.upiscamshield.intelligence.nlp

import android.content.Context
import com.upiscamshield.domain.model.IntentScore
import com.upiscamshield.domain.model.ScamCategory
import com.upiscamshield.domain.model.TranscriptChunk
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * IntentAnalyzer
 *
 * Core NLP pipeline: given a [TranscriptChunk], produces an [IntentScore]
 * by comparing the transcript embedding against pre-embedded scam patterns.
 *
 * Scam Pattern Database:
 *  - Loaded from assets/scam_patterns.json at startup
 *  - Each pattern has: text, category, pre-computed embedding (float[384])
 *  - Pre-computing embeddings at build time avoids runtime inference cost
 *    for every incoming utterance vs. every pattern
 *
 * Pattern matching strategy:
 *  1. Encode incoming transcript via [SentenceEncoder]
 *  2. Compute cosine similarity vs. all scam pattern embeddings
 *  3. Return highest match + category
 *  4. Score ≥ SCAM_SIMILARITY_THRESHOLD → flagged
 */
@Singleton
class IntentAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val encoder: SentenceEncoder
) {
    private val scamPatterns = mutableListOf<ScamPattern>()

    private val _intentScores = MutableSharedFlow<IntentScore>(extraBufferCapacity = 16)
    val intentScores: SharedFlow<IntentScore> = _intentScores.asSharedFlow()

    companion object {
        private const val PATTERNS_ASSET = "scam_patterns.json"
        private const val SCAM_SIMILARITY_THRESHOLD = 0.65f
        private const val MIN_TRANSCRIPT_WORDS = 3  // Ignore very short utterances
    }

    data class ScamPattern(
        val text: String,
        val category: ScamCategory,
        val embedding: FloatArray
    )

    fun initialize() {
        encoder.initialize()
        loadPatterns()
    }

    /**
     * Analyze a [TranscriptChunk] for scam intent.
     * Call from a coroutine; will suspend briefly for ONNX inference.
     */
    fun analyze(chunk: TranscriptChunk) {
        // Only analyze final results (not partials) to save CPU
        if (!chunk.isFinal) return
        if (chunk.text.split(" ").size < MIN_TRANSCRIPT_WORDS) return

        val embedding = encoder.encode(chunk.text) ?: run {
            Timber.w("IntentAnalyzer: encoding failed for: ${chunk.text}")
            return
        }

        val best = findBestMatch(embedding)
        val score = IntentScore(
            score = best?.similarity ?: 0f,
            category = best?.category ?: ScamCategory.UNKNOWN,
            matchedPattern = best?.text,
            similarity = best?.similarity ?: 0f,
            transcript = chunk.text
        )

        _intentScores.tryEmit(score)

        if (score.score >= SCAM_SIMILARITY_THRESHOLD) {
            Timber.w("SCAM DETECTED [${score.category}] score=${score.score} '${chunk.text}'")
        }
    }

    // ─── Private ──────────────────────────────────────────────────────────────

    private data class MatchResult(
        val text: String,
        val category: ScamCategory,
        val similarity: Float
    )

    private fun findBestMatch(queryEmbedding: FloatArray): MatchResult? {
        if (scamPatterns.isEmpty()) return null

        return scamPatterns
            .map { pattern ->
                MatchResult(
                    text = pattern.text,
                    category = pattern.category,
                    similarity = cosineSimilarity(queryEmbedding, pattern.embedding)
                )
            }
            .maxByOrNull { it.similarity }
    }

    private fun loadPatterns() {
        try {
            val json = context.assets.open(PATTERNS_ASSET)
                .bufferedReader()
                .use { it.readText() }

            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj: JSONObject = arr.getJSONObject(i)
                val text = obj.getString("text")
                val category = ScamCategory.valueOf(
                    obj.getString("category").uppercase()
                )
                val embArray = obj.getJSONArray("embedding")
                val embedding = FloatArray(embArray.length()) { j ->
                    embArray.getDouble(j).toFloat()
                }
                scamPatterns.add(ScamPattern(text, category, embedding))
            }
            Timber.i("IntentAnalyzer: loaded ${scamPatterns.size} scam patterns")
        } catch (e: Exception) {
            Timber.e(e, "Failed to load scam patterns from $PATTERNS_ASSET")
            // Fallback: encode patterns at runtime (slower but functional)
            loadFallbackPatterns()
        }
    }

    /**
     * Runtime fallback: encode patterns using the ONNX model.
     * Used when pre-computed embeddings are unavailable.
     */
    private fun loadFallbackPatterns() {
        FALLBACK_PATTERNS.forEach { (text, category) ->
            val embedding = encoder.encode(text)
            if (embedding != null) {
                scamPatterns.add(ScamPattern(text, category, embedding))
            }
        }
        Timber.i("IntentAnalyzer: loaded ${scamPatterns.size} fallback patterns via ONNX")
    }

    companion object {
        /** Seed patterns — covers the most common UPI social engineering scripts. */
        val FALLBACK_PATTERNS = listOf(
            Pair("send money to verify your account", ScamCategory.BANK_IMPERSONATION),
            Pair("share your OTP with me right now", ScamCategory.OTP_FRAUD),
            Pair("your KYC has expired please update it", ScamCategory.KYC_SCAM),
            Pair("aapka KYC expire ho gaya hai", ScamCategory.KYC_SCAM),
            Pair("OTP share karo turant warna account band ho jayega", ScamCategory.OTP_FRAUD),
            Pair("refund ke liye pehle payment karo", ScamCategory.REFUND_TRICK),
            Pair("you have won a lottery please pay processing fee", ScamCategory.LOTTERY_SCAM),
            Pair("bank officer calling about suspicious transaction", ScamCategory.BANK_IMPERSONATION),
            Pair("your phone has a virus call this number immediately", ScamCategory.TECH_SUPPORT),
            Pair("double your money guaranteed investment scheme", ScamCategory.INVESTMENT_FRAUD),
            Pair("to get the refund please send a small amount first", ScamCategory.REFUND_TRICK),
            Pair("I am from cyber crime department your account will be blocked", ScamCategory.BANK_IMPERSONATION),
            Pair("mera ek rupaya bhejo verification ke liye", ScamCategory.REFUND_TRICK),
        )
    }
}
