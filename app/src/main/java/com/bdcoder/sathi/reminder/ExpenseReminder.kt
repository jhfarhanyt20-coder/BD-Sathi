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
 * Two daily notes, each at the time the person chose: "write today's expenses" (expense book) and
 * "write today's hazira" (masons). Plain notes, not alarms; tapping one opens its page.
 */
object ExpenseReminder {
    const val CHANNEL = "expense_reminder"
    const val EXTRA_OPEN = "open"
    const val OPEN_EXPENSE = "expense"
    const val OPEN_MASONS = "masons"
    private const val EXTRA_KIND = "kind"

    /** which note: its alarm, its note id, the page it opens */
    enum class Kind(val request: Int, val noteId: Int, val open: String) {
        EXPENSE(0xE5, 0xE5E5, OPEN_EXPENSE),
        HAZIRA(0xE6, 0xE6E6, OPEN_MASONS),
    }

    private fun timeOf(kind: Kind): LocalTime? = when (kind) {
        Kind.EXPENSE -> KajStore.current.expenseReminder
        Kind.HAZIRA -> KajStore.current.haziraReminder
    }

    /** the next time the note shows after [now] */
    fun nextAt(time: LocalTime, now: LocalDateTime): LocalDateTime {
        val today = LocalDateTime.of(now.toLocalDate(), time)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    private fun pending(context: Context, kind: Kind, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(context, kind.request,
            Intent(context, ExpenseReminderReceiver::class.java).putExtra(EXTRA_KIND, kind.name),
            flags or PendingIntent.FLAG_IMMUTABLE)

    /** sets (or clears) the next notes from the saved times */
    fun schedule(context: Context) {
        KajStore.init(context)
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        for (kind in Kind.entries) {
            val time = timeOf(kind)
            if (time == null) {
                pending(context, kind, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
                continue
            }
            val at = nextAt(time, LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val pi = pending(context, kind) ?: continue
            // on time when the phone allows exact alarms, else within a few minutes
            runCatching {
                if (Alarms.canRingOnTime(context)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        }
    }

    /** masons still working who have nothing written for [today] */
    fun haziraLeft(today: LocalDate): Int = KajStore.current.let { d ->
        d.mistris.count { m -> m.closedOn == null && d.days.none { it.mistriId == m.id && it.date == today && it.present != null } }
    }

    fun show(context: Context, kind: Kind) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, L.t("খরচ আর হাজিরা লেখার কথা মনে করানো", "Reminders to write expenses and wages"),
            NotificationManager.IMPORTANCE_DEFAULT))
        if (!Notifier.allowed(context)) return
        val (title, text) = when (kind) {
            Kind.EXPENSE -> {
                val spent = KajStore.current.expenses.filter { it.date == LocalDate.now() }.sumOf { it.amount }
                L.t("আজকের খরচ লিখেছেন?", "Written today's expenses?") to
                    if (spent > 0) L.t("আজ এ পর্যন্ত ৳ ", "So far today Tk ") + com.bdcoder.sathi.data.Hazira.format(spent, L.bn) +
                        L.t("। বাকি খরচ থাকলে লিখে রাখুন।", ". Write the rest if any.")
                    else L.t("ব্যয় হিসাবে আজকের খরচ লিখে রাখুন।", "Write today's spending in the expense book.")
            }
            Kind.HAZIRA -> {
                // every mason already written for today (or none working): nothing to remind
                val left = haziraLeft(LocalDate.now())
                if (left == 0) return
                L.t("আজকের হাজিরা উঠিয়েছেন?", "Written today's wages?") to
                    L.t("${L.digits(left.toString())} জন মিস্ত্রির আজকের হাজিরা বাকি। চাপ দিয়ে উঠিয়ে দিন।",
                        "$left masons have no entry for today. Tap to write them.")
            }
        }
        val open = PendingIntent.getActivity(context, kind.request,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_OPEN, kind.open)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val note = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(0xFF16A34A.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(kind.noteId, note) }
    }
}

class ExpenseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        KajStore.init(context)
        val kind = runCatching { ExpenseReminder.Kind.valueOf(intent.getStringExtra("kind") ?: "") }.getOrDefault(ExpenseReminder.Kind.EXPENSE)
        ExpenseReminder.show(context, kind)
        // the next day
        ExpenseReminder.schedule(context)
    }
}
