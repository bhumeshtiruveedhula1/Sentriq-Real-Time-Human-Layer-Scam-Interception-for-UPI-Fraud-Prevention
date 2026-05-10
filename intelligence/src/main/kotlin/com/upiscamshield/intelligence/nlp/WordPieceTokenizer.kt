package com.upiscamshield.intelligence.nlp

import javax.inject.Inject
import javax.inject.Singleton

/**
 * WordPieceTokenizer
 *
 * A lightweight WordPiece tokenizer for MiniLM/BERT-compatible models.
 * Loads vocabulary from assets/vocab.txt (standard BERT vocab, 30,522 tokens).
 *
 * This is a simplified implementation sufficient for scam phrase matching.
 * Production systems should use HuggingFace tokenizers native library.
 *
 * Special tokens:
 *  [CLS] = 101, [SEP] = 102, [PAD] = 0, [UNK] = 100
 */
@Singleton
class WordPieceTokenizer @Inject constructor() {

    private val vocab = mutableMapOf<String, Long>()
    private var isLoaded = false

    companion object {
        const val CLS_TOKEN_ID = 101L
        const val SEP_TOKEN_ID = 102L
        const val PAD_TOKEN_ID = 0L
        const val UNK_TOKEN_ID = 100L
    }

    fun loadVocab(vocabLines: List<String>) {
        vocab.clear()
        vocabLines.forEachIndexed { index, token ->
            vocab[token.trim()] = index.toLong()
        }
        isLoaded = true
    }

    /**
     * Tokenize [text] into (input_ids, attention_mask) suitable for BERT-family models.
     *
     * @param text Input string
     * @param maxLength Maximum sequence length (including [CLS] and [SEP])
     */
    fun tokenize(text: String, maxLength: Int = 128): Pair<LongArray, LongArray> {
        val words = text.lowercase().split(Regex("\\s+"))
        val tokens = mutableListOf<Long>()
        tokens.add(CLS_TOKEN_ID)

        for (word in words) {
            val wordTokens = wordPieceEncode(word)
            tokens.addAll(wordTokens)
            if (tokens.size >= maxLength - 1) break  // Leave room for [SEP]
        }
        tokens.add(SEP_TOKEN_ID)

        // Pad to maxLength
        val inputIds = LongArray(maxLength) { i ->
            tokens.getOrElse(i) { PAD_TOKEN_ID }
        }
        val attentionMask = LongArray(maxLength) { i ->
            if (i < tokens.size) 1L else 0L
        }

        return Pair(inputIds, attentionMask)
    }

    private fun wordPieceEncode(word: String): List<Long> {
        if (!isLoaded) return listOf(UNK_TOKEN_ID)

        // Try full word first
        vocab[word]?.let { return listOf(it) }

        // WordPiece subword splitting
        val subTokens = mutableListOf<Long>()
        var start = 0
        var isUnk = false

        while (start < word.length) {
            var end = word.length
            var found = false
            val prefix = if (start == 0) "" else "##"

            while (start < end) {
                val substr = prefix + word.substring(start, end)
                val id = vocab[substr]
                if (id != null) {
                    subTokens.add(id)
                    start = end
                    found = true
                    break
                }
                end--
            }

            if (!found) {
                isUnk = true
                break
            }
        }

        return if (isUnk) listOf(UNK_TOKEN_ID) else subTokens
    }
}
