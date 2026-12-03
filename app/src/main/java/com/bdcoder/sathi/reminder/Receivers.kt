package com.bdcoder.sathi.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.DoseLog
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.Photos
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.data.VoiceClips
import java.time.LocalDate
import java.time.LocalTime

/** Marking doses, shared by the notification buttons, the alarm page and the app screens. */
object Doses {
    fun mark(context: Context, medId: Long, date: LocalDate, time: LocalTime, status: DoseStatus) {
        var warn = false
        val data = Store.update { d ->
            val before = d.log(medId, date, time)
            var used = 0
            val meds = d.medicines.map { m ->
                if (m.id != medId || m.stock == null) return@map m
                // give back what an earlier "taken" used, then take what this one uses
                var stock = m.stock + (before?.used ?: 0)
                if (status == DoseStatus.TAKEN) {
                    used = minOf(m.perTakeFor(time), stock)
                    stock -= used
                }
                val next = m.copy(stock = stock)
                if (next.lowStock && !m.lowStockWarned) { warn = true; next.copy(lowStockWarned = true) }
                else if (!next.lowStock) next.copy(lowStockWarned = false) else next
            }
            val logs = d.logs.filterNot { it.medicineId == medId && it.date == date && it.time == time } +
                DoseLog(medId, date, time, status, System.currentTimeMillis(), used)
            d.copy(logs = logs, medicines = meds)
        }
        Notifier.clear(context, medId, time)
        Alarms.stopRepeats(context, medId, time)
        ReminderService.answered(medId, time)
        com.bdcoder.sathi.Widget.refresh(context)
        if (warn) data.medicine(medId)?.let { Notifier.lowStock(context, it, data.profile(it.profileId)?.name ?: "") }
    }

    fun unmark(medId: Long, date: LocalDate, time: LocalTime) {
        Store.update { d ->
            val before = d.log(medId, date, time)
            d.copy(
                logs = d.logs.filterNot { it.medicineId == medId && it.date == date && it.time == time },
                medicines = d.medicines.map { m ->
                    if (m.id == medId && m.stock != null && before != null) m.copy(stock = m.stock + before.used) else m
                },
            )
        }
    }
}

/** Removing a medicine or a person together with everything that belongs to them. */
object Family {
    fun deleteMedicine(context: Context, med: Medicine) {
        Alarms.cancel(context, med.id, med.times)
        med.times.forEach { Notifier.clear(context, med.id, it) }
        Photos.delete(context, med.photo)
        Store.update { d -> d.copy(medicines = d.medicines.filterNot { it.id == med.id },
            logs = d.logs.filterNot { it.medicineId == med.id }) }
    }

    fun delete(context: Context, profileId: Long) {
        val before = Store.current
        val meds = before.medicines.filter { it.profileId == profileId }
        meds.forEach { m ->
            Alarms.cancel(context, m.id, m.times)
            m.times.forEach { Notifier.clear(context, m.id, it) }
            Photos.delete(context, m.photo)
        }
        before.profile(profileId)?.voiceFile?.let { VoiceClips.delete(context, it) }
        val ids = meds.map { it.id }.toSet()
        Store.update { d ->
            val left = d.profiles.filterNot { it.id == profileId }
            d.copy(
                // there is always at least one person
                profiles = left.ifEmpty { listOf(Profile(d.nextId, "নিজে")) },
                nextId = if (left.isEmpty()) d.nextId + 1 else d.nextId,
                medicines = d.medicines.filterNot { it.id in ids },
                logs = d.logs.filterNot { it.medicineId in ids },
            )
        }
    }
}

/** The alarm went off: show the note, say it aloud, set the next alarm and a repeat. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        if (intent.action == Alarms.TEST || intent.getBooleanExtra("test", false)) { test(context, intent); return }
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: return
        val date = intent.getStringExtra(Alarms.EXTRA_DATE) ?: LocalDate.now().toString()
        val day = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
        val repeat = intent.getIntExtra(Alarms.EXTRA_REPEAT, 0)
        // the daily alarm sets up the next day's alarm
        if (intent.action == Alarms.RING || intent.action == null) Alarms.rescheduleAll(context)
        val data = Store.current
        val med = data.medicine(medId) ?: return
        // stopped, or this time was removed while a snooze/repeat was waiting
        if (!med.active || time !in med.times) return
        // already marked (for example from the app before the alarm)
        if (data.log(med.id, day, time) != null) return
        val person = data.profile(med.profileId)?.name ?: ""
        // nobody answers: ring again later (stops as soon as it is marked)
        if (repeat < Alarms.REPEATS) Alarms.again(context, med.id, time, date, repeat + 1)
        // the ringing job: screen on, alarm tone + voice, 4 rounds until answered
        val ringing = ReminderService.start(context, med.id, time, date)
        // every dose has its own notification, so 3 medicines at 8:00 show 3 notes;
        // it is silent when the ringing job makes the sound
        Notifier.dose(context, med, person, time, date, silent = ringing)
        if (ringing || !data.voiceOn) return
        val pending = goAsync()
        val text = L.speech(person, med.name, med.doseFor(time), med.food, data.bangla)
        val timeout = android.os.Handler(android.os.Looper.getMainLooper())
        var ended = false
        val end = { if (!ended) { ended = true; runCatching { pending.finish() } } }
        timeout.postDelayed({ end() }, 9_000)
        Voice.say(context, text, data.bangla, data.speechRate) { end() }
    }
}

/** The Settings test: a sample medicine (id 0, not saved) rung the real way. */
private fun test(context: Context, intent: Intent) {
    val data = Store.current
    val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: LocalTime.now()
    val sample = Medicine(id = 0, profileId = -1, name = L.t("পরীক্ষার ওষুধ", "Test medicine"),
        dose = L.t("১টা", "1 tablet"), times = listOf(time), food = Food.AFTER, startDate = LocalDate.now())
    // rung by the same job as a real reminder: screen on, tone and voice, 4 rounds
    val ringing = ReminderService.start(context, 0, time, LocalDate.now().toString())
    Notifier.dose(context, sample, "", time, LocalDate.now().toString(), test = true, silent = ringing)
    if (!ringing && data.voiceOn) {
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
        if (medId <= 0) { ReminderService.answered(0, time); Notifier.clear(context, medId, time); return } // the test note
        when (intent.action) {
            TAKEN -> Doses.mark(context, medId, date, time, DoseStatus.TAKEN)
            SKIP -> Doses.mark(context, medId, date, time, DoseStatus.SKIPPED)
            SNOOZE -> {
                ReminderService.answered(medId, time)
                Notifier.clear(context, medId, time)
                Alarms.stopRepeats(context, medId, time)
                Alarms.snooze(context, medId, time, dateText)
            }
        }
    }
}

/** After a restart, an app update or a clock change every alarm is set again. */
class BootReceiver : BroadcastReceiver() {
    private val events = setOf(
        Intent.ACTION_LOCKED_BOOT_COMPLETED, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
    )

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in events) return
        Store.init(context)
        // the full list can be read once the phone is unlocked
        if (intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) Store.afterUnlock(context)
        Alarms.rescheduleAll(context)
        // the expense note needs the unlocked phone (its file is in normal storage)
        if (intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED) ExpenseReminder.schedule(context)
    }
}
