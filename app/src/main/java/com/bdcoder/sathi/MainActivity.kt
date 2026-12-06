package com.bdcoder.sathi

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.ui.Category
import com.bdcoder.sathi.ui.EditMedicineScreen
import com.bdcoder.sathi.ui.HistoryScreen
import com.bdcoder.sathi.ui.HomeScreen
import com.bdcoder.sathi.ui.MedicineScreen
import com.bdcoder.sathi.ui.SathiTheme
import com.bdcoder.sathi.ui.SettingsScreen
import com.bdcoder.sathi.update.Updater
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** bumps when the app comes back, so permission cards refresh */
    private var resumed by mutableIntStateOf(0)
    /** a notification asked to open a page (the expense book) */
    private var openRequest by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        openRequest = intent.getStringExtra(com.bdcoder.sathi.reminder.ExpenseReminder.EXTRA_OPEN)
    }

    /** the PIN was entered since the app came to the front */
    private var unlocked by mutableStateOf(false)

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { resumed++ }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        Store.afterUnlock(this)
        com.bdcoder.sathi.data.KajStore.init(this)
        // (on the very first start it is asked right after the language is chosen)
        if (savedInstanceState == null && Store.current.setupDone && !Notifier.allowed(this)) requestNotifications()

        openRequest = intent?.getStringExtra(com.bdcoder.sathi.reminder.ExpenseReminder.EXTRA_OPEN)
        setContent {
            SathiTheme {
                val data by Store.data.collectAsStateWithLifecycle()
                // screens: home, medicine, edit, history, settings
                var screen by rememberSaveable { mutableStateOf("home") }
                var editId by rememberSaveable { mutableLongStateOf(-1L) }
                var profile by rememberSaveable { mutableLongStateOf(-1L) }
                // which tab of the medicine part
                var medTab by rememberSaveable { mutableIntStateOf(0) }
                // the contractor page's tab and the open job
                var contractorTab by rememberSaveable { mutableIntStateOf(0) }
                var jobId by rememberSaveable { mutableLongStateOf(-1L) }
                var mistriId by rememberSaveable { mutableLongStateOf(-1L) }
                var siteId by rememberSaveable { mutableLongStateOf(-1L) }
                val kaj by com.bdcoder.sathi.data.KajStore.data.collectAsStateWithLifecycle()
                // the expense note opens the expense book
                androidx.compose.runtime.LaunchedEffect(openRequest) {
                    when (openRequest) {
                        com.bdcoder.sathi.reminder.ExpenseReminder.OPEN_EXPENSE -> { screen = "expense"; openRequest = null }
                        // the hazira note opens the contractor's masons tab
                        com.bdcoder.sathi.reminder.ExpenseReminder.OPEN_MASONS -> { contractorTab = 1; screen = "contractor"; openRequest = null }
                    }
                }
                val profileId = data.profiles.firstOrNull { it.id == profile }?.id ?: data.profiles.firstOrNull()?.id ?: -1L
                resumed // read so the screen recomposes after returning from Android settings
                val view = androidx.compose.ui.platform.LocalView.current
                androidx.compose.runtime.SideEffect {
                    // status bar follows the light / dark colours
                    window.statusBarColor = com.bdcoder.sathi.ui.C.bg.toArgb()
                    window.navigationBarColor = com.bdcoder.sathi.ui.C.bg.toArgb()
                    androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !com.bdcoder.sathi.ui.C.p.dark
                        isAppearanceLightNavigationBars = !com.bdcoder.sathi.ui.C.p.dark
                    }
                }
                if (data.pinHash.isNotEmpty() && !unlocked) {
                    com.bdcoder.sathi.ui.PinPad(L.t("PIN দিন", "Enter your PIN"), L.t("BD সাথী খুলতে", "To open BD Sathi"),
                        check = { pin -> com.bdcoder.sathi.data.Pin.matches(data.pinHash, pin).also { if (it) unlocked = true } }) {
                        Text(L.t("PIN ভুলে গেলে: ফোনের Settings > Apps > BD সাথী > Storage > Clear data। এতে সব তথ্য মুছে যাবে, তাই আগে ব্যাকআপ রাখুন। মনে করানো PIN ছাড়াও বাজবে।",
                            "Forgot the PIN: phone Settings > Apps > BD Sathi > Storage > Clear data. This deletes everything, so keep a backup. Reminders ring without the PIN."),
                            color = com.bdcoder.sathi.ui.C.muted, fontSize = 13.sp)
                    }
                    return@SathiTheme
                }
                if (!data.setupDone) {
                    com.bdcoder.sathi.ui.SetupScreen(askNotifications = ::requestNotifications, refresh = resumed) { screen = "home" }
                    return@SathiTheme
                }

                BackHandler(enabled = screen != "home") {
                    // inside the accounts: a book goes back to the accounts menu first
                    screen = when (screen) { "edit", "history", "report" -> "medicine"; "pin" -> "settings"; "contractor", "expense" -> "hisab"; "job", "mistri", "site" -> "contractor"; else -> "home" }
                }
                when (screen) {
                    "medicine" -> MedicineScreen(data, profileId,
                        selectProfile = { profile = it },
                        back = { screen = "home" },
                        add = { editId = -1L; screen = "edit" },
                        edit = { editId = it; screen = "edit" },
                        tab = medTab, selectTab = { medTab = it })
                    "hisab" -> com.bdcoder.sathi.ui.HisabScreen(back = { screen = "home" }, contractor = { screen = "contractor" },
                        expense = { screen = "expense" })
                    "expense" -> com.bdcoder.sathi.ui.ExpenseScreen(kaj) { screen = "hisab" }
                    "contractor" -> com.bdcoder.sathi.ui.ContractorScreen(kaj, contractorTab, selectTab = { contractorTab = it },
                        back = { screen = "hisab" }, openJob = { jobId = it; screen = "job" },
                        openMistri = { mistriId = it; screen = "mistri" }, openSite = { siteId = it; screen = "site" })
                    "site" -> com.bdcoder.sathi.ui.SiteScreen(kaj, siteId) { screen = "contractor" }
                    "mistri" -> com.bdcoder.sathi.ui.MistriScreen(kaj, mistriId) { screen = "contractor" }
                    "job" -> com.bdcoder.sathi.ui.KajJobScreen(kaj, jobId) { screen = "contractor" }
                    "edit" -> EditMedicineScreen(data, editId.takeIf { it >= 0 }, profileId) { screen = "medicine" }
                    "history" -> HistoryScreen(data, profileId) { screen = "medicine" }
                    "settings" -> SettingsScreen(data, back = { screen = "home" }, askNotifications = ::requestNotifications, refresh = resumed,
                        setPin = { screen = "pin" })
                    "pin" -> PinSetup { screen = "settings" }
                    else -> HomeScreen(data, open = { screen = if (it == Category.HISAB) "hisab" else "medicine" }, settings = { screen = "settings" })
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // the PIN is asked again next time the app comes to the front
        unlocked = false
    }

    /** Choose a PIN: type it twice. */
    @androidx.compose.runtime.Composable
    private fun PinSetup(done: () -> Unit) {
        var first by androidx.compose.runtime.remember { mutableStateOf("") }
        androidx.compose.runtime.key(first.isEmpty()) {
            if (first.isEmpty()) {
                com.bdcoder.sathi.ui.PinPad(L.t("নতুন PIN", "New PIN"), L.t("৪ থেকে ৮টা সংখ্যা দিন", "Enter 4 to 8 digits"),
                    check = { pin -> first = pin; true })
            } else {
                com.bdcoder.sathi.ui.PinPad(L.t("আবার দিন", "Once more"), L.t("একই PIN আবার দিন", "Enter the same PIN again"),
                    check = { pin ->
                        if (pin == first) {
                            Store.update { it.copy(pinHash = com.bdcoder.sathi.data.Pin.hash(pin)) }
                            unlocked = true
                            done()
                            true
                        } else { first = ""; false }
                    })
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed++
        // the "alarms" permission may have just been granted
        Alarms.rescheduleAll(this)
        com.bdcoder.sathi.reminder.ExpenseReminder.schedule(this)
        // test builds: look for a newer version (Play builds do nothing here)
        Updater.onResume(this)
        lifecycleScope.launch { Updater.checkIfDue(this@MainActivity) }
    }
}
