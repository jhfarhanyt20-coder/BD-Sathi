package com.bdcoder.sathi.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HisabStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun clean() {
        Store.resetForTest(); HisabStore.resetForTest()
        File(context.filesDir, "hisab.json").delete()
    }

    @After fun after() { Store.resetForTest(); HisabStore.resetForTest() }

    @Test fun keptAfterRestartAndDeleteRemovesOnlyThatLedger() {
        HisabStore.init(context)
        val a = HisabStore.addLedger(Book.CONTRACTOR, " রহিম ", "", 0)
        val b = HisabStore.addLedger(Book.DUES, "করিম", "০১৭", 0)
        HisabStore.saveEntry(Entry(0, a, LocalDate.of(2026, 12, 1), 500000, Kind.BILL))
        HisabStore.saveEntry(Entry(0, b, LocalDate.of(2026, 12, 2), 100000, Kind.OUT))
        assertEquals("রহিম", HisabStore.current.ledger(a)!!.name)
        // every entry got its own new id
        assertEquals(2, HisabStore.current.entries.map { it.id }.toSet().size)

        // the app is closed and opened again
        HisabStore.resetForTestKeepFile()
        HisabStore.init(context)
        assertEquals(2, HisabStore.current.ledgers.size)
        assertEquals(500000L, Money.totals(HisabStore.current, HisabStore.current.ledger(a)!!).balance)

        // editing an entry changes it in place
        val e = HisabStore.current.entriesOf(b).single()
        HisabStore.saveEntry(e.copy(amount = 150000))
        assertEquals(listOf(150000L), HisabStore.current.entriesOf(b).map { it.amount })

        HisabStore.deleteLedger(a)
        assertEquals(listOf(b), HisabStore.current.ledgers.map { it.id })
        assertEquals(listOf(b), HisabStore.current.entries.map { it.ledgerId })
    }

    @Test fun setDayReplacesThatDayAndDeleteKeepsWorkers() {
        HisabStore.init(context)
        val c = HisabStore.add(Ledger(0, Book.CONTRACTOR, "রহিম ঠিকাদার"))
        val w = HisabStore.add(Ledger(0, Book.HAJIRA, "করিম", rate = 70000, parentId = c))
        val worker = HisabStore.current.ledger(w)!!
        val day = LocalDate.of(2026, 12, 3)
        HisabStore.setDay(worker, day, 1.0, false, 50000)
        // changed the same day: absent, took 300: the earlier present + 500 are replaced
        HisabStore.setDay(worker, day, 0.0, true, 30000)
        val es = HisabStore.current.entriesOf(w)
        assertEquals(setOf(Kind.ABSENT, Kind.OUT), es.map { it.kind }.toSet())
        assertEquals(-30000L, Money.totals(Book.HAJIRA, es).balance)
        HisabStore.setDay(worker, day.plusDays(1), 0.5, false, 0)
        assertEquals(35000L, HisabStore.current.entriesOf(w).single { it.kind == Kind.BILL }.amount)

        val job = HisabStore.saveJob(Job(0, c, road = "৫"))
        HisabStore.saveMeasure(Measure(0, job, "সিলিং", 100.0))
        assertEquals(listOf(w), HisabStore.current.workersOf(c).map { it.id })
        HisabStore.deleteLedger(c)
        // the worker stays (on their own); the contractor's jobs go
        assertEquals(0L, HisabStore.current.ledger(w)!!.parentId)
        assertTrue(HisabStore.current.jobs.isEmpty() && HisabStore.current.measures.isEmpty())
    }

    @Test fun backupCarriesTheAccounts() {
        Store.init(context); HisabStore.init(context)
        val id = HisabStore.addLedger(Book.SAVINGS, "সমিতি", "", 1000000)
        HisabStore.saveEntry(Entry(0, id, LocalDate.of(2026, 12, 1), 50000, Kind.IN))
        val saved = HisabStore.current
        val zip = File(context.cacheDir, "b.zip")
        Backup.export(context, Uri.fromFile(zip))

        HisabStore.update { HisabData() }
        Backup.restore(context, Backup.read(context, Uri.fromFile(zip))!!)
        assertEquals(saved, HisabStore.current)
    }

    @Test fun oldBackupWithoutAccountsKeepsThem() {
        Store.init(context); HisabStore.init(context)
        HisabStore.addLedger(Book.DUES, "করিম", "", 0)
        val old = File(context.cacheDir, "old.zip")
        ZipOutputStream(old.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("sathi.json")); z.write(SathiData(profiles = listOf(Profile(1, "নিজে"))).toJson().toString().toByteArray()); z.closeEntry()
        }
        Backup.restore(context, Backup.read(context, Uri.fromFile(old))!!)
        assertTrue(HisabStore.current.ledgers.any { it.name == "করিম" })
    }
}
