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
            logs = listOf(DoseLog(5, day, nine, DoseStatus.TAKEN, 42, used = 1), DoseLog(5, day, eight, DoseStatus.SKIPPED, 43)), voiceOn = false, bangla = true, nextId = 9)
        val back = SathiData.from(JSONObject(data.toJson().toString()))
        assertEquals(data, back)
    }

    @Test fun banglaSpeech() {
        assertEquals("আব্বা, এখন Napa খাওয়ার সময়। ১টা। খাওয়ার পরে।", L.speech("আব্বা", "Napa", "১টা", Food.AFTER, true))
        assertEquals("এখন Napa খাওয়ার সময়।", L.speech("নিজে", "Napa", "", Food.ANY, true))
        assertEquals("Mother, it is time for Napa. 1 tablet. Before food.", L.speech("Mother", "Napa", "1 tablet", Food.BEFORE, false))
    }

    @Test fun dosesBeforeAddingAreNotMissed() {
        // added at 23:21, the 08:00 and 21:00 doses of that day were never due
        val added = LocalDateTime.of(day, LocalTime.of(23, 21)).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val m = med().copy(createdAt = added)
        val data = SathiData(profiles = listOf(Profile(1, "নিজে")), medicines = listOf(m))
        val late = LocalDateTime.of(day, LocalTime.of(23, 50))
        assertTrue(Schedule.day(data, 1, day, late).isEmpty())
        assertTrue(Schedule.missed(data, 1, 7, late).isEmpty())
        // the next day counts normally
        assertEquals(2, Schedule.day(data, 1, day.plusDays(1), LocalDateTime.of(day.plusDays(1), LocalTime.of(7, 0))).size)
    }

    @Test fun firstRingIsTheSoonestSlot() {
        assertEquals(LocalDateTime.of(day, nine), Schedule.firstRing(med(), LocalDateTime.of(day, LocalTime.of(10, 0))))
    }

    @Test fun newerVersions() {
        assertTrue(com.bdcoder.sathi.update.isNewerVersion("0.1.10", "0.1.9"))
        assertTrue(com.bdcoder.sathi.update.isNewerVersion("v0.2.0", "0.1.99"))
        assertFalse(com.bdcoder.sathi.update.isNewerVersion("0.1.1", "0.1.1"))
        assertFalse(com.bdcoder.sathi.update.isNewerVersion("0.1.0", "0.1.1"))
    }

    @Test fun nameFromPhotoText() {
        val lines = listOf("Napa" to 90, "Paracetamol BP 500 mg" to 30, "Tablet" to 40, "Batch 2311" to 20,
            "Beximco Pharmaceuticals Ltd" to 18, "MRP 12.00" to 15)
        val names = com.bdcoder.sathi.data.NameReader.pick(lines)
        assertEquals("Napa", names.first())
        assertFalse(names.any { it.equals("Tablet", true) || it.startsWith("Batch") || it.startsWith("MRP") })
        assertEquals("Seclo", com.bdcoder.sathi.data.NameReader.pick(listOf("SECLO" to 80, "20 mg" to 30)).first())
    }

    @Test fun profileVoiceIsSaved() {
        val p = Profile(3, "আব্বু", "voice_3_1.m4a")
        assertEquals(p, Profile.from(JSONObject(p.toJson().toString())))
        assertNull(Profile.from(JSONObject(Profile(4, "আম্মু").toJson().toString())).voiceFile)
    }

    @Test fun chosenWeekdaysOnly() {
        // 2026-11-28 is a Saturday (6); only Monday (1) and Thursday (4)
        val m = med().copy(weekdays = setOf(1, 4))
        assertFalse(m.runsOn(day))
        assertEquals(LocalDateTime.of(day.plusDays(2), eight), Schedule.nextAt(m, eight, LocalDateTime.of(day, LocalTime.of(7, 0))))
        assertEquals(LocalDateTime.of(day.plusDays(5), eight), Schedule.nextAt(m, eight, LocalDateTime.of(day.plusDays(2), LocalTime.of(9, 0))))
    }

    @Test fun everyOtherDay() {
        val m = med().copy(everyDays = 2)
        assertTrue(m.runsOn(day))
        assertFalse(m.runsOn(day.plusDays(1)))
        assertTrue(m.runsOn(day.plusDays(2)))
        assertEquals(LocalDateTime.of(day.plusDays(2), eight), Schedule.nextAt(m, eight, LocalDateTime.of(day, LocalTime.of(9, 0))))
    }

    @Test fun differentAmountPerTime() {
        val m = med(stock = 20).copy(doseAt = mapOf("08:00" to "২টা"), perTakeAt = mapOf("08:00" to 2))
        assertEquals("২টা", m.doseFor(eight))
        assertEquals("১টা", m.doseFor(nine))
        assertEquals(2, m.perTakeFor(eight))
        assertEquals(1, m.perTakeFor(nine))
        // 3 a day -> low at 9 or less
        assertTrue(m.copy(stock = 9).lowStock)
        assertFalse(m.copy(stock = 10).lowStock)
        val back = Medicine.from(JSONObject(m.copy(weekdays = setOf(2, 5), everyDays = 1).toJson().toString()))
        assertEquals(m.copy(weekdays = setOf(2, 5)), back)
    }

    @Test fun banglaTime() {
        assertEquals("সকাল ৮:০০", L.time(eight, true))
        assertEquals("রাত ৯:০০", L.time(nine, true))
        assertEquals("9:00 PM", L.time(nine, false))
    }
}
