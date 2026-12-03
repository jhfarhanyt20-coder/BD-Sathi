package com.bdcoder.sathi.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** The contractor's work book: feet-and-inch sizes, spoken sizes, parts, saving and backup. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KajTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before fun clean() { Store.resetForTest(); KajStore.resetForTest(); File(context.filesDir, "kaj.json").delete() }
    @After fun after() { Store.resetForTest(); KajStore.resetForTest() }

    @Test fun feetAndInches() {
        assertEquals(122.0, Kaj.inches("10", "2")!!, 0.0)
        assertEquals(122.0, Kaj.inches("১০", "২")!!, 0.0)
        assertEquals(120.0, Kaj.inches("10", "")!!, 0.0)
        assertEquals(8.0, Kaj.inches("", "8")!!, 0.0)
        assertNull(Kaj.inches("", ""))
        assertNull(Kaj.inches("x", "2"))
        // 10 ft 2 in x 8 ft 5 in = 122 x 101 / 144 = 85.57 square feet
        assertEquals(85.57, Kaj.total(SizeKind.AREA, 122.0, 101.0), 0.005)
        assertEquals(32.0, Kaj.total(SizeKind.RUNNING, 384.0, 0.0), 0.0)
        assertEquals("৮৫.৫৭ স্কয়ার ফিট", Kaj.totalText(SizeKind.AREA, Kaj.total(SizeKind.AREA, 122.0, 101.0), true))
        assertEquals("১০ ফুট ২ ইঞ্চি", Kaj.length(122.0, true))
        assertEquals("10 ft", Kaj.length(120.0, false))
        assertEquals("8 in", Kaj.length(8.0, false))
    }

    @Test fun spokenAndTypedSizes() {
        Kaj.heard("মাস্টার বেড দশ ফুট দুই ইঞ্চি বাই আট ফুট পাঁচ ইঞ্চি").let {
            assertEquals("মাস্টার বেড", it.room); assertEquals(122.0, it.length!!, 0.0); assertEquals(101.0, it.width!!, 0.0)
        }
        Kaj.heard("মাস্টার বেড 10 ফুট 2 ইঞ্চি বাই 8 ফুট 5 ইঞ্চি").let {
            assertEquals("মাস্টার বেড", it.room); assertEquals(122.0, it.length!!, 0.0); assertEquals(101.0, it.width!!, 0.0)
        }
        Kaj.heard("কিচেন 12 x 10").let { assertEquals("কিচেন", it.room); assertEquals(144.0, it.length!!, 0.0); assertEquals(120.0, it.width!!, 0.0) }
        Kaj.heard("ড্রয়িং সাড়ে দশ ফুট বাই নয় ফুট").let { assertEquals(126.0, it.length!!, 0.0); assertEquals(108.0, it.width!!, 0.0) }
        Kaj.heard("বারান্দা গ্রিল বত্রিশ ফুট").let { assertEquals("বারান্দা গ্রিল", it.room); assertEquals(384.0, it.length!!, 0.0); assertNull(it.width) }
        Kaj.heard("bed room 10ft 2in by 8ft 5in").let { assertEquals("bed room", it.room); assertEquals(122.0, it.length!!, 0.0); assertEquals(101.0, it.width!!, 0.0) }
        Kaj.heard("বাথরুম").let { assertEquals("বাথরুম", it.room); assertNull(it.length) }
    }

    @Test fun partsSizesAndBackup() {
        Store.init(context); KajStore.init(context)
        val id = KajStore.saveJob(Job(0, ownerName = "করিম সাহেব", area = "মিরপুর ১০", road = "১০", holding = "১২", flat = "৪বি"))
        // a new job has no parts: each trade adds its own
        assertEquals(emptyList<String>(), KajStore.current.job(id)!!.parts)
        KajStore.addPart(id, "সিলিং")
        KajStore.saveSize(Size(0, id, "সিলিং", "মাস্টার বেড", SizeKind.AREA, 122.0, 101.0))
        KajStore.addPart(id, "রং"); KajStore.addPart(id, "রং"); KajStore.addPart(id, " ")
        assertEquals(listOf("সিলিং", "রং"), KajStore.current.job(id)!!.parts)
        // renaming a part moves its sizes with it
        KajStore.renamePart(id, "সিলিং", "ছাদ")
        assertEquals(1, KajStore.current.sizesOf(id, "ছাদ").size)
        assertEquals(0, KajStore.current.sizesOf(id, "সিলিং").size)

        val saved = KajStore.current
        assertEquals(saved, KajData.from(JSONObject(saved.toJson().toString())))
        val zip = File(context.cacheDir, "b.zip")
        Backup.export(context, Uri.fromFile(zip))
        KajStore.update { KajData() }
        Backup.restore(context, Backup.read(context, Uri.fromFile(zip))!!)
        assertEquals(saved, KajStore.current)

        KajStore.deletePart(id, "ছাদ")
        assertEquals(0, KajStore.current.sizes.size)
        KajStore.deleteJob(id)
        assertEquals(0, KajStore.current.jobs.size)
    }

    @Test fun brokenSizesAreDropped() {
        val d = KajData.from(JSONObject("""{"jobs":[{"id":1}],"sizes":[
            {"id":2,"j":1,"part":"সিলিং","room":"a","kind":"AREA","l":120,"w":0},
            {"id":3,"j":1,"part":"গ্রিল","room":"b","kind":"RUNNING","l":120},
            {"id":4,"j":9,"part":"x","room":"c","kind":"RUNNING","l":10}]}"""))
        assertEquals(listOf(3L), d.sizes.map { it.id })
        assertEquals(emptyList<String>(), d.jobs.single().parts)
    }

    @Test fun anyTradeOwnUnits() {
        val doors = Size(1, 1, "দরজা", "সব রুম", SizeKind.OTHER, 12.0, unit = "টা")
        assertEquals(12.0, doors.total, 0.0)
        assertEquals("১২ টা", Kaj.totalText(SizeKind.OTHER, doors.total, true, doors.unit))
        val list = listOf(doors, Size(2, 1, "দরজা", "x", SizeKind.OTHER, 3.0, unit = "টা"), Size(3, 1, "দরজা", "y", SizeKind.OTHER, 5.5, unit = "কেজি"),
            Size(4, 1, "দরজা", "z", SizeKind.AREA, 120.0, 120.0))
        assertEquals(listOf("100 sq ft", "15 টা", "5.5 কেজি"), Kaj.totals(list, false))
        assertEquals(doors, Size.from(JSONObject(doors.toJson().toString())))
        Kaj.heard("দরজা বারো টা").let { assertEquals("দরজা", it.room); assertEquals(12.0, it.amount!!, 0.0); assertEquals("টা", it.unit) }
        Kaj.heard("তার 30 মিটার").let { assertEquals("তার", it.room); assertEquals(30.0, it.amount!!, 0.0); assertEquals("মিটার", it.unit) }
        // feet still mean a measured size
        assertNull(Kaj.heard("কিচেন দশ ফুট").amount)
        assertEquals(2.5, Kaj.amount("২.৫")!!, 0.0)
        assertNull(Kaj.amount("0"))
    }

    @Test fun siteCosts() {
        assertEquals("সিমেন্ট দশ বস্তা" to 5000L, Hazira.cost("সিমেন্ট দশ বস্তা পাঁচ হাজার টাকা"))
        assertEquals("রড ৫০ কেজি" to 4500L, Hazira.cost("রড ৫০ কেজি ৪৫০০ টাকা").let { (w, a) -> w.replace("50", "৫০") to a })
        assertEquals("বালি" to 2500L, Hazira.cost("বালি দুই হাজার পাঁচশো টাকা"))
        assertEquals("ভ্যান ভাড়া" to 350L, Hazira.cost("ভ্যান ভাড়া সাড়ে তিনশো টাকা"))
        assertEquals("ইট" to 150000L, Hazira.cost("ইট দেড় লাখ টাকা"))
        assertEquals("চা নাস্তা" to 200L, Hazira.cost("চা নাস্তা 200"))
        assertEquals("কিছু একটা" to null, Hazira.cost("কিছু একটা"))

        Store.init(context); KajStore.init(context)
        val job = KajStore.saveJob(Job(0, area = "মিরপুর ১০", road = "১০"))
        val linked = KajStore.saveSite(Site(0, jobId = job))
        val own = KajStore.saveSite(Site(0, name = "গ্রামের বাড়ি", address = "সাভার"))
        KajStore.saveCost(Cost(0, linked, java.time.LocalDate.of(2026, 12, 1), "সিমেন্ট", 5000))
        KajStore.saveCost(Cost(0, linked, java.time.LocalDate.of(2026, 12, 2), "বালি", 2500))
        KajStore.saveCost(Cost(0, own, java.time.LocalDate.of(2026, 12, 2), "ইট", 9000))
        assertEquals(7500L, KajStore.current.costsOf(linked).sumOf { it.amount })
        assertEquals("বালি", KajStore.current.costsOf(linked).first().what)
        assertEquals(KajStore.current, KajData.from(JSONObject(KajStore.current.toJson().toString())))
        // deleting the job keeps the site and its costs, now on its own with the job's address
        KajStore.deleteJob(job)
        val site = KajStore.current.site(linked)!!
        assertEquals(0L, site.jobId)
        assertEquals("মিরপুর ১০, রোড ১০", site.name)
        assertEquals(2, KajStore.current.costsOf(linked).size)
        KajStore.deleteSite(own)
        assertEquals(2, KajStore.current.costs.size)
    }
}
