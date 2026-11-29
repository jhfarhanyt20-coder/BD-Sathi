package com.bdcoder.sathi.reminder

import android.content.Context
import android.media.AudioManager

/**
 * The alarm volume. Reminders play on the alarm volume, so if it is 0 nothing is heard.
 * The app warns about it, can turn it up with one tap, and while a reminder rings with
 * the volume at 0 it uses a medium level for that moment only (then puts it back).
 */
object Volume {
    private fun am(context: Context) = context.getSystemService(AudioManager::class.java)

    /** 0..1 share of the maximum alarm volume */
    fun level(context: Context): Float = runCatching {
        val a = am(context)
        a.getStreamVolume(AudioManager.STREAM_ALARM).toFloat() / a.getStreamMaxVolume(AudioManager.STREAM_ALARM).coerceAtLeast(1)
    }.getOrDefault(1f)

    /** too quiet to be noticed by someone in another room */
    fun tooLow(context: Context): Boolean = level(context) < 0.3f

    fun raise(context: Context, share: Float = 0.8f) {
        runCatching {
            val a = am(context)
            val max = a.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            a.setStreamVolume(AudioManager.STREAM_ALARM, (max * share).toInt().coerceIn(1, max), 0)
        }
    }

    /** While ringing: a silent alarm volume is lifted to a medium level. Returns the old volume to put back, or null. */
    fun liftIfSilent(context: Context): Int? = runCatching {
        val a = am(context)
        val now = a.getStreamVolume(AudioManager.STREAM_ALARM)
        if (now > 0) return null
        val max = a.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        a.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.6f).toInt().coerceAtLeast(1), 0)
        now
    }.getOrNull()

    fun restore(context: Context, old: Int?) {
        if (old == null) return
        runCatching { am(context).setStreamVolume(AudioManager.STREAM_ALARM, old, 0) }
    }
}
