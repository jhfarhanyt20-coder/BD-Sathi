package com.bdcoder.sathi.reminder

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/** Says a sentence with the phone's own text-to-speech (free, works offline when a Bangla voice is installed). */
object Voice {
    val BANGLA: Locale = Locale.forLanguageTag("bn-BD")

    /**
     * Speaks [text] and calls [done] when it finished, failed or took too long.
     * [done] gets false when no Bangla (or English) voice is available.
     */
    fun say(context: Context, text: String, bangla: Boolean, rate: Float = 0.85f, done: (Boolean) -> Unit = {}) {
        var tts: TextToSpeech? = null
        var finished = false
        fun finish(ok: Boolean) {
            if (finished) return
            finished = true
            runCatching { tts?.shutdown() }
            done(ok)
        }
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) { finish(false); return@TextToSpeech }
            val wanted = if (bangla) BANGLA else Locale.ENGLISH
            var result = engine.setLanguage(wanted)
            if (bangla && result < TextToSpeech.LANG_AVAILABLE) result = engine.setLanguage(Locale.forLanguageTag("bn"))
            if (result < TextToSpeech.LANG_AVAILABLE) { finish(false); return@TextToSpeech }
            engine.setSpeechRate(rate)
            engine.setPitch(1.05f)
            // speak on the alarm stream: it is heard even when media volume is low
            engine.setAudioAttributes(android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_ALARM)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) = finish(true)
                @Deprecated("Deprecated in Java")
                override fun onError(id: String?) = finish(false)
            })
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sathi")
        }
    }

    /** True when the phone has a Bangla voice. */
    fun hasBangla(context: Context, result: (Boolean) -> Unit) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context.applicationContext) { status ->
            val ok = status == TextToSpeech.SUCCESS && tts != null &&
                tts!!.isLanguageAvailable(BANGLA) >= TextToSpeech.LANG_AVAILABLE
            runCatching { tts?.shutdown() }
            result(ok)
        }
    }
}
