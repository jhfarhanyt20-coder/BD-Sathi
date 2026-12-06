package com.bdcoder.sathi.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Masons' days (P / A, taka given, owed) and the Excel file. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MistriExcelTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val d1 = LocalDate.of(2026, 12, 1)
    private val m = Mistri(1, "করিম মিস্ত্রি", "01711000000", rate = 800)

    @Before fun clean() { KajStore.resetForTest(); File(context.filesDir, "kaj.json").delete() }
    @After fun after() = KajStore.resetForTest()

    @Test fun owedRunsOn() {
        val days = listOf(
            MistriDay(3, 1, d1.plusDays(2), true, 0),
            MistriDay(1, 1, d1, true, 500),
            MistriDay(2, 1, d1.plusDays(1), false, 200),
        )
        val rows = Hazira.rows(m, days)
        assertEquals(listOf(d1, d1.plusDays(1), d1.plusDays(2)), rows.map { it.day.date })
        // 800-500 = 300; absent, 200 given = 100; 800 more = 900
        assertEquals(listOf(300L, 100L, 900L), rows.map { it.owedAfter })
        assertEquals(listOf(800L, 0L, 800L), rows.map { it.wage })
        val s = Hazira.sum(m, days)
        assertEquals(2, s.present); assertEquals(1, s.absent)
        assertEquals(1600L, s.wages); assertEquals(700L, s.given); assertEquals(900L, s.owed)
    }

    @Test fun sheetHasEveryDayAndMissedDaysCanBeFilled() {
        KajStore.init(context)
        val id = KajStore.saveMistri(Mistri(0, "রহিম", rate = 700, startDate = d1))
        val today = d1.plusDays(4)
        // nothing written yet: still a blank line for every day
        var lines = Hazira.sheet(KajStore.current.mistri(id)!!, KajStore.current.daysOf(id), today)
        assertEquals(5, lines.size)
        assertTrue(lines.all { it.day == null })
        // three forgotten days filled in later, straight in the sheet
        KajStore.setCell(id, d1, true, 0)
        KajStore.setCell(id, d1.plusDays(1), true, 300)
        KajStore.setCell(id, d1.plusDays(2), false, 0)
        KajStore.setCell(id, d1.plusDays(3), null, 200)   // money only, not marked
        lines = Hazira.sheet(KajStore.current.mistri(id)!!, KajStore.current.daysOf(id), today)
        assertEquals(listOf(700L, 1100L, 1100L, 900L, 900L), lines.map { it.owedAfter })
        val sum = Hazira.sum(KajStore.current.mistri(id)!!, KajStore.current.daysOf(id))
        assertEquals(2, sum.present); assertEquals(1, sum.absent); assertEquals(500L, sum.given)
        // emptying a cell removes the day
        KajStore.setCell(id, d1.plusDays(3), null, 0)
        assertEquals(3, KajStore.current.daysOf(id).size)
        assertEquals(KajStore.current, KajData.from(JSONObject(KajStore.current.toJson().toString())))
    }

    @Test fun takaPerItem() {
        val lights = Size(1, 1, "লাইট", "সব রুম", SizeKind.OTHER, 12.0, unit = "পিস", rate = 250.0)
        assertEquals(3000.0, lights.taka, 0.0)
        val wall = Size(2, 1, "রং", "বেড", SizeKind.AREA, 122.0, 101.0, rate = 20.0)
        assertEquals(1711.39, wall.taka, 0.01)
        assertEquals(0.0, Size(3, 1, "x", "y", SizeKind.RUNNING, 120.0).taka, 0.0)
        assertEquals(lights, Size.from(JSONObject(lights.toJson().toString())))
    }

    @Test fun expensesAndReminder() {
        KajStore.init(context)
        KajStore.saveExpense(Expense(0, d1, "বাজার", 500))
        KajStore.saveExpense(Expense(0, d1, "রিকশা", 60))
        KajStore.saveExpense(Expense(0, d1.plusDays(1), "ওষুধ", 300))
        KajStore.setExpenseReminder(java.time.LocalTime.of(21, 0))
        val d = KajStore.current
        assertEquals(listOf("ওষুধ", "রিকশা", "বাজার"), d.expensesNewest.map { it.what })
        assertEquals(560L, d.expenses.filter { it.date == d1 }.sumOf { it.amount })
        assertEquals(d, KajData.from(JSONObject(d.toJson().toString())))
        // the note comes today if the time is still ahead, else tomorrow
        val t = java.time.LocalTime.of(21, 0)
        assertEquals(java.time.LocalDateTime.of(d1, t), com.bdcoder.sathi.reminder.ExpenseReminder.nextAt(t, d1.atTime(20, 59)))
        assertEquals(java.time.LocalDateTime.of(d1.plusDays(1), t), com.bdcoder.sathi.reminder.ExpenseReminder.nextAt(t, d1.atTime(21, 0)))
        KajStore.setExpenseReminder(null)
        assertNull(KajStore.current.expenseReminder)
    }

    @Test fun wageRaisedFromADayKeepsGoing() {
        KajStore.init(context)
        val id = KajStore.saveMistri(Mistri(0, "করিম", rate = 800, startDate = d1))
        (0L..5L).forEach { KajStore.setCell(id, d1.plusDays(it), true, 0) }
        // raised to 850 from the 4th day: that day and every later one use 850, earlier days keep 800
        KajStore.setRateFrom(id, d1.plusDays(3), 850)
        var m = KajStore.current.mistri(id)!!
        assertEquals(listOf(800L, 800L, 800L, 850L, 850L, 850L), Hazira.rows(m, KajStore.current.daysOf(id)).map { it.wage })
        // a day added later still gets the latest wage
        KajStore.setCell(id, d1.plusDays(10), true, 0)
        m = KajStore.current.mistri(id)!!
        assertEquals(850L, Hazira.rows(m, KajStore.current.daysOf(id)).last().wage)
        assertEquals(3 * 800L + 4 * 850L, Hazira.sum(m, KajStore.current.daysOf(id)).wages)
        // cut back to 820 from day 8
        KajStore.setRateFrom(id, d1.plusDays(8), 820)
        m = KajStore.current.mistri(id)!!
        assertEquals(820L, m.rateOn(d1.plusDays(10)))
        assertEquals(850L, m.rateOn(d1.plusDays(7)))
        // setting a day back to the wage it already has removes the change
        KajStore.setRateFrom(id, d1.plusDays(8), 850)
        assertEquals(setOf(d1.plusDays(3)), KajStore.current.mistri(id)!!.rateFrom.keys)
        assertEquals(KajStore.current, KajData.from(JSONObject(KajStore.current.toJson().toString())))
    }

    @Test fun haziraReminderCountsMasonsLeftToday() {
        KajStore.init(context)
        val today = java.time.LocalDate.now()
        val a = KajStore.saveMistri(Mistri(0, "করিম", rate = 800))
        val b = KajStore.saveMistri(Mistri(0, "রহিম", rate = 700))
        val c = KajStore.saveMistri(Mistri(0, "জসিম", rate = 600))
        KajStore.closeMistri(c, today.minusDays(1))
        assertEquals(2, com.bdcoder.sathi.reminder.ExpenseReminder.haziraLeft(today))
        KajStore.setCell(a, today, true, 0)
        // money only (no P/A) still needs the hazira
        KajStore.setCell(b, today, null, 200)
        assertEquals(1, com.bdcoder.sathi.reminder.ExpenseReminder.haziraLeft(today))
        KajStore.setCell(b, today, false, 200)
        assertEquals(0, com.bdcoder.sathi.reminder.ExpenseReminder.haziraLeft(today))
        KajStore.setHaziraReminder(java.time.LocalTime.of(18, 30))
        assertEquals(KajStore.current, KajData.from(JSONObject(KajStore.current.toJson().toString())))
        assertEquals(java.time.LocalTime.of(18, 30), KajData.from(JSONObject(KajStore.current.toJson().toString())).haziraReminder)
    }

    @Test fun takaAsTyped() {
        assertEquals(850L, Hazira.taka("850"))
        assertEquals(850L, Hazira.taka("৮৫০"))
        assertEquals(1000L, Hazira.taka("1,000"))
        assertEquals(0L, Hazira.taka(""))
        assertNull(Hazira.taka("abc"))
        assertNull(Hazira.taka("-5"))
        assertEquals("১,২৫,০০০", Hazira.format(125000, true))
        assertEquals("-200", Hazira.format(-200, false))
    }

    @Test fun oneRowPerDayAndSaved() {
        KajStore.init(context)
        val id = KajStore.saveMistri(Mistri(0, "রহিম", rate = 700))
        KajStore.saveDay(MistriDay(0, id, d1, true, 300))
        // the same day written again replaces it
        KajStore.saveDay(MistriDay(0, id, d1, false, 100))
        assertEquals(1, KajStore.current.daysOf(id).size)
        assertEquals(false, KajStore.current.daysOf(id).single().present)
        val saved = KajStore.current
        assertEquals(saved, KajData.from(JSONObject(saved.toJson().toString())))
        KajStore.closeMistri(id, d1)
        assertEquals(d1, KajStore.current.mistri(id)!!.closedOn)
        KajStore.deleteMistri(id)
        assertTrue(KajStore.current.days.isEmpty())
    }

    @Test fun excelFileIsValid() {
        val days = listOf(MistriDay(1, 1, d1, true, 500), MistriDay(2, 1, d1.plusDays(1), false, 0))
        val job = Job(5, ownerName = "করিম সাহেব", area = "মিরপুর ১০", road = "১০", parts = listOf("সিলিং"))
        val data = KajData(jobs = listOf(job), sizes = listOf(Size(6, 5, "সিলিং", "মাস্টার বেড", SizeKind.AREA, 122.0, 101.0)))
        val out = ByteArrayOutputStream()
        Excel.write(listOf(Excel.mistri(m, days, true), Excel.job(data, job, true)), out)
        val files = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { z ->
            while (true) { val e = z.nextEntry ?: break; files[e.name] = z.readBytes().toString(Charsets.UTF_8) }
        }
        assertTrue(files.keys.containsAll(listOf("[Content_Types].xml", "_rels/.rels", "xl/workbook.xml", "xl/styles.xml",
            "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml")))
        // every part is well-formed XML
        val parser = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        files.values.forEach { parser.parse(ByteArrayInputStream(it.toByteArray())) }
        val sheet1 = files.getValue("xl/worksheets/sheet1.xml")
        assertTrue(sheet1.contains("করিম মিস্ত্রি"))
        assertTrue(sheet1.contains("<v>300</v>"))   // owed after the first day
        assertTrue(sheet1.contains("<v>800</v>"))   // wages in all
        assertTrue(files.getValue("xl/worksheets/sheet2.xml").contains("<v>85.57</v>"))
        assertTrue(files.getValue("xl/workbook.xml").contains("করিম মিস্ত্রি"))
    }
}
