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


    private fun kajSample() {
        com.bdcoder.sathi.data.KajStore.update {
            com.bdcoder.sathi.data.KajData(
                jobs = listOf(com.bdcoder.sathi.data.Job(1, "করিম সাহেব", "01711000000", "মিরপুর ১০", "১০", "১২", "রহমান টাওয়ার", "৭", "৪বি", listOf("সিলিং", "দেওয়াল", "দরজা"), createdAt = 2),
                    com.bdcoder.sathi.data.Job(2, "জামাল সাহেব", "", "উত্তরা", "৫", "৩", createdAt = 1)),
                sizes = listOf(
                    com.bdcoder.sathi.data.Size(3, 1, "সিলিং", "মাস্টার বেড", com.bdcoder.sathi.data.SizeKind.AREA, 122.0, 101.0),
                    com.bdcoder.sathi.data.Size(4, 1, "সিলিং", "ড্রয়িং", com.bdcoder.sathi.data.SizeKind.AREA, 150.0, 132.0),
                    com.bdcoder.sathi.data.Size(5, 1, "সিলিং", "বারান্দা কার্নিশ", com.bdcoder.sathi.data.SizeKind.RUNNING, 384.0),
                    com.bdcoder.sathi.data.Size(6, 1, "সিলিং", "লাইট বসানো", com.bdcoder.sathi.data.SizeKind.OTHER, 12.0, unit = "টা")),
                nextId = 20,
                mistris = listOf(com.bdcoder.sathi.data.Mistri(11, "করিম মিস্ত্রি", "01800111222", rate = 800, createdAt = 2, startDate = java.time.LocalDate.now().minusDays(5),
                    rateFrom = mapOf(java.time.LocalDate.now().minusDays(1) to 850L)),
                    com.bdcoder.sathi.data.Mistri(12, "জসিম", rate = 600, createdAt = 1, closedOn = java.time.LocalDate.now().minusDays(1))),
                days = (0..3).map { b -> com.bdcoder.sathi.data.MistriDay(13L + b, 11, java.time.LocalDate.now().minusDays(b.toLong()), b != 2,
                    if (b == 1) 500 else if (b == 2) 200 else 0) },
                sites = listOf(com.bdcoder.sathi.data.Site(30, jobId = 1, createdAt = 2), com.bdcoder.sathi.data.Site(31, name = "গ্রামের বাড়ি", address = "সাভার, ঢাকা", createdAt = 1)),
                costs = listOf(com.bdcoder.sathi.data.Cost(32, 30, java.time.LocalDate.now().minusDays(1), "সিমেন্ট ১০ বস্তা", 5000),
                    com.bdcoder.sathi.data.Cost(33, 30, java.time.LocalDate.now(), "বালি ১ ট্রাক", 2500),
                    com.bdcoder.sathi.data.Cost(34, 30, java.time.LocalDate.now(), "ভ্যান ভাড়া", 350)))
        }
    }

    @Test fun previews() {
        if (System.getenv("SATHI_PREVIEW") != "1") return
        preview("first-start") { com.bdcoder.sathi.ui.SetupScreen({}, 0) {} }
        preview("home") { HomeScreen(Store.current, {}, {}) }
        for (t in 0..4) preview("med-$t") { MedicineScreen(Store.current, 2, {}, {}, {}, {}, t) }
        preview("hisab") { com.bdcoder.sathi.ui.HisabScreen({}, {}) }
        kajSample()
        val k = com.bdcoder.sathi.data.KajStore.current
        preview("contractor") { com.bdcoder.sathi.ui.ContractorScreen(k, 0, {}, {}, {}) }
        preview("job") { com.bdcoder.sathi.ui.KajJobScreen(k, 1) {} }
        preview("masons") { com.bdcoder.sathi.ui.ContractorScreen(k, 1, {}, {}, {}) }
        preview("mason") { com.bdcoder.sathi.ui.MistriScreen(k, 11) {} }
        preview("sites") { com.bdcoder.sathi.ui.ContractorScreen(k, 2, {}, {}, {}) }
        preview("site") { com.bdcoder.sathi.ui.SiteScreen(k, 30) {} }
    }

    /** Every screen in the light theme (SATHI_PREVIEW=1), to catch dark-only colours early. */
    @Test fun lightPreviews() {
        if (System.getenv("SATHI_PREVIEW") != "1") return
        Store.update { it.copy(lightTheme = true) }
        preview("L-first-start") { com.bdcoder.sathi.ui.SetupScreen({}, 0) {} }
        preview("L-home") { HomeScreen(Store.current, {}, {}) }
        for (t in 0..4) preview("L-med-$t") { MedicineScreen(Store.current, 2, {}, {}, {}, {}, t) }
        preview("L-hisab") { com.bdcoder.sathi.ui.HisabScreen({}, {}) }
        kajSample()
        val k = com.bdcoder.sathi.data.KajStore.current
        preview("L-contractor") { com.bdcoder.sathi.ui.ContractorScreen(k, 0, {}, {}, {}) }
        preview("L-job") { com.bdcoder.sathi.ui.KajJobScreen(k, 1) {} }
        preview("L-masons") { com.bdcoder.sathi.ui.ContractorScreen(k, 1, {}, {}, {}) }
        preview("L-mason") { com.bdcoder.sathi.ui.MistriScreen(k, 11) {} }
        preview("L-sites") { com.bdcoder.sathi.ui.ContractorScreen(k, 2, {}, {}, {}) }
        preview("L-site") { com.bdcoder.sathi.ui.SiteScreen(k, 30) {} }
        // (the medicine form and dialogs are checked in the emulator: this test setup cannot open them)
        preview("L-history") { HistoryScreen(Store.current, 2) {} }
        preview("L-settings") { SettingsScreen(Store.current, {}, {}, 0) }
        preview("L-pin") { com.bdcoder.sathi.ui.PinPad("PIN দিন", "BD সাথী খুলতে", check = { false }) }
    }

    @Test fun settings() { if (wanted) shot("4-settings") { SettingsScreen(Store.current, {}, {}, 0) } }
}
