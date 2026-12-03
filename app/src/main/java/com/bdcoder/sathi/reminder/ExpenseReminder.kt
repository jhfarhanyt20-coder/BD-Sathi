package com.bdcoder.sathi.reminder

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.bdcoder.sathi.L
import com.bdcoder.sathi.MainActivity
import com.bdcoder.sathi.R
import com.bdcoder.sathi.data.KajStore
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The daily "write today's expenses" note, at the time the person chose in the expense book.
 * A plain note (not an alarm); tapping it opens the expense book.
 */
object ExpenseReminder {
    const val CHANNEL = "expense_reminder"
    const val EXTRA_OPEN = "open"
    const val OPEN_EXPENSE = "expense"
    private const val NOTE_ID = 0xE5E5
    private const val REQUEST = 0xE5

    /** the next time the note shows after [now] */
    fun nextAt(time: LocalTime, now: LocalDateTime): LocalDateTime {
        val today = LocalDateTime.of(now.toLocalDate(), time)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    private fun pending(context: Context, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(context, REQUEST, Intent(context, ExpenseReminderReceiver::class.java),
            flags or PendingIntent.FLAG_IMMUTABLE)

    /** sets (or clears) the next note from the saved time */
    fun schedule(context: Context) {
        KajStore.init(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val time = KajStore.current.expenseReminder
        if (time == null) {
            pending(context, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
            return
        }
        val at = nextAt(time, LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = pending(context) ?: return
        // on time when the phone allows exact alarms, else within a few minutes
        runCatching {
            if (Alarms.canRingOnTime(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun show(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, L.t("খরচ লেখার কথা মনে করানো", "Reminder to write expenses"),
            NotificationManager.IMPORTANCE_DEFAULT))
        if (!Notifier.allowed(context)) return
        val open = PendingIntent.getActivity(context, REQUEST,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, OPEN_EXPENSE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val spent = KajStore.current.expenses.filter { it.date == LocalDate.now() }.sumOf { it.amount }
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle(L.t("আজকের খরচ লিখেছেন?", "Written today's expenses?"))
            .setContentText(if (spent > 0) L.t("আজ এ পর্যন্ত ৳ ", "So far today Tk ") + com.bdcoder.sathi.data.Hazira.format(spent, L.bn) +
                L.t("। বাকি খরচ থাকলে লিখে রাখুন।", ". Write the rest if any.")
                else L.t("ব্যয় হিসাবে আজকের খরচ লিখে রাখুন।", "Write today's spending in the expense book."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTE_ID, note) }
    }
}

class ExpenseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        KajStore.init(context)
        ExpenseReminder.show(context)
        // the next day
        ExpenseReminder.schedule(context)
    }
}
