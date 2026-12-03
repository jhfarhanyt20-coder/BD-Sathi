package com.bdcoder.sathi.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Workers' days (P / A / money taken), spoken entries, and contractors' jobs with sizes. */
class WorkerJobTest {
    private val today = LocalDate.of(2026, 12, 3)

    @Test fun moneyWordsAndDigits() {
        assertEquals(50000L, Spoken.money("পাঁচশো টাকা"))
        assertEquals(50000L, Spoken.money("৫০০ টাকা"))
        assertEquals(100000L, Spoken.money("এক হাজার"))
        assertEquals(150000L, Spoken.money("দেড় হাজার"))
        assertEquals(250000L, Spoken.money("আড়াই হাজার"))
        assertEquals(35000L, Spoken.money("সাড়ে তিনশো"))
        assertEquals(250000L, Spoken.money("দুই হাজার পাঁচশো"))
        assertEquals(125000L, Spoken.money("এক হাজার দুইশো পঞ্চাশ"))
        assertEquals(30000L, Spoken.money("300 taka"))
        assertEquals(15000L, Spoken.money("দেড়শো"))
        assertNull(Spoken.money("আজ হাজির"))
    }

    @Test fun spokenDays() {
        Spoken.day("আজ হাজির, পাঁচশো টাকা নিলাম", today).let {
            assertEquals(today, it.date); assertEquals(Spoken.Attendance.PRESENT, it.attendance); assertEquals(50000L, it.taken)
        }
        Spoken.day("গতকাল আসেনি", today).let {
            assertEquals(today.minusDays(1), it.date); assertEquals(Spoken.Attendance.ABSENT, it.attendance); assertNull(it.taken)
        }
        Spoken.day("আধা দিন কাজ, ২০০ টাকা নিছে", today).let {
            assertEquals(Spoken.Attendance.HALF, it.attendance); assertEquals(20000L, it.taken)
        }
        assertEquals(Spoken.Attendance.ABSENT, Spoken.day("আজ কাজে যাইনি", today).attendance)
        assertEquals(Spoken.Attendance.ABSENT, Spoken.day("হাজির না", today).attendance)
        assertEquals(Spoken.Attendance.PRESENT, Spoken.day("কাজে গেছি", today).attendance)
        Spoken.day("এক হাজার টাকা নিলাম", today).let { assertNull(it.attendance); assertEquals(100000L, it.taken) }
        assertEquals(today.minusDays(2), Spoken.day("পরশু হাজির", today).date)
    }

    @Test fun dayListRunsOn() {
        val rate = 80000L
        val es = listOf(
            Entry(1, 1, today.minusDays(2), rate, Kind.BILL, days = 1.0),
            Entry(2, 1, today.minusDays(2), 50000, Kind.OUT),
            Entry(3, 1, today.minusDays(1), 0, Kind.ABSENT),
            Entry(4, 1, today.minusDays(1), 20000, Kind.OUT),
            Entry(5, 1, today, 40000, Kind.BILL, days = 0.5),
        )
        val rows = Money.dayRows(es)
        assertEquals(listOf(today, today.minusDays(1), today.minusDays(2)), rows.map { it.date })
        // 800 - 500 = 300, then -200 = 100, then +400 = 500 owed
        assertEquals(listOf(50000L, 10000L, 30000L), rows.map { it.owedAfter })
        assertEquals(listOf(false, true, false), rows.map { it.absent })
        assertEquals(1, Money.daysAbsent(es))
        assertEquals(1.5, Money.daysWorked(es), 0.0)
        // absent days cost nothing
        assertEquals(50000L, Money.totals(Book.HAJIRA, es).balance)
    }

    @Test fun absentRowsAreSavedButNotOtherZeroAmounts() {
        val d = HisabData(listOf(Ledger(1, Book.HAJIRA, "A", rate = 1)), listOf(Entry(2, 1, today, 0, Kind.ABSENT)), 3)
        assertEquals(d, HisabData.from(JSONObject(d.toJson().toString())))
        val bad = JSONObject("""{"ledgers":[{"id":1,"book":"HAJIRA","name":"A"}],"entries":[{"id":2,"l":1,"d":"2026-12-03","a":0,"k":"OUT"}]}""")
        assertEquals(0, HisabData.from(bad).entries.size)
    }

    @Test fun squareFeet() {
        assertEquals(1200.0, Money.sqft("1200")!!, 0.0)
        assertEquals(1200.0, Money.sqft("১২০০")!!, 0.0)
        assertEquals(120.0, Money.sqft("10x12")!!, 0.0)
        assertEquals(120.0, Money.sqft("১০×১২")!!, 0.0)
        assertEquals(200.0, Money.sqft("10x12 + 8x10")!!, 0.0)
        assertEquals(60.0, Money.sqft("10.5 x 4 + 18")!!, 0.0)
        assertEquals(1200.0, Money.sqft("1,200 sqft")!!, 0.0)
        assertNull(Money.sqft(""))
        assertNull(Money.sqft("0"))
        assertNull(Money.sqft("10x"))
        assertNull(Money.sqft("abc"))
    }

    @Test fun jobSizesAndMoney() {
        val wall = Measure(1, 9, "দেওয়াল", 1200.0, 2500)
        val grill = Measure(2, 9, "গ্রিল", 85.5, 0)
        assertEquals(3000000L, wall.amount)
        assertEquals(0L, grill.amount)
        val data = HisabData(
            ledgers = listOf(Ledger(5, Book.CONTRACTOR, "রহিম")),
            jobs = listOf(Job(9, 5, "৫", "১২", "মিরপুর", "করিম স্যার", "01700000000")),
            measures = listOf(wall, grill), nextId = 10,
        )
        assertEquals(data, HisabData.from(JSONObject(data.toJson().toString())))
        val text = com.bdcoder.sathi.ui.JobWords.statement(data, data.jobs[0], bn = true)
        assert(text.contains("রোড ৫, বাসা ১২, মিরপুর")) { text }
        assert(text.contains("দেওয়াল: ১,২০০ স্কয়ার ফিট × ৳ ২৫ = ৳ ৩০,০০০")) { text }
        assert(text.contains("মোট মাপ: ১২৮৫.৫০ স্কয়ার ফিট")) { text }
    }

    @Test fun jobsOfAMissingContractorAreDropped() {
        val json = JSONObject("""{"ledgers":[],"jobs":[{"id":3,"c":99,"road":"1"}],"measures":[{"id":4,"j":3,"item":"x","sqft":10}]}""")
        val d = HisabData.from(json)
        assertEquals(0, d.jobs.size)
        assertEquals(0, d.measures.size)
    }
}
