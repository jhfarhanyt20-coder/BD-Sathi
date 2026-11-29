package com.bdcoder.sathi.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.data.VoiceClips
import java.time.LocalTime

/**
 * Says the reminders aloud: the family member's own recorded message (if any), then the
 * phone's voice says which medicine. Several reminders at the same minute are spoken one
 * after another. Runs as a short foreground job with its own small "speaking" note, so
 * the dose notifications (with their buttons) are never touched.
 */
class ReminderService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private val queue = ArrayDeque<Pair<String?, String>>() // (recorded clip path, sentence)
    private var busy = false
    private var lastStartId = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        // always become foreground first: Android requires it within seconds of starting
        val note = Notifier.speaking(this)
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(Notifier.SPEAKING_ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
            else startForeground(Notifier.SPEAKING_ID, note)
        } catch (_: Exception) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        Store.init(this)
        val data = Store.current
        val med = data.medicine(intent?.getLongExtra(Alarms.EXTRA_MED, -1) ?: -1)
        val time = runCatching { LocalTime.parse(intent?.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull()
        if (med != null && time != null) {
            val profile = data.profile(med.profileId)
            val clip = profile?.voiceFile?.let { VoiceClips.file(this, it) }?.takeIf { it.isFile }?.path
            queue.addLast(clip to L.speech(profile?.name ?: "", med.name, med.dose, med.food, data.bangla))
        }
        // safety: a short job never runs long
        main.removeCallbacks(giveUp)
        main.postDelayed(giveUp, 90_000)
        next()
        return START_NOT_STICKY
    }

    private val giveUp = Runnable { queue.clear(); busy = false; finishAll() }

    private fun next() {
        if (busy) return
        val item = queue.removeFirstOrNull() ?: return finishAll()
        busy = true
        val data = Store.current
        val speak = { Voice.say(this, item.second, data.bangla, data.speechRate) { main.post { busy = false; next() } } }
        val clip = item.first
        if (clip != null) play(clip, speak) else speak()
    }

    private fun play(path: String, then: () -> Unit) {
        val p = MediaPlayer()
        player = p
        var done = false
        val after = { if (!done) { done = true; runCatching { p.release() }; if (player === p) player = null; then() } }
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            p.setDataSource(path)
            p.setOnCompletionListener { after() }
            p.setOnErrorListener { _, _, _ -> after(); true }
            p.prepare()
            p.start()
            main.postDelayed({ after() }, VoiceClips.MAX_MS + 2_000L)
        } catch (_: Exception) {
            after()
        }
    }

    private fun finishAll() {
        runCatching { player?.release() }
        player = null
        main.removeCallbacks(giveUp)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(lastStartId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        queue.clear()
        busy = false
        finishAll()
    }

    override fun onDestroy() {
        runCatching { player?.release() }
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        fun start(context: Context, medId: Long, time: LocalTime): Boolean = runCatching {
            val i = Intent(context, ReminderService::class.java)
                .putExtra(Alarms.EXTRA_MED, medId).putExtra(Alarms.EXTRA_TIME, time.toString())
            context.startForegroundService(i)
            true
        }.getOrDefault(false)
    }
}
