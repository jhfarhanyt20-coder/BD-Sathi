package com.bdcoder.sathi.data

import com.bdcoder.sathi.ui.HisabWords
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

/** Ledger maths of the accounts (হিসাব) part. */
class HisabTest {
    private val day = LocalDate.of(2026, 12, 3)
    private fun e(id: Long, ledger: Long, taka: Long, kind: Kind, date: LocalDate = day) = Entry(id, ledger, date, taka * 100, kind)

    @Test fun parsesWhatPeopleType() {
        assertEquals(125000L, Money.parse("1250"))
        assertEquals(125000L, Money.parse("১২৫০"))
        assertEquals(125050L, Money.parse("1,250.50"))
        assertEquals(125050L, Money.parse("১,২৫০.৫০"))
        assertEquals(50000L, Money.parse("৳ 500"))
        assertEquals(50000L, Money.parse("500 টাকা"))
        assertEquals(1050L, Money.parse("10.5"))
        // the shopping sum
        assertEquals(10000L, Money.parse("50+30+২০"))
        assertEquals(10050L, Money.parse("50.50 + 50"))
    }

    @Test fun rejectsWrongAmounts() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("0"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("-50"))
        assertNull(Money.parse("1.234"))
        assertNull(Money.parse("50++30"))
        assertNull(Money.parse("1.2.3"))
        assertNull(Money.parse("99999999999"))
    }

    @Test fun formatsWithLakhGrouping() {
        assertEquals("0", Money.format(0, false))
        assertEquals("500", Money.format(50000, false))
        assertEquals("1,250", Money.format(125000, false))
        assertEquals("12,50,000", Money.format(125000000, false))
        assertEquals("1,00,00,000", Money.format(1000000000, false))
        assertEquals("10.50", Money.format(1050, false))
        assertEquals("-1,250", Money.format(-125000, false))
        assertEquals("১২,৫০,০০০", Money.format(125000000, true))
        assertEquals("৳ ১০.০৫", Money.taka(1005, true))
    }

    @Test fun contractorStillToPay() {
        val entries = listOf(e(1, 9, 50000, Kind.BILL), e(2, 9, 20000, Kind.OUT), e(3, 9, 15000, Kind.OUT), e(4, 9, 1000, Kind.IN))
        val t = Money.totals(Book.CONTRACTOR, entries)
        assertEquals(5000000L, t.billSum)
        assertEquals(3500000L, t.outSum)
        assertEquals(100000L, t.inSum)
        // 50,000 billed, 35,000 paid, 1,000 back -> 16,000 still to pay
        assertEquals(1600000L, t.balance)
        // paid more than billed: an advance (below 0)
        assertEquals(-1000000L, Money.totals(Book.CONTRACTOR, listOf(e(1, 9, 10000, Kind.OUT))).balance)
    }

    @Test fun personalInHand() {
        val t = Money.totals(Book.PERSONAL, listOf(e(1, 1, 30000, Kind.IN), e(2, 1, 12000, Kind.OUT), e(3, 1, 500, Kind.OUT)))
        assertEquals(1750000L, t.balance)
    }

    @Test fun duesBothWays() {
        // I lent 5,000, got back 2,000 -> they owe me 3,000
        assertEquals(300000L, Money.totals(Book.DUES, listOf(e(1, 1, 5000, Kind.OUT), e(2, 1, 2000, Kind.IN))).balance)
        // I borrowed 1,000 -> I owe 1,000
        assertEquals(-100000L, Money.totals(Book.DUES, listOf(e(3, 2, 1000, Kind.IN))).balance)
        val data = HisabData(
            ledgers = listOf(Ledger(1, Book.DUES, "করিম"), Ledger(2, Book.DUES, "রহিম"), Ledger(3, Book.PERSONAL, "সংসার")),
            entries = listOf(e(1, 1, 5000, Kind.OUT), e(2, 1, 2000, Kind.IN), e(3, 2, 1000, Kind.IN), e(4, 3, 99999, Kind.OUT)),
        )
        assertEquals(300000L to 100000L, Money.duesSplit(data))
    }

    @Test fun savingsAndShopping() {
        assertEquals(400000L, Money.totals(Book.SAVINGS, listOf(e(1, 1, 1000, Kind.IN), e(2, 1, 1000, Kind.IN), e(3, 1, 2000, Kind.IN))).balance)
        assertEquals(170000L, Money.totals(Book.SHOPPING, listOf(e(1, 1, 1500, Kind.OUT), e(2, 1, 300, Kind.OUT), e(3, 1, 100, Kind.IN))).balance)
    }

    @Test fun ledgersStaySeparate() {
        val data = HisabData(
            ledgers = listOf(Ledger(1, Book.CONTRACTOR, "রহিম মিস্ত্রি"), Ledger(2, Book.CONTRACTOR, "ছাদের কাজ")),
            entries = listOf(e(10, 1, 10000, Kind.BILL), e(11, 2, 70000, Kind.BILL), e(12, 2, 20000, Kind.OUT), e(13, 1, 10000, Kind.OUT)),
        )
        assertEquals(0L, Money.totals(data, data.ledgers[0]).balance)
        assertEquals(5000000L, Money.totals(data, data.ledgers[1]).balance)
    }

    @Test fun monthAndBudget() {
        val shop = Ledger(1, Book.SHOPPING, "মাসের বাজার", limit = 1000000)
        val data = HisabData(listOf(shop), listOf(
            e(1, 1, 4000, Kind.OUT, LocalDate.of(2026, 12, 1)),
            e(2, 1, 2500, Kind.OUT, LocalDate.of(2026, 12, 3)),
            e(3, 1, 9000, Kind.OUT, LocalDate.of(2026, 11, 30)),
        ))
        assertEquals(2, Money.inMonth(data.entries, YearMonth.of(2026, 12)).size)
        assertEquals(350000L, Money.budgetLeft(data, shop, YearMonth.of(2026, 12)))
        assertEquals(100000L, Money.budgetLeft(data, shop, YearMonth.of(2026, 11)))
        assertNull(Money.budgetLeft(data, shop.copy(limit = 0), YearMonth.of(2026, 12)))
        // over budget is below 0
        assertEquals(-50000L, Money.budgetLeft(data, shop.copy(limit = 850000), YearMonth.of(2026, 11)))
    }

    @Test fun runningBalanceNewestFirst() {
        val entries = listOf(
            e(3, 1, 300, Kind.OUT, day.plusDays(1)),
            e(1, 1, 1000, Kind.IN, day),
            e(2, 1, 200, Kind.OUT, day),
        )
        val r = Money.running(Book.PERSONAL, entries)
        assertEquals(listOf(3L, 2L, 1L), r.map { it.first.id })
        assertEquals(listOf(50000L, 80000L, 100000L), r.map { it.second })
    }

    @Test fun savesAndReadsBack() {
        val data = HisabData(
            ledgers = listOf(Ledger(1, Book.SAVINGS, "সমিতি", "মাসে ৫০০", 5000000, 7)),
            entries = listOf(Entry(2, 1, day, 50000, Kind.IN, "ডিসেম্বর", 9)),
            nextId = 3,
        )
        assertEquals(data, HisabData.from(JSONObject(data.toJson().toString())))
    }

    @Test fun brokenRowsAreDroppedAndIdsStayNew() {
        val json = JSONObject("""{"ledgers":[{"id":4,"book":"DUES","name":"A"},{"id":5,"book":"NOPE","name":"B"}],
            "entries":[{"id":8,"l":4,"d":"2026-12-03","a":100,"k":"IN"},{"id":9,"l":5,"d":"2026-12-03","a":100,"k":"IN"},
            {"id":10,"l":4,"d":"2026-12-03","a":-5,"k":"IN"}],"nextId":2}""")
        val d = HisabData.from(json)
        assertEquals(listOf(4L), d.ledgers.map { it.id })
        assertEquals(listOf(8L), d.entries.map { it.id })
        // nextId is never one that is already used
        assertTrue(d.nextId > 8)
    }

    @Test fun statementForWhatsApp() {
        val l = Ledger(1, Book.CONTRACTOR, "রহিম মিস্ত্রি", "01700-000000")
        val data = HisabData(listOf(l), listOf(e(1, 1, 50000, Kind.BILL), e(2, 1, 20000, Kind.OUT)))
        val text = HisabWords.statement(data, l, bn = true)
        assertTrue(text, text.contains("ঠিকাদার: রহিম মিস্ত্রি"))
        assertTrue(text, text.contains("মোট কাজের বিল: ৳ ৫০,০০০"))
        assertTrue(text, text.contains("মোট টাকা দিলাম: ৳ ২০,০০০"))
        assertTrue(text, text.contains("আরও দিতে হবে ৳ ৩০,০০০"))
        val en = HisabWords.statement(data, l, bn = false)
        assertTrue(en, en.contains("Still to pay ৳ 30,000"))
    }

    @Test fun balanceWords() {
        assertEquals("আপনি পাবেন ৳ ৩,০০০", HisabWords.balance(Book.DUES, 300000, true))
        assertEquals("আপনি দেবেন ৳ ১,০০০", HisabWords.balance(Book.DUES, -100000, true))
        assertEquals("হিসাব মিটে গেছে", HisabWords.balance(Book.DUES, 0, true))
        assertEquals("Paid in advance ৳ 500", HisabWords.balance(Book.CONTRACTOR, -50000, false))
    }

    @Test fun stockDaysLeft() {
        val start = LocalDate.of(2026, 12, 1)
        val m = Medicine(1, 1, "Napa", "১টা", listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)), startDate = start, stock = 20)
        assertEquals(10, m.daysLeft)
        // 2 at 8:00 and 1 at 20:00: 3 a day
        assertEquals(6, m.copy(perTakeAt = mapOf("08:00" to 2)).daysLeft)
        // every other day lasts twice as long
        assertEquals(20, m.copy(everyDays = 2).daysLeft)
        // Fridays only: 2 a week
        assertEquals(70, m.copy(weekdays = setOf(5)).daysLeft)
        assertNull(m.copy(stock = null).daysLeft)
        assertNull(m.copy(asNeeded = true, times = emptyList()).daysLeft)
        assertEquals(0, m.copy(stock = 0).daysLeft)
    }

    @Test fun hajiraWagesLessMoneyTaken() {
        // 800 Tk a day: 3 full days and half a day = 2,800; took 500 + 1,000 -> 1,300 still owed
        val rate = 80000L
        val w = Ledger(1, Book.HAJIRA, "করিম মিস্ত্রি", rate = rate)
        val entries = listOf(
            Entry(1, 1, day, Money.wage(rate, 1.0), Kind.BILL, days = 1.0),
            Entry(2, 1, day.plusDays(1), Money.wage(rate, 2.0), Kind.BILL, days = 2.0),
            Entry(3, 1, day.plusDays(2), Money.wage(rate, 0.5), Kind.BILL, days = 0.5),
            Entry(4, 1, day, 50000, Kind.OUT),
            Entry(5, 1, day.plusDays(1), 100000, Kind.OUT),
        )
        assertEquals(3.5, Money.daysWorked(entries), 0.0)
        val t = Money.totals(Book.HAJIRA, entries)
        assertEquals(280000L, t.billSum)
        assertEquals(130000L, t.balance)
        assertEquals("আরও পাওনা ৳ ১,৩০০", HisabWords.balance(Book.HAJIRA, t.balance, true))
        // took more than earned
        assertEquals("হাজিরার চেয়ে বেশি নেওয়া হয়েছে ৳ ২০০", HisabWords.balance(Book.HAJIRA, -20000, true))
        val text = HisabWords.statement(HisabData(listOf(w.copy(closedOn = day.plusDays(3))), entries), w.copy(closedOn = day.plusDays(3)), bn = true)
        assertTrue(text, text.contains("মোট ৩.৫ দিন কাজ × ৳ ৮০০"))
        assertTrue(text, text.contains("আরও পাওনা ৳ ১,৩০০"))
        assertTrue(text, text.contains("হিসাব ক্লোজ: ৬ ডিসে"))
    }

    @Test fun wageRoundsToPaisa() {
        assertEquals(45000L, Money.wage(90000, 0.5))
        assertEquals(33333L, Money.wage(33333, 1.0))
        assertEquals(16667L, Money.wage(33333, 0.5))
        assertEquals("৩.৫", Money.daysText(3.5, true))
        assertEquals("2", Money.daysText(2.0, false))
    }

    @Test fun personalToday() {
        val entries = listOf(e(1, 1, 1200, Kind.IN), e(2, 1, 300, Kind.OUT), e(3, 1, 150, Kind.OUT), e(4, 1, 5000, Kind.IN, day.minusDays(1)))
        val t = Money.totals(Book.PERSONAL, Money.onDay(entries, day))
        assertEquals(120000L, t.inSum)
        assertEquals(45000L, t.outSum)
        assertEquals(75000L, t.balance)
    }

    @Test fun closedAndRateAreSaved() {
        val data = HisabData(listOf(Ledger(1, Book.HAJIRA, "A", rate = 70000, closedOn = day)),
            listOf(Entry(2, 1, day, 35000, Kind.BILL, days = 0.5)), 3)
        assertEquals(data, HisabData.from(JSONObject(data.toJson().toString())))
        // older files without these fields still read
        val old = HisabData.from(JSONObject("""{"ledgers":[{"id":1,"book":"PERSONAL","name":"x"}],"entries":[{"id":2,"l":1,"d":"2026-12-03","a":100,"k":"IN"}]}"""))
        assertNull(old.ledgers.single().closedOn)
        assertEquals(0.0, old.entries.single().days, 0.0)
    }

    @Test fun menuTileLines() {
        val data = HisabData(
            ledgers = listOf(Ledger(1, Book.DUES, "করিম"), Ledger(2, Book.HAJIRA, "রহিম", rate = 80000)),
            entries = listOf(e(1, 1, 5000, Kind.OUT), Entry(2, 2, day, 80000, Kind.BILL, days = 1.0), e(3, 2, 300, Kind.OUT)),
        )
        assertEquals(listOf("পাবেন ৳ ৫,০০০", "দেবেন ৳ ০"), HisabWords.summary(data, Book.DUES, true, day).lines())
        assertEquals("পাওনা ৳ ৫০০", HisabWords.summary(data, Book.HAJIRA, true, day))
        assertEquals("এখনো খাতা নেই", HisabWords.summary(data, Book.SAVINGS, true, day))
    }
}
