package com.bdcoder.sathi

import com.bdcoder.sathi.data.DoseLog
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.Report
import com.bdcoder.sathi.data.SathiData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class ReportWidgetTest {
    private val day = LocalDate.of(2026, 11, 28)
    private val eight = LocalTime.of(8, 0)
    private val nine = LocalTime.of(21, 0)
    private val data = SathiData(
        profiles = listOf(Profile(1, "আব্বু")),
        medicines = listOf(
            Medicine(id = 5, profileId = 1, name = "Napa", dose = "1 tablet", times = listOf(eight, nine), food = Food.AFTER,
                startDate = day.minusDays(1)),
            Medicine(id = 6, profileId = 1, name = "Ace", dose = "", times = emptyList(), startDate = day.minusDays(1), asNeeded = true),
        ),
        logs = listOf(
            DoseLog(5, day.minusDays(1), eight, DoseStatus.TAKEN, 0, 1),
            DoseLog(5, day.minusDays(1), nine, DoseStatus.TAKEN, 0, 1),
            DoseLog(5, day, eight, DoseStatus.TAKEN, 0, 1),
            DoseLog(6, day, LocalTime.of(14, 5), DoseStatus.TAKEN, 0, 0),
        ),
    )

    @Test fun reportCountsTakenAndMissed() {
        // yesterday 2 of 2, today 08:00 taken and 21:00 not yet due at noon
        val lines = Report.lines(data, 1, 7, LocalDateTime.of(day, LocalTime.of(12, 0)), bangla = false).map { it.text }
        assertTrue(lines.any { it.startsWith("Taken: 3/3 (100%)") })
        assertTrue(lines.any { it.contains("Taken when needed: 1 times") })
        // the next day at noon the 21:00 dose of the 28th was missed
        val later = Report.lines(data, 1, 7, LocalDateTime.of(day.plusDays(1), LocalTime.of(12, 0)), bangla = false).map { it.text }
        // 27th: 2 taken; 28th: 08:00 taken, 21:00 missed; 29th: 08:00 missed (past 10:00), 21:00 still to come
        assertTrue(later.joinToString(), later.contains("Taken: 3/5 (60%), skipped: 0, missed: 2"))
        assertTrue(later.any { it.startsWith("Missed: ") })
    }

    @Test fun widgetShowsTheNextDose() {
        val (title, line) = Widget.texts(data, LocalDateTime.of(day, LocalTime.of(12, 0)), bangla = false)
        assertEquals("9:00 PM  Napa", title)
        assertTrue(line, line.contains("আব্বু") && line.contains("1 left today"))
        val done = data.copy(logs = data.logs + DoseLog(5, day, nine, DoseStatus.TAKEN, 0, 1))
        assertEquals("All done for today ✓", Widget.texts(done, LocalDateTime.of(day, LocalTime.of(22, 0)), false).first)
    }
}
