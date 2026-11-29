package com.bdcoder.sathi.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.bdcoder.sathi.AlarmActivity
import com.bdcoder.sathi.L
import com.bdcoder.sathi.MainActivity
import com.bdcoder.sathi.R
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.Photos
import java.time.LocalTime

object Notifier {
    /** v2: alarm sound and lock-screen display (a channel's sound cannot change later) */
    const val CH_DOSE = "dose_alarm_v2"
    /**
     * Same as CH_DOSE but without its own sound, used while the ringing job plays the tone.
     * It must stay a normal high-priority alert: a "silent" notification never opens the
     * full-screen alarm page over the lock screen.
     */
    const val CH_DOSE_RINGING = "dose_ringing_v1"
    const val CH_STOCK = "stock"
    const val CH_SPEAKING = "speaking"
    /** the small "speaking" note of the voice job (dose notes have their own ids) */
    const val SPEAKING_ID = 0x51A7

    fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        runCatching { nm.deleteNotificationChannel("dose_alarm") }
        val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        nm.createNotificationChannel(NotificationChannel(CH_DOSE,
            L.t("ওষুধের সময়", "Medicine time"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = L.t("ওষুধ খাওয়ার সময় হলে জানায়", "Rings when a medicine is due")
            setSound(sound, alarm)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        })
        nm.createNotificationChannel(NotificationChannel(CH_DOSE_RINGING,
            L.t("ওষুধের সময় (এলার্ম চলাকালীন)", "Medicine time (while ringing)"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = L.t("এলার্মের সুর অ্যাপ নিজে বাজায়, তাই এই নোটের নিজের শব্দ নেই", "The app plays the alarm tone itself")
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setBypassDnd(true)
        })
        nm.createNotificationChannel(NotificationChannel(CH_STOCK,
            L.t("ওষুধ কিনতে হবে", "Buy medicine"), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_SPEAKING,
            L.t("কথা বলে মনে করানো", "Speaking the reminder"), NotificationManager.IMPORTANCE_LOW).apply {
            setSound(null, null)
            setShowBadge(false)
        })
    }

    /** Shown while the reminder is being said aloud. */
    fun speaking(context: Context): Notification =
        NotificationCompat.Builder(context, CH_SPEAKING)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle(L.t("BD সাথী মনে করাচ্ছে...", "BD Sathi is reminding you..."))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** The full-screen alarm page may open over the lock screen. */
    fun fullScreenAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 34 || context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()

    fun doseId(medId: Long, time: LocalTime): Int = (medId * 1440 + time.hour * 60 + time.minute).toInt()

    private fun action(context: Context, act: String, med: Long, time: LocalTime, date: String, code: Int) =
        PendingIntent.getBroadcast(context, code,
            Intent(context, ActionReceiver::class.java).setAction(act)
                .putExtra(Alarms.EXTRA_MED, med).putExtra(Alarms.EXTRA_TIME, time.toString())
                .putExtra(Alarms.EXTRA_DATE, date),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun alarmPage(context: Context, med: Long, time: LocalTime, date: String, test: Boolean = false): PendingIntent =
        PendingIntent.getActivity(context, doseId(med, time),
            Intent(context, AlarmActivity::class.java)
                .putExtra(Alarms.EXTRA_MED, med).putExtra(Alarms.EXTRA_TIME, time.toString())
                .putExtra(Alarms.EXTRA_DATE, date).putExtra(AlarmActivity.EXTRA_TEST, test)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** The dose notification: photo, name, time and the three buttons. */
    fun build(context: Context, med: Medicine, person: String, time: LocalTime, date: String, test: Boolean = false,
              silent: Boolean = false): Notification {
        val id = doseId(med.id, time)
        val page = alarmPage(context, med.id, time, date, test)
        val who = if (person == "নিজে") "" else "$person · "
        val detail = listOf(med.doseFor(time), L.food(med.food)).filter { it.isNotBlank() }.joinToString(" · ")
        val photo = Photos.load(context, med.photo, 900)
        val b = NotificationCompat.Builder(context, if (silent) CH_DOSE_RINGING else CH_DOSE)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle("$who${med.name} · ${L.time(time)}")
            .setContentText(detail.ifBlank { L.t("ওষুধ খাওয়ার সময়", "Time for your medicine") })
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(page)
            .setFullScreenIntent(page, true)
            .setAutoCancel(true)
            .setOngoing(false)
            .addAction(0, L.t("খেয়েছি", "Taken"), action(context, ActionReceiver.TAKEN, med.id, time, date, id * 4 + 1))
            .addAction(0, L.t("১০ মিনিট পরে", "In 10 min"), action(context, ActionReceiver.SNOOZE, med.id, time, date, id * 4 + 2))
            .addAction(0, L.t("বাদ দিন", "Skip"), action(context, ActionReceiver.SKIP, med.id, time, date, id * 4 + 3))
        if (photo != null) {
            b.setLargeIcon(photo)
            b.setStyle(NotificationCompat.BigPictureStyle().bigPicture(photo).setSummaryText(detail))
        }
        return b.build()
    }

    @SuppressLint("MissingPermission") // allowed() checks POST_NOTIFICATIONS first
    fun show(context: Context, id: Int, n: Notification) {
        if (!allowed(context)) return
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    fun dose(context: Context, med: Medicine, person: String, time: LocalTime, date: String, test: Boolean = false,
             silent: Boolean = false) =
        show(context, doseId(med.id, time), build(context, med, person, time, date, test, silent))

    fun lowStock(context: Context, med: Medicine, person: String) {
        val left = L.digits((med.stock ?: 0).toString())
        val who = if (person == "নিজে") "" else " ($person)"
        val open = PendingIntent.getActivity(context, 7, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CH_STOCK)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle(L.t("${med.name}$who কিনতে হবে", "Buy ${med.name}$who soon"))
            .setContentText(L.t("আর মাত্র $left টা বাকি আছে।", "Only $left left."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .also { b -> Photos.load(context, med.photo, 300)?.let { b.setLargeIcon(it) } }
            .build()
        show(context, (med.id * 7 + 3).toInt() or 0x40000000, n)
    }

    fun clear(context: Context, medId: Long, time: LocalTime) {
        NotificationManagerCompat.from(context).cancel(doseId(medId, time))
    }
}
