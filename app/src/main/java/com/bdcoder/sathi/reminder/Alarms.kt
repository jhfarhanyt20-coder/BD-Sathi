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
    const val EXTRA_REPEAT = "repeat"

    /** kinds of alarm; the action keeps their PendingIntents apart */
    const val RING = "com.bdcoder.sathi.RING"
    const val SNOOZED = "com.bdcoder.sathi.SNOOZED"
    const val AGAIN = "com.bdcoder.sathi.AGAIN"
    const val TEST = "com.bdcoder.sathi.TEST"

    /** an unanswered reminder rings again this many times, this far apart */
    const val REPEATS = 2
    const val REPEAT_MINUTES = 15L

    fun canRingOnTime(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
    }

    private fun code(medId: Long, time: LocalTime): Int = (medId * 1440 + time.hour * 60 + time.minute).toInt()

    private fun pending(context: Context, action: String, medId: Long, time: LocalTime,
                        date: String?, repeat: Int = 0, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? {
        val i = Intent(context, ReminderReceiver::class.java).setAction(action)
            .putExtra(EXTRA_MED, medId).putExtra(EXTRA_TIME, time.toString()).putExtra(EXTRA_REPEAT, repeat)
        if (date != null) i.putExtra(EXTRA_DATE, date)
        return PendingIntent.getBroadcast(context, code(medId, time), i, flags or PendingIntent.FLAG_IMMUTABLE)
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
            // without the "alarms" permission: within 10 minutes of the time, never hours late
            am.setWindow(AlarmManager.RTC_WAKEUP, millis, 10 * 60_000L, op)
        }
    }

    /** Re-sets every alarm (after a change, a restart or a time change). Safe to call often. */
    fun rescheduleAll(context: Context) {
        val now = LocalDateTime.now()
        val am = context.getSystemService(AlarmManager::class.java)
        for (med in Store.current.medicines) {
            for (time in med.times) {
                // alarms set by 0.1.0/0.1.1 had no action: remove them so nothing rings twice
                PendingIntent.getBroadcast(context, code(med.id, time), Intent(context, ReminderReceiver::class.java),
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { am.cancel(it); it.cancel() }
                val next = Schedule.nextAt(med, time, now)
                if (next == null) {
                    pending(context, RING, med.id, time, null, flags = PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it) }
                } else {
                    // the alarm knows its own day: a late alarm is never logged for the next day
                    ring(context, next, pending(context, RING, med.id, time, next.toLocalDate().toString())!!)
                }
            }
        }
        com.bdcoder.sathi.Widget.refresh(context)
    }

    /** Cancels every alarm of these slots: the daily one, a snooze and a repeat. */
    fun cancel(context: Context, medId: Long, times: List<LocalTime>) {
        val am = context.getSystemService(AlarmManager::class.java)
        for (t in times) for (a in listOf(RING, SNOOZED, AGAIN)) {
            pending(context, a, medId, t, null, flags = PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        }
    }

    /** Settings "test": rings a sample reminder after [seconds], exactly like a real one. */
    fun test(context: Context, seconds: Long = 60) {
        val at = LocalDateTime.now().plusSeconds(seconds)
        val i = Intent(context, ReminderReceiver::class.java).setAction(TEST)
            .putExtra(EXTRA_TIME, at.toLocalTime().withSecond(0).withNano(0).toString())
        val op = PendingIntent.getBroadcast(context, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        ring(context, at, op)
    }

    /** "Remind me in 10 minutes": a one-time alarm for the same dose. */
    fun snooze(context: Context, medId: Long, time: LocalTime, date: String, minutes: Long = 10) {
        ring(context, LocalDateTime.now().plusMinutes(minutes), pending(context, SNOOZED, medId, time, date)!!)
    }

    /** Nobody answered: ring the same dose again later. */
    fun again(context: Context, medId: Long, time: LocalTime, date: String, repeat: Int) {
        ring(context, LocalDateTime.now().plusMinutes(REPEAT_MINUTES), pending(context, AGAIN, medId, time, date, repeat)!!)
    }

    /** After "Taken" or "Skip": no more repeats or snoozes for that dose. */
    fun stopRepeats(context: Context, medId: Long, time: LocalTime) {
        val am = context.getSystemService(AlarmManager::class.java)
        for (a in listOf(SNOOZED, AGAIN)) {
            pending(context, a, medId, time, null, flags = PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        }
    }
}
