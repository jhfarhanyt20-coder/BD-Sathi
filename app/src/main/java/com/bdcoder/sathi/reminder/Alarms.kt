package com.bdcoder.sathi.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.bdcoder.sathi.MainActivity
import com.bdcoder.sathi.data.Store
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Sets one alarm per medicine time slot, always for its next occurrence. */
object Alarms {
    const val EXTRA_MED = "med"
    const val EXTRA_TIME = "time"
    const val EXTRA_DATE = "date"

    fun canRingOnTime(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    private fun code(medId: Long, time: LocalTime): Int = (medId * 1440 + time.hour * 60 + time.minute).toInt()

    private fun intent(context: Context, medId: Long, time: LocalTime, date: String?): PendingIntent {
        val i = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_MED, medId).putExtra(EXTRA_TIME, time.toString())
        if (date != null) i.putExtra(EXTRA_DATE, date)
        return PendingIntent.getBroadcast(context, code(medId, time), i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun ring(context: Context, at: LocalDateTime, op: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (canRingOnTime(context)) {
            // shows as an alarm clock, rings at the exact minute even in battery saver
            val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE)
            am.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), op)
        } else {
            // without the "alarms" permission Android may delay it by a few minutes
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, op)
        }
    }

    /** Re-sets every alarm (after a change, a restart or a time change). Safe to call often. */
    fun rescheduleAll(context: Context) {
        val now = LocalDateTime.now()
        val am = context.getSystemService(AlarmManager::class.java)
        for (med in Store.current.medicines) {
            for (time in med.times) {
                val op = intent(context, med.id, time, null)
                val next = Schedule.nextAt(med, time, now)
                if (next == null) am.cancel(op) else ring(context, next, op)
            }
        }
    }

    fun cancel(context: Context, medId: Long, times: List<LocalTime>) {
        val am = context.getSystemService(AlarmManager::class.java)
        times.forEach { am.cancel(intent(context, medId, it, null)) }
    }

    /** Settings "test": rings a sample reminder after [seconds], exactly like a real one. */
    fun test(context: Context, seconds: Long = 60) {
        val i = Intent(context, ReminderReceiver::class.java).putExtra("test", true)
            .putExtra(EXTRA_TIME, LocalTime.now().plusSeconds(seconds).withSecond(0).withNano(0).toString())
        val op = PendingIntent.getBroadcast(context, 999_999, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ring(context, LocalDateTime.now().plusSeconds(seconds), op)
    }

    /** "Remind me in 10 minutes": a one-time alarm for the same dose. */
    fun snooze(context: Context, medId: Long, time: LocalTime, date: String, minutes: Long = 10) {
        val i = Intent(context, ReminderReceiver::class.java)
            .putExtra(EXTRA_MED, medId).putExtra(EXTRA_TIME, time.toString()).putExtra(EXTRA_DATE, date)
            .putExtra("snooze", true)
        val op = PendingIntent.getBroadcast(context, -code(medId, time) - 1, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ring(context, LocalDateTime.now().plusMinutes(minutes), op)
    }
}
