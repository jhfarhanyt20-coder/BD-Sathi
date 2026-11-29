package com.bdcoder.sathi.reminder

import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.SathiData
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Plain date maths for reminders (no Android parts, so it is unit-tested). */
object Schedule {
    /** a dose not marked within this time counts as missed */
    const val MISSED_AFTER_MINUTES = 120L

    /** The first time any of this medicine's slots rings after [now]. */
    fun firstRing(medicine: Medicine, now: LocalDateTime): LocalDateTime? =
        medicine.times.mapNotNull { nextAt(medicine, it, now) }.minOrNull()

    /** The next time this medicine's slot rings after [now], or null when the course is over. */
    fun nextAt(medicine: Medicine, time: LocalTime, now: LocalDateTime): LocalDateTime? {
        if (!medicine.active || time !in medicine.times) return null
        var day = now.toLocalDate()
        if (!time.isAfter(now.toLocalTime())) day = day.plusDays(1)
        if (day.isBefore(medicine.startDate)) day = medicine.startDate
        val end = medicine.endDate
        // the next day the medicine is taken (some days of the week, every other day...)
        repeat(400) {
            if (end != null && day.isAfter(end)) return null
            if (medicine.runsOn(day)) return LocalDateTime.of(day, time)
            day = day.plusDays(1)
        }
        return null
    }

    enum class State { DONE, SKIPPED, DUE, MISSED, LATER, SKIPPED_BEFORE_START }

    data class Dose(val medicine: Medicine, val time: LocalTime, val state: State)

    /** Every dose of one day for one profile, in time order. */
    fun day(data: SathiData, profileId: Long, date: LocalDate, now: LocalDateTime): List<Dose> =
        data.medicines.filter { it.profileId == profileId && it.runsOn(date) }
            .flatMap { med -> med.times.map { med to it } }
            .sortedWith(compareBy({ it.second }, { it.first.name }))
            .map { (med, time) -> Dose(med, time, state(data, med, date, time, now)) }
            .filter { it.state != State.SKIPPED_BEFORE_START }

    fun state(data: SathiData, med: Medicine, date: LocalDate, time: LocalTime, now: LocalDateTime): State {
        when (data.log(med.id, date, time)?.status) {
            DoseStatus.TAKEN -> return State.DONE
            DoseStatus.SKIPPED -> return State.SKIPPED
            null -> Unit
        }
        val at = LocalDateTime.of(date, time)
        // a dose whose time had already passed when the medicine was added is not "missed"
        if (med.createdAt > 0) {
            val added = java.time.Instant.ofEpochMilli(med.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
            if (at.isBefore(added)) return State.SKIPPED_BEFORE_START
        }
        return when {
            now.isBefore(at) -> State.LATER
            now.isAfter(at.plusMinutes(MISSED_AFTER_MINUTES)) -> State.MISSED
            else -> State.DUE
        }
    }

    /** Doses that were never marked in the last [days] days (today's due ones not counted). */
    fun missed(data: SathiData, profileId: Long, days: Int, now: LocalDateTime): List<Pair<LocalDate, Dose>> =
        (0 until days).flatMap { back ->
            val date = now.toLocalDate().minusDays(back.toLong())
            day(data, profileId, date, now).filter { it.state == State.MISSED }.map { date to it }
        }
}
