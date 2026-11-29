package com.bdcoder.sathi.data

import android.content.Context
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Reads the medicine name printed on a strip or box photo, on the phone itself
 * (Google ML Kit, free, offline). The biggest printed words are usually the brand name.
 */
object NameReader {
    /** words printed on every strip that are never the name */
    private val NOT_NAMES = setOf(
        "tablet", "tablets", "tab", "capsule", "capsules", "cap", "syrup", "suspension", "injection", "mg", "ml", "mcg",
        "usp", "bp", "ip", "each", "contains", "film", "coated", "exp", "mfg", "mfd", "batch", "lot", "price", "mrp",
        "ltd", "limited", "pharma", "pharmaceuticals", "pharmaceutical", "laboratories", "inc", "plc", "bangladesh",
        "store", "below", "keep", "out", "reach", "children", "dose", "use", "only", "rx", "manufactured", "by", "of",
        "the", "and", "for", "dar", "reg", "no", "strip", "pack", "x", "per", "oral", "dispersible", "extended", "release",
    )

    /** Pure scoring, unit-tested: lines with their text height -> best name guesses. */
    fun pick(lines: List<Pair<String, Int>>, max: Int = 3): List<String> =
        lines.mapNotNull { (raw, height) ->
            val text = raw.trim().trim { !it.isLetterOrDigit() }.replace(Regex("\\s+"), " ")
            val letters = text.count { it.isLetter() }
            val words = text.lowercase().split(" ").filter { it.isNotBlank() }
            when {
                letters < 3 || text.length > 28 -> null
                words.all { w -> w.trim { !it.isLetter() } in NOT_NAMES || w.none { it.isLetter() } } -> null
                // "500 mg", "Batch 123" and the like
                letters.toFloat() / text.length < 0.5f -> null
                else -> text to (height * 10 + letters.coerceAtMost(12))
            }
        }
            .sortedByDescending { it.second }
            .map { (t, _) -> t.split(" ").joinToString(" ") { w -> if (w.length > 1 && w.all { it.isUpperCase() || !it.isLetter() }) w.lowercase().replaceFirstChar { it.uppercase() } else w } }
            .distinctBy { it.lowercase() }
            .take(max)

    /**
     * Call off the main thread: loading the photo and the reader takes a moment.
     * [result] always arrives on the main thread, and a failure never crashes the app.
     */
    fun read(context: Context, photo: String, result: (List<String>) -> Unit) {
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        try {
            val bmp = Photos.load(context, photo, 1600)
            if (bmp == null) {
                main.post { result(emptyList()) }
                return
            }
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { text ->
                    val lines = text.textBlocks.flatMap { b -> b.lines.map { it.text to (it.boundingBox?.height() ?: 0) } }
                    result(runCatching { pick(lines) }.getOrDefault(emptyList()))
                }
                .addOnFailureListener { result(emptyList()) }
                .addOnCompleteListener { runCatching { recognizer.close() } }
        } catch (_: Throwable) {
            // the name reader is only a help, never a reason to crash
            main.post { result(emptyList()) }
        }
    }
}
