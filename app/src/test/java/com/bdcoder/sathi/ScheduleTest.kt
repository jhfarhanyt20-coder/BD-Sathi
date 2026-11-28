package com.bdcoder.sathi

import com.bdcoder.sathi.data.DoseLog
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.reminder.Schedule
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ScheduleTest {
    private val day = LocalDate.of(2026, 11, 28)
    private val eight = LocalTime.of(8, 0)
    private val nine = LocalTime.of(21, 0)
    private fun med(days: Int = 0, start: LocalDate = day, stock: Int? = null) = Medicine(
        id = 5, profileId = 1, name = "Napa", dose = "১টা", times = listOf(eight, nine),
        food = Food.AFTER, startDate = start, days = days, stock = stock,
    )

    @Test fun nextIsLaterToday() {
        assertEquals(LocalDateTime.of(day, nine), Schedule.nextAt(med(), nine, LocalDateTime.of(day, LocalTime.of(10, 0))))
    }

    @Test fun passedTimeMovesToTomorrow() {
        assertEquals(LocalDateTime.of(day.plusDays(1), eight), Schedule.nextAt(med(), eight, LocalDateTime.of(day, LocalTime.of(10, 0))))
    }

    @Test fun exactlyNowIsNotRingingAgain() {
        assertEquals(LocalDateTime.of(day.plusDays(1), eight), Schedule.nextAt(med(), eight, LocalDateTime.of(day, eight)))
    }

    @Test fun futureStartWaitsForStartDay() {
        val m = med(start = day.plusDays(3))
        assertEquals(LocalDateTime.of(day.plusDays(3), eight), Schedule.nextAt(m, eight, LocalDateTime.of(day, LocalTime.of(7, 0))))
    }

    @Test fun courseEndStopsReminders() {
        val m = med(days = 2) // today and tomorrow
        assertEquals(LocalDateTime.of(day.plusDays(1), nine), Schedule.nextAt(m, nine, LocalDateTime.of(day.plusDays(1), LocalTime.of(10, 0))))
        assertNull(Schedule.nextAt(m, eight, LocalDateTime.of(day.plusDays(1), LocalTime.of(10, 0))))
        assertTrue(m.runsOn(day.plusDays(1)))
        assertFalse(m.runsOn(day.plusDays(2)))
    }

    @Test fun doseStates() {
        val data = SathiData(profiles = listOf(Profile(1, "আব্বা")), medicines = listOf(med()),
            logs = listOf(DoseLog(5, day, eight, DoseStatus.TAKEN, 0)))
        val noon = LocalDateTime.of(day, LocalTime.of(12, 0))
        val doses = Schedule.day(data, 1, day, noon)
        assertEquals(listOf(Schedule.State.DONE, Schedule.State.LATER), doses.map { it.state })
        val late = LocalDateTime.of(day, LocalTime.of(23, 30))
        assertEquals(Schedule.State.MISSED, Schedule.day(data, 1, day, late)[1].state)
        val justDue = LocalDateTime.of(day, LocalTime.of(21, 30))
        assertEquals(Schedule.State.DUE, Schedule.day(data, 1, day, justDue)[1].state)
    }

    @Test fun lowStockAboutThreeDays() {
        assertTrue(med(stock = 6).lowStock)   // 2 a day -> 3 days
        assertFalse(med(stock = 7).lowStock)
        assertFalse(med(stock = null).lowStock)
    }

    @Test fun saveAndLoadKeepsEverything() {
        val data = SathiData(profiles = listOf(Profile(1, "আম্মা")), medicines = listOf(med(days = 7, stock = 20)),
            logs = listOf(DoseLog(5, day, nine, DoseStatus.SKIPPED, 42)), voiceOn = false, bangla = true, nextId = 9)
        val back = SathiData.from(JSONObject(data.toJson().toString()))
        assertEquals(data, back)
    }

    @Test fun banglaSpeech() {
        assertEquals("আব্বা, এখন Napa খাওয়ার সময়। ১টা। খাওয়ার পরে।", L.speech("আব্বা", "Napa", "১টা", Food.AFTER, true))
        assertEquals("এখন Napa খাওয়ার সময়।", L.speech("নিজে", "Napa", "", Food.ANY, true))
        assertEquals("Mother, it is time for Napa. 1 tablet. Before food.", L.speech("Mother", "Napa", "1 tablet", Food.BEFORE, false))
    }

    @Test fun banglaTime() {
        assertEquals("সকাল ৮:০০", L.time(eight, true))
        assertEquals("রাত ৯:০০", L.time(nine, true))
        assertEquals("9:00 PM", L.time(nine, false))
    }
}
