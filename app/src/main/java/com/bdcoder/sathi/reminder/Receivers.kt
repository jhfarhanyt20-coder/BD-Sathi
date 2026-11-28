package com.bdcoder.sathi.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.DoseLog
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Store
import java.time.LocalDate
import java.time.LocalTime

/** Marking doses, shared by the notification buttons and the app screens. */
object Doses {
    fun mark(context: Context, medId: Long, date: LocalDate, time: LocalTime, status: DoseStatus) {
        var warn = false
        val data = Store.update { d ->
            val before = d.log(medId, date, time)?.status
            val logs = d.logs.filterNot { it.medicineId == medId && it.date == date && it.time == time } +
                DoseLog(medId, date, time, status, System.currentTimeMillis())
            val meds = d.medicines.map { m ->
                if (m.id != medId || m.stock == null) return@map m
                // stock goes down once per dose, and back up when "taken" is undone
                val delta = when {
                    status == DoseStatus.TAKEN && before != DoseStatus.TAKEN -> -m.perTake
                    status != DoseStatus.TAKEN && before == DoseStatus.TAKEN -> m.perTake
                    else -> 0
                }
                val stock = (m.stock + delta).coerceAtLeast(0)
                val next = m.copy(stock = stock)
                if (next.lowStock && !m.lowStockWarned) { warn = true; next.copy(lowStockWarned = true) }
                else if (!next.lowStock) next.copy(lowStockWarned = false) else next
            }
            d.copy(logs = logs, medicines = meds)
        }
        Notifier.clear(context, medId, time)
        if (warn) data.medicine(medId)?.let { Notifier.lowStock(context, it, data.profile(it.profileId)?.name ?: "") }
    }

    fun unmark(medId: Long, date: LocalDate, time: LocalTime) {
        Store.update { d ->
            val before = d.log(medId, date, time)?.status
            d.copy(
                logs = d.logs.filterNot { it.medicineId == medId && it.date == date && it.time == time },
                medicines = d.medicines.map { m ->
                    if (m.id == medId && m.stock != null && before == DoseStatus.TAKEN) m.copy(stock = m.stock + m.perTake) else m
                },
            )
        }
    }
}

/** The alarm went off: show the note, say it aloud, set the next day's alarm. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        if (intent.getBooleanExtra("test", false)) { test(context, intent); return }
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: return
        val date = intent.getStringExtra(Alarms.EXTRA_DATE) ?: LocalDate.now().toString()
        val data = Store.current
        val med = data.medicine(medId)
        if (!intent.getBooleanExtra("snooze", false)) Alarms.rescheduleAll(context)
        if (med == null || !med.active) return
        // already marked (for example from the app before the alarm)
        if (data.log(med.id, LocalDate.parse(date), time) != null) return
        val person = data.profile(med.profileId)?.name ?: ""
        // the voice (own recording, then the medicine name) plays in a short foreground job
        if (data.voiceOn && ReminderService.start(context, med.id, time, date)) return
        Notifier.dose(context, med, person, time, date)
        if (data.voiceOn) {
            val pending = goAsync()
            val text = L.speech(person, med.name, med.dose, med.food, data.bangla)
            val timeout = android.os.Handler(android.os.Looper.getMainLooper())
            var ended = false
            val end = { if (!ended) { ended = true; runCatching { pending.finish() } } }
            timeout.postDelayed({ end() }, 9_000)
            Voice.say(context, text, data.bangla, data.speechRate) { end() }
        }
    }
}

/** The Settings test: a sample medicine (id 0, not saved) rung the real way. */
private fun test(context: Context, intent: Intent) {
    val data = Store.current
    val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: LocalTime.now()
    val sample = com.bdcoder.sathi.data.Medicine(id = 0, profileId = -1, name = L.t("পরীক্ষার ওষুধ", "Test medicine"),
        dose = L.t("১টা", "1 tablet"), times = listOf(time), food = com.bdcoder.sathi.data.Food.AFTER, startDate = LocalDate.now())
    Notifier.dose(context, sample, "", time, LocalDate.now().toString())
    if (data.voiceOn) {
        val text = L.speech("", sample.name, sample.dose, sample.food, data.bangla)
        Voice.say(context, text, data.bangla, data.speechRate)
    }
}

class ActionReceiver : BroadcastReceiver() {
    companion object {
        const val TAKEN = "com.bdcoder.sathi.TAKEN"
        const val SNOOZE = "com.bdcoder.sathi.SNOOZE"
        const val SKIP = "com.bdcoder.sathi.SKIP"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: return
        val dateText = intent.getStringExtra(Alarms.EXTRA_DATE) ?: LocalDate.now().toString()
        val date = runCatching { LocalDate.parse(dateText) }.getOrDefault(LocalDate.now())
        when (intent.action) {
            TAKEN -> Doses.mark(context, medId, date, time, DoseStatus.TAKEN)
            SKIP -> Doses.mark(context, medId, date, time, DoseStatus.SKIPPED)
            SNOOZE -> {
                Notifier.clear(context, medId, time)
                Alarms.snooze(context, medId, time, dateText)
            }
        }
    }
}

/** After a restart, an app update or a clock change every alarm is set again. */
class BootReceiver : BroadcastReceiver() {
    private val events = setOf(
        Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in events) return
        Store.init(context)
        Alarms.rescheduleAll(context)
    }
}
