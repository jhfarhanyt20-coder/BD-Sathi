package com.bdcoder.sathi.reminder

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.data.VoiceClips
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.resume

/**
 * Rings a reminder until someone answers: lights the screen, plays the alarm tone, then
 * the family member's own recording (if any) and the phone's voice naming the medicine.
 * This repeats [ROUNDS] times. It stops at once when the dose is marked taken, snoozed or
 * skipped. Several medicines due together are named one after another in each round.
 * Runs as a short foreground job with its own small note, so the dose notifications
 * (with their buttons) are never touched.
 */
class ReminderService : Service() {
    companion object {
        const val ROUNDS = 4
        private const val GAP_MS = 6_000L
        private const val TONE_MS = 4_000L

        /** the running job, so answering a dose can stop the sound right away */
        @Volatile private var current: ReminderService? = null

        fun start(context: Context, medId: Long, time: LocalTime, date: String): Boolean = runCatching {
            val i = Intent(context, ReminderService::class.java)
                .putExtra(Alarms.EXTRA_MED, medId).putExtra(Alarms.EXTRA_TIME, time.toString())
                .putExtra(Alarms.EXTRA_DATE, date)
            context.startForegroundService(i)
            true
        }.getOrDefault(false)

        /** The Settings test page was closed. */
        fun stopTest() {
            current?.let { s -> s.scope.launch { s.doses.removeAll { it.medId == 0L }; if (s.open().isEmpty()) s.finishAll() } }
        }

        /** A dose was answered (taken, skipped or snoozed): stop ringing for it. */
        fun answered(medId: Long, time: LocalTime) {
            current?.let { s -> s.scope.launch { s.drop(medId, time) } }
        }
    }

    private data class Dose(val medId: Long, val time: LocalTime, val date: LocalDate)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val doses = linkedSetOf<Dose>()
    private var job: Job? = null
    private var player: MediaPlayer? = null
    private var wake: PowerManager.WakeLock? = null
    /** the alarm volume before we lifted it from 0 (put back when done) */
    private var oldVolume: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // always become foreground first: Android requires it within seconds of starting
        val note = Notifier.speaking(this)
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(Notifier.SPEAKING_ID, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE)
            else startForeground(Notifier.SPEAKING_ID, note)
        } catch (_: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }
        current = this
        Store.init(this)
        val medId = intent?.getLongExtra(Alarms.EXTRA_MED, -1) ?: -1
        val time = runCatching { LocalTime.parse(intent?.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull()
        val date = runCatching { LocalDate.parse(intent?.getStringExtra(Alarms.EXTRA_DATE)) }.getOrDefault(LocalDate.now())
        // medId 0 is the Settings test (a sample medicine that is not saved)
        if (medId >= 0 && time != null) doses += Dose(medId, time, date)
        wakeScreen()
        if (oldVolume == null) oldVolume = Volume.liftIfSilent(this)
        if (job?.isActive != true) job = scope.launch { ring() }
        return START_NOT_STICKY
    }

    /** Doses nobody has answered yet. */
    private fun open(): List<Dose> {
        val data = Store.current
        doses.removeAll { d -> d.medId != 0L && (data.medicine(d.medId) == null || data.log(d.medId, d.date, d.time) != null) }
        return doses.toList()
    }

    private fun drop(medId: Long, time: LocalTime) {
        doses.removeAll { it.medId == medId && (it.time == time || medId == 0L) }
        if (open().isEmpty()) finishAll()
    }

    private suspend fun ring() {
        for (round in 1..ROUNDS) {
            if (open().isEmpty()) break
            wakeScreen()
            tone()
            val data = Store.current
            for (d in open()) {
                if (!data.voiceOn) continue
                if (d.medId == 0L) {
                    speak(L.speech("", L.t("পরীক্ষার ওষুধ", "Test medicine"), L.t("১টা", "1 tablet"),
                        com.bdcoder.sathi.data.Food.AFTER, data.bangla), data.bangla, data.speechRate)
                    continue
                }
                val med = data.medicine(d.medId) ?: continue
                val profile = data.profile(med.profileId)
                profile?.voiceFile?.let { VoiceClips.file(this, it) }?.takeIf { it.isFile }?.let { play(it.path) }
                if (open().none { it == d }) continue
                speak(L.speech(profile?.name ?: "", med.name, med.doseFor(d.time), med.food, data.bangla), data.bangla, data.speechRate)
            }
            if (round < ROUNDS) delay(GAP_MS)
        }
        finishAll()
    }

    /** Turns the screen on for a moment, also when the alarm page cannot open. */
    @Suppress("DEPRECATION")
    private fun wakeScreen() {
        runCatching {
            wake?.takeIf { it.isHeld }?.release()
            val pm = getSystemService(PowerManager::class.java)
            wake = pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE, "BDSathi:reminder").apply { acquire(30_000) }
        }
    }

    private suspend fun tone() {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) ?: return
        val p = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@ReminderService, uri)
                isLooping = true
                prepare()
                start()
            }
        }.getOrNull() ?: return
        player = p
        delay(TONE_MS)
        stopPlayer()
    }

    private suspend fun play(path: String) {
        val p = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                setDataSource(path)
                prepare()
            }
        }.getOrNull() ?: return
        player = p
        withTimeoutOrNull(VoiceClips.MAX_MS + 2_000L) {
            suspendCancellableCoroutine { cont ->
                p.setOnCompletionListener { if (cont.isActive) cont.resume(Unit) }
                p.setOnErrorListener { _, _, _ -> if (cont.isActive) cont.resume(Unit); true }
                runCatching { p.start() }.onFailure { if (cont.isActive) cont.resume(Unit) }
            }
        }
        stopPlayer()
    }

    private suspend fun speak(text: String, bangla: Boolean, rate: Float) {
        withTimeoutOrNull(20_000) {
            suspendCancellableCoroutine { cont -> Voice.say(this@ReminderService, text, bangla, rate) { if (cont.isActive) cont.resume(Unit) } }
        }
    }

    private fun stopPlayer() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    private fun finishAll() {
        job?.cancel()
        stopPlayer()
        Volume.restore(this, oldVolume)
        oldVolume = null
        runCatching { wake?.takeIf { it.isHeld }?.release() }
        if (current === this) current = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTimeout(startId: Int, fgsType: Int) = finishAll()

    override fun onDestroy() {
        stopPlayer()
        runCatching { wake?.takeIf { it.isHeld }?.release() }
        if (current === this) current = null
        scope.cancel()
        super.onDestroy()
    }
}
