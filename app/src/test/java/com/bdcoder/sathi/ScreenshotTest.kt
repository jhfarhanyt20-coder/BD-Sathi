package com.bdcoder.sathi

import android.graphics.Bitmap
import com.bdcoder.sathi.data.DoseLog
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.ui.HistoryScreen
import com.bdcoder.sathi.ui.HomeScreen
import com.bdcoder.sathi.ui.MedicineScreen
import com.bdcoder.sathi.ui.SathiTheme
import com.bdcoder.sathi.ui.SettingsScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * Renders the real screens with sample family data into docs/play/ (Play Store screenshots,
 * 1233 x 2466 px, 1:2 as Play requires). Run on purpose: SATHI_SCREENSHOTS=1.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h822dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val context get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun sample(): SathiData {
        val today = LocalDate.now()
        val t8 = LocalTime.of(8, 0); val t14 = LocalTime.of(14, 0); val t21 = LocalTime.of(21, 0)
        val start = today.minusDays(6)
        val added = today.minusDays(6).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val meds = listOf(
            Medicine(id = 10, profileId = 2, name = "Napa", dose = "১টা", times = listOf(t8, t21), food = Food.AFTER, startDate = start, stock = 18, createdAt = added),
            Medicine(id = 11, profileId = 2, name = "Losectil", dose = "১টা", times = listOf(t8), food = Food.BEFORE, startDate = start, createdAt = added),
            Medicine(id = 12, profileId = 2, name = "Amlodipine", dose = "আধা", times = listOf(t14), food = Food.AFTER, startDate = start, stock = 4, createdAt = added),
            Medicine(id = 13, profileId = 3, name = "Calbo D", dose = "১টা", times = listOf(t21), food = Food.AFTER, startDate = start, createdAt = added),
        )
        val logs = (1..6).flatMap { back ->
            val d = today.minusDays(back.toLong())
            listOf(DoseLog(10, d, t8, DoseStatus.TAKEN, 0, 1), DoseLog(11, d, t8, DoseStatus.TAKEN, 0, 0),
                DoseLog(12, d, t14, DoseStatus.TAKEN, 0, 1)) + if (back != 3) listOf(DoseLog(10, d, t21, DoseStatus.TAKEN, 0, 1)) else emptyList()
        } + listOf(DoseLog(10, today, t8, DoseStatus.TAKEN, 0, 1), DoseLog(11, today, t8, DoseStatus.TAKEN, 0, 0))
        return SathiData(profiles = listOf(Profile(2, "আব্বু", "v.m4a"), Profile(3, "আম্মু"), Profile(4, "নিজে")),
            medicines = meds, logs = logs, nextId = 20, setupDone = true)
    }

    @Before fun data() {
        // a phone where everything is set up (the store pictures show the normal screen)
        val app = context as android.app.Application
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        org.robolectric.shadows.ShadowAlarmManager.setCanScheduleExactAlarms(true)
        org.robolectric.Shadows.shadowOf(context.getSystemService(android.os.PowerManager::class.java))
            .setIgnoringBatteryOptimizations(context.packageName, true)
        val am = context.getSystemService(android.media.AudioManager::class.java)
        am.setStreamVolume(android.media.AudioManager.STREAM_ALARM, am.getStreamMaxVolume(android.media.AudioManager.STREAM_ALARM), 0)
        Store.resetForTest()
        Store.init(context)
        Store.update { sample() }
    }

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent { SathiTheme { content() } }
        // the medicine page refreshes every 30 s: do not wait for it to "finish"
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(1_000)
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        val dir = File(System.getProperty("user.dir"), "../docs/play").apply { mkdirs() }
        File(dir, "screen-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("saved screen-$name.png ${bmp.width}x${bmp.height}")
    }

    private val wanted get() = System.getenv("SATHI_SCREENSHOTS") == "1"

    @Test fun home() { if (wanted) shot("1-home") { HomeScreen(Store.current, {}, {}) } }
    @Test fun medicine() { if (wanted) shot("2-medicine") { MedicineScreen(Store.current, 2, {}, {}, {}, {}) } }
    @Test fun history() { if (wanted) shot("3-history") { HistoryScreen(Store.current, 2) {} } }
    /** The alarm page as it opens over the lock screen: two medicines due now. */
    @Test fun alarm() {
        if (!wanted) return
        val now = LocalTime.now().withSecond(0).withNano(0)
        Store.update { d -> d.copy(medicines = d.medicines.map { if (it.id == 10L || it.id == 12L) it.copy(times = listOf(now), createdAt = 1) else it },
            logs = d.logs.filterNot { it.date == LocalDate.now() && (it.medicineId == 10L || it.medicineId == 12L) }) }
        val intent = android.content.Intent(context, AlarmActivity::class.java)
            .putExtra(com.bdcoder.sathi.reminder.Alarms.EXTRA_MED, 10L)
            .putExtra(com.bdcoder.sathi.reminder.Alarms.EXTRA_TIME, now.toString())
            .putExtra(com.bdcoder.sathi.reminder.Alarms.EXTRA_DATE, LocalDate.now().toString())
        val activity = org.robolectric.Robolectric.buildActivity(AlarmActivity::class.java, intent).setup().get()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS)
        val view = activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        val dir = File(System.getProperty("user.dir"), "../docs/play").apply { mkdirs() }
        File(dir, "screen-0-alarm.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("saved screen-0-alarm.png ${bmp.width}x${bmp.height}")
    }

    /** Pictures of every tab for checking by eye (not for the store): SATHI_PREVIEW=1, saved in app/build/preview. */
    private var showing by androidx.compose.runtime.mutableStateOf<(@androidx.compose.runtime.Composable () -> Unit)?>(null)
    private fun preview(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        if (showing == null) {
            compose.setContent { SathiTheme { androidx.compose.runtime.key(showing) { showing?.invoke() } } }
            compose.mainClock.autoAdvance = false
        }
        showing = content
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        val dir = File(System.getProperty("user.dir"), "build/preview").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 60, it) }
    }

    private fun hisabSample(): com.bdcoder.sathi.data.HisabData {
        val d = LocalDate.now()
        fun e(id: Long, l: Long, taka: Long, k: com.bdcoder.sathi.data.Kind, back: Long, note: String = "") =
            com.bdcoder.sathi.data.Entry(id, l, d.minusDays(back), taka * 100, k, note, id)
        return com.bdcoder.sathi.data.HisabData(
            ledgers = listOf(
                com.bdcoder.sathi.data.Ledger(1, com.bdcoder.sathi.data.Book.CONTRACTOR, "রহিম মিস্ত্রি", "বাড়ির ছাদ ঢালাই · ০১৭১১-০০০০০০"),
                com.bdcoder.sathi.data.Ledger(2, com.bdcoder.sathi.data.Book.CONTRACTOR, "রং-এর কাজ"),
                com.bdcoder.sathi.data.Ledger(3, com.bdcoder.sathi.data.Book.DUES, "করিম ভাই"),
                com.bdcoder.sathi.data.Ledger(4, com.bdcoder.sathi.data.Book.SHOPPING, "মাসের বাজার", limit = 1500000),
                com.bdcoder.sathi.data.Ledger(5, com.bdcoder.sathi.data.Book.PERSONAL, "সংসার"),
                com.bdcoder.sathi.data.Ledger(6, com.bdcoder.sathi.data.Book.SAVINGS, "গ্রামের সমিতি", limit = 5000000),
                com.bdcoder.sathi.data.Ledger(7, com.bdcoder.sathi.data.Book.HAJIRA, "করিম মিস্ত্রি", "রাজমিস্ত্রি", rate = 80000, phone = "01711000000", parentId = 1),
                com.bdcoder.sathi.data.Ledger(8, com.bdcoder.sathi.data.Book.HAJIRA, "জসিম (জোগালি)", rate = 50000, closedOn = d.minusDays(1)),
            ),
            entries = listOf(e(10, 1, 85000, com.bdcoder.sathi.data.Kind.BILL, 20, "ঢালাই চুক্তি"), e(11, 1, 30000, com.bdcoder.sathi.data.Kind.OUT, 18, "অগ্রিম"), e(12, 1, 25000, com.bdcoder.sathi.data.Kind.OUT, 3, "বিকাশে"),
                e(13, 2, 12000, com.bdcoder.sathi.data.Kind.BILL, 5), e(14, 2, 12000, com.bdcoder.sathi.data.Kind.OUT, 1), e(15, 3, 5000, com.bdcoder.sathi.data.Kind.OUT, 10, "ধার"), e(16, 3, 2000, com.bdcoder.sathi.data.Kind.IN, 2),
                e(17, 4, 2350, com.bdcoder.sathi.data.Kind.OUT, 1, "চাল, ডাল"), e(18, 4, 640, com.bdcoder.sathi.data.Kind.OUT, 0, "সবজি"), e(19, 5, 30000, com.bdcoder.sathi.data.Kind.IN, 2, "বেতন"), e(20, 5, 4200, com.bdcoder.sathi.data.Kind.OUT, 1, "বিদ্যুৎ বিল"),
                e(21, 6, 500, com.bdcoder.sathi.data.Kind.IN, 30), e(22, 6, 500, com.bdcoder.sathi.data.Kind.IN, 0),
                e(23, 7, 800, com.bdcoder.sathi.data.Kind.BILL, 2).copy(days = 1.0), e(24, 7, 800, com.bdcoder.sathi.data.Kind.BILL, 1).copy(days = 1.0),
                e(25, 7, 400, com.bdcoder.sathi.data.Kind.BILL, 0).copy(days = 0.5), e(26, 7, 500, com.bdcoder.sathi.data.Kind.OUT, 1, "নাস্তা"),
                e(27, 8, 1000, com.bdcoder.sathi.data.Kind.BILL, 3).copy(days = 2.0), e(28, 8, 1000, com.bdcoder.sathi.data.Kind.OUT, 1),
                e(29, 5, 700, com.bdcoder.sathi.data.Kind.IN, 0, "রিকশা ভাড়া"), e(30, 5, 250, com.bdcoder.sathi.data.Kind.OUT, 0, "দুপুরের খাবার")),
            nextId = 40,
            jobs = listOf(com.bdcoder.sathi.data.Job(31, 1, "৫", "১২", "মিরপুর ১০", "করিম স্যার", "01800000000")),
            measures = listOf(com.bdcoder.sathi.data.Measure(32, 31, "দেওয়াল", 1200.0, 2500), com.bdcoder.sathi.data.Measure(33, 31, "সিলিং", 450.0, 3000),
                com.bdcoder.sathi.data.Measure(34, 31, "গ্রিল", 85.5)))
    }

    @Test fun previews() {
        if (System.getenv("SATHI_PREVIEW") != "1") return
        com.bdcoder.sathi.data.HisabStore.update { hisabSample() }
        val h = com.bdcoder.sathi.data.HisabStore.current
        preview("home") { HomeScreen(Store.current, {}, {}, h) }
        for (t in 0..4) preview("med-$t") { MedicineScreen(Store.current, 2, {}, {}, {}, {}, t) }
        preview("hisab-menu") { com.bdcoder.sathi.ui.HisabScreen(h, -1, {}, {}, {}) }
        for (t in 0..5) preview("hisab-$t") { com.bdcoder.sathi.ui.HisabScreen(h, t, {}, {}, {}) }
        preview("ledger-1") { com.bdcoder.sathi.ui.LedgerScreen(h, 1, back = {}) }
        preview("ledger-1-jobs") { com.bdcoder.sathi.ui.LedgerScreen(h, 1, back = {}, ctab = 1) }
        preview("ledger-1-money") { com.bdcoder.sathi.ui.LedgerScreen(h, 1, back = {}, ctab = 2) }
        preview("job-31") { com.bdcoder.sathi.ui.JobScreen(h, 31) {} }
        preview("ledger-4") { com.bdcoder.sathi.ui.LedgerScreen(h, 4, back = {}) }
        preview("ledger-7") { com.bdcoder.sathi.ui.LedgerScreen(h, 7, back = {}) }
        preview("ledger-8") { com.bdcoder.sathi.ui.LedgerScreen(h, 8, back = {}) }
        preview("ledger-5") { com.bdcoder.sathi.ui.LedgerScreen(h, 5, back = {}) }
        Store.update { it.copy(bangla = false, lightTheme = true) }
        preview("en-hisab-0") { com.bdcoder.sathi.ui.HisabScreen(h, 0, {}, {}, {}) }
        preview("en-hisab-menu") { com.bdcoder.sathi.ui.HisabScreen(h, -1, {}, {}, {}) }
        preview("en-med-3") { MedicineScreen(Store.current, 2, {}, {}, {}, {}, 3) }
    }

    @Test fun settings() { if (wanted) shot("4-settings") { SettingsScreen(Store.current, {}, {}, 0) } }
}
