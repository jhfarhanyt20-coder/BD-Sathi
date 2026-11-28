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
 * Plays one reminder: the family member's own recorded message (if any), then the
 * phone's voice says which medicine. Runs as a short foreground job so Android does
 * not cut it off while the phone sleeps; the dose notification stays afterwards.
 */
class ReminderService : Service() {
    private val main = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var running = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(this)
        val medId = intent?.getLongExtra(Alarms.EXTRA_MED, -1) ?: -1
        val time = runCatching { LocalTime.parse(intent?.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull()
        val date = intent?.getStringExtra(Alarms.EXTRA_DATE) ?: java.time.LocalDate.now().toString()
        val data = Store.current
        val med = data.medicine(medId)
        if (med == null || time == null) { stopIfIdle(startId); return START_NOT_STICKY }
        val profile = data.profile(med.profileId)
        val person = profile?.name ?: ""
        val note = Notifier.build(this, med, person, time, date)
        val id = Notifier.doseId(med.id, time)
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(id, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
            else startForeground(id, note)
        } catch (_: Exception) {
            // Android refused the foreground job: still show the reminder
            Notifier.show(this, id, note)
        }
        running++
        val text = L.speech(person, med.name, med.dose, med.food, data.bangla)
        val finishOne = {
            running--
            stopIfIdle(startId)
        }
        // safety: never keep running longer than this
        main.postDelayed({ if (running > 0) { running = 0; stopIfIdle(startId) } }, 45_000)
        val clip = profile?.voiceFile?.let { VoiceClips.file(this, it) }?.takeIf { it.isFile }
        if (clip != null) {
            play(clip.path) { Voice.say(this, text, data.bangla, data.speechRate) { main.post { finishOne() } } }
        } else {
            Voice.say(this, text, data.bangla, data.speechRate) { main.post { finishOne() } }
        }
        return START_NOT_STICKY
    }

    private fun play(path: String, then: () -> Unit) {
        runCatching { player?.release() }
        val p = MediaPlayer()
        player = p
        var done = false
        val next = { if (!done) { done = true; runCatching { p.release() }; if (player === p) player = null; then() } }
        try {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            p.setDataSource(path)
            p.setOnCompletionListener { next() }
            p.setOnErrorListener { _, _, _ -> next(); true }
            p.prepare()
            p.start()
            main.postDelayed({ next() }, VoiceClips.MAX_MS + 2_000L)
        } catch (_: Exception) {
            next()
        }
    }

    private fun stopIfIdle(startId: Int) {
        if (running > 0) return
        runCatching { player?.release() }
        player = null
        // keep the notification with its buttons after the voice is done
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_DETACH)
        stopSelf(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        running = 0
        stopIfIdle(startId)
    }

    override fun onDestroy() {
        runCatching { player?.release() }
        main.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        fun start(context: Context, medId: Long, time: LocalTime, date: String): Boolean = runCatching {
            val i = Intent(context, ReminderService::class.java)
                .putExtra(Alarms.EXTRA_MED, medId).putExtra(Alarms.EXTRA_TIME, time.toString())
                .putExtra(Alarms.EXTRA_DATE, date)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i) else context.startService(i)
            true
        }.getOrDefault(false)
    }
}
