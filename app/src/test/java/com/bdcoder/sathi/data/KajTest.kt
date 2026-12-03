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
        assertEquals(Job.DEFAULT_PARTS, KajStore.current.job(id)!!.parts)
        KajStore.saveSize(Size(0, id, "সিলিং", "মাস্টার বেড", SizeKind.AREA, 122.0, 101.0))
        KajStore.addPart(id, "রং"); KajStore.addPart(id, "রং"); KajStore.addPart(id, " ")
        assertEquals(listOf("সিলিং", "দেওয়াল", "গ্রিল", "রং"), KajStore.current.job(id)!!.parts)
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
        assertEquals(Job.DEFAULT_PARTS, d.jobs.single().parts)
    }
}
