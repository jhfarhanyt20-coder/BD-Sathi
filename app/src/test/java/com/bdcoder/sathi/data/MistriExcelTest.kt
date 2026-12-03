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
