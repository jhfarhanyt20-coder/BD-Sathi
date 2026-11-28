package com.bdcoder.sathi.reminder

import android.Manifest
import android.annotation.SuppressLint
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
import com.bdcoder.sathi.L
import com.bdcoder.sathi.MainActivity
import com.bdcoder.sathi.R
import com.bdcoder.sathi.data.Medicine
import java.time.LocalTime

object Notifier {
    const val CH_DOSE = "dose_alarm"
    const val CH_STOCK = "stock"

    fun channels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        val alarm = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        nm.createNotificationChannel(NotificationChannel(CH_DOSE,
            L.t("ওষুধের সময়", "Medicine time"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = L.t("ওষুধ খাওয়ার সময় হলে জানায়", "Rings when a medicine is due")
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), alarm)
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 400, 250, 400)
        })
        nm.createNotificationChannel(NotificationChannel(CH_STOCK,
            L.t("ওষুধ কিনতে হবে", "Buy medicine"), NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun allowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
            Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun doseId(medId: Long, time: LocalTime): Int = (medId * 1440 + time.hour * 60 + time.minute).toInt()

    private fun action(context: Context, act: String, med: Long, time: LocalTime, date: String, code: Int) =
        PendingIntent.getBroadcast(context, code,
            Intent(context, ActionReceiver::class.java).setAction(act)
                .putExtra(Alarms.EXTRA_MED, med).putExtra(Alarms.EXTRA_TIME, time.toString())
                .putExtra(Alarms.EXTRA_DATE, date),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    @SuppressLint("MissingPermission") // allowed() checks POST_NOTIFICATIONS first
    fun dose(context: Context, med: Medicine, person: String, time: LocalTime, date: String) {
        if (!allowed(context)) return
        val id = doseId(med.id, time)
        val open = PendingIntent.getActivity(context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val who = if (person == "নিজে") "" else "$person · "
        val detail = listOf(med.dose, L.food(med.food)).filter { it.isNotBlank() }.joinToString(" · ")
        val n = NotificationCompat.Builder(context, CH_DOSE)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle("$who${med.name} · ${L.time(time)}")
            .setContentText(detail.ifBlank { L.t("ওষুধ খাওয়ার সময়", "Time for your medicine") })
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, L.t("খেয়েছি", "Taken"), action(context, ActionReceiver.TAKEN, med.id, time, date, id * 4 + 1))
            .addAction(0, L.t("১০ মিনিট পরে", "In 10 min"), action(context, ActionReceiver.SNOOZE, med.id, time, date, id * 4 + 2))
            .addAction(0, L.t("বাদ দিন", "Skip"), action(context, ActionReceiver.SKIP, med.id, time, date, id * 4 + 3))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, n) }
    }

    @SuppressLint("MissingPermission") // allowed() checks POST_NOTIFICATIONS first
    fun lowStock(context: Context, med: Medicine, person: String) {
        if (!allowed(context)) return
        val left = L.digits((med.stock ?: 0).toString())
        val who = if (person == "নিজে") "" else " ($person)"
        val n = NotificationCompat.Builder(context, CH_STOCK)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle(L.t("${med.name}$who কিনতে হবে", "Buy ${med.name}$who soon"))
            .setContentText(L.t("আর মাত্র $left টা বাকি আছে।", "Only $left left."))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify((med.id * 7 + 3).toInt() or 0x40000000, n) }
    }

    fun clear(context: Context, medId: Long, time: LocalTime) {
        NotificationManagerCompat.from(context).cancel(doseId(medId, time))
    }
}
