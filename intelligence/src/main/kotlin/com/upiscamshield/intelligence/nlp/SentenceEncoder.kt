package com.upiscamshield.intelligence.nlp

import android.content.Context
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.upiscamshield.domain.model.IntentScore
import com.upiscamshield.domain.model.ScamCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import java.nio.FloatBuffer
import java.nio.LongBuffer
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * SentenceEncoder
 *
 * Converts text to dense embedding vectors using the quantized
 * all-MiniLM-L6-v2 model via ONNX Runtime Android.
 *
 * Model: all-MiniLM-L6-v2 (quantized INT8)
 *  - Size: ~22MB
 *  - Output: 384-dimensional float vector
 *  - Input: token_ids (int64), attention_mask (int64)
 *  - Place in: assets/minilm_quantized.onnx
 *
 * Tokenization: Uses a pre-built WordPiece vocabulary JSON.
 *  - Full BERT tokenizer is expensive; we use a lightweight approximation
 *    sufficient for scam phrase matching at this scoring stage.
 *
 * Performance: ~20-50ms per inference on mid-range Android SoC (no GPU needed).
 */
@Singleton
class SentenceEncoder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenizer: WordPieceTokenizer
) {
    private var ortEnvironment: OrtEnvironment? = null
    private var ortSession: OrtSession? = null
    private var isReady = false

    companion object {
        private const val MODEL_ASSET = "minilm_quantized.onnx"
        private const val MAX_SEQUENCE_LENGTH = 128
        private const val EMBEDDING_DIM = 384
    }

    fun initialize() {
        if (isReady) return
        try {
            val modelBytes = context.assets.open(MODEL_ASSET).readBytes()
            ortEnvironment = OrtEnvironment.getEnvironment()
            ortSession = ortEnvironment!!.createSession(
                modelBytes,
                OrtSession.SessionOptions().apply {
                    setIntraOpNumThreads(2)
                    setInterOpNumThreads(1)
                }
            )
            isReady = true
            Timber.i("SentenceEncoder initialized with model: $MODEL_ASSET")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize SentenceEncoder ONNX session")
        }
    }

    /**
     * Encode [text] into a 384-dimensional float embedding vector.
     * Returns null if the model is not initialized or inference fails.
     */
    fun encode(text: String): FloatArray? {
        if (!isReady || ortSession == null) {
            Timber.w("SentenceEncoder not ready")
            return null
        }

        return try {
            val (inputIds, attentionMask) = tokenizer.tokenize(text, MAX_SEQUENCE_LENGTH)
            runInference(inputIds, attentionMask)
        } catch (e: Exception) {
            Timber.e(e, "Inference failed for: $text")
            null
        }
    }

    private fun runInference(inputIds: LongArray, attentionMask: LongArray): FloatArray? {
        val env = ortEnvironment ?: return null
        val session = ortSession ?: return null

        val shape = longArrayOf(1L, inputIds.size.toLong())

        val inputIdsTensor = OnnxTensor.createTensor(
            env, LongBuffer.wrap(inputIds), shape
        )
        val attentionTensor = OnnxTensor.createTensor(
            env, LongBuffer.wrap(attentionMask), shape
        )

        val inputs = mapOf(
            "input_ids" to inputIdsTensor,
            "attention_mask" to attentionTensor
        )

        val output = session.run(inputs)

        // Extract last_hidden_state → mean pooling → L2 normalize
        val hiddenState = output[0].value as Array<Array<FloatArray>>
        val seqLen = hiddenState[0].size
        val embedding = meanPool(hiddenState[0], attentionMask.toList(), seqLen)
        l2Normalize(embedding)

        inputIdsTensor.close()
        attentionTensor.close()
        output.close()

        return embedding
    }

    /** Mean pool the token embeddings, weighted by attention mask. */
    private fun meanPool(
        hiddenStates: Array<FloatArray>,
        attentionMask: List<Long>,
        seqLen: Int
    ): FloatArray {
        val pooled = FloatArray(EMBEDDING_DIM)
        var count = 0f
        for (i in 0 until seqLen) {
            if (attentionMask[i] == 1L) {
                for (j in 0 until EMBEDDING_DIM) {
                    pooled[j] += hiddenStates[i][j]
                }
                count++
            }
        }
        if (count > 0f) {
            for (j in 0 until EMBEDDING_DIM) pooled[j] /= count
        }
        return pooled
    }

    /** In-place L2 normalization. */
    private fun l2Normalize(vec: FloatArray) {
        val norm = sqrt(vec.fold(0f) { acc, v -> acc + v * v })
        if (norm > 0f) {
            for (i in vec.indices) vec[i] /= norm
        }
    }

    fun release() {
        ortSession?.close()
        ortEnvironment?.close()
        isReady = false
    }
}

/**
 * Compute cosine similarity between two L2-normalized vectors.
 * For L2-normalized vectors, dot product == cosine similarity.
 */
fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
    require(a.size == b.size) { "Vector dimensions must match: ${a.size} vs ${b.size}" }
    return a.zip(b).fold(0f) { acc, (x, y) -> acc + x * y }
}
