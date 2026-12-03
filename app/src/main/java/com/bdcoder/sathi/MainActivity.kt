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
        com.bdcoder.sathi.data.HisabStore.init(this)
        // (the first-run guide asks for notifications itself)
        if (savedInstanceState == null && Store.current.setupDone && !Notifier.allowed(this)) requestNotifications()

        setContent {
            SathiTheme {
                val data by Store.data.collectAsStateWithLifecycle()
                // screens: home, medicine, edit, history, settings
                var screen by rememberSaveable { mutableStateOf("home") }
                var editId by rememberSaveable { mutableLongStateOf(-1L) }
                var profile by rememberSaveable { mutableLongStateOf(-1L) }
                // which tab of the medicine part and of the accounts part, and the open ledger
                var medTab by rememberSaveable { mutableIntStateOf(0) }
                // -1 = the accounts menu, else the open book
                var hisabTab by rememberSaveable { mutableIntStateOf(-1) }
                var ledgerId by rememberSaveable { mutableLongStateOf(-1L) }
                // a worker opened from a contractor's page goes back there; the contractor's tab; the open job
                var ledgerFrom by rememberSaveable { mutableLongStateOf(-1L) }
                var contractorTab by rememberSaveable { mutableIntStateOf(0) }
                var jobId by rememberSaveable { mutableLongStateOf(-1L) }
                val hisab by com.bdcoder.sathi.data.HisabStore.data.collectAsStateWithLifecycle()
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
                    com.bdcoder.sathi.ui.SetupScreen(data, askNotifications = ::requestNotifications, refresh = resumed) { screen = "home" }
                    return@SathiTheme
                }

                BackHandler(enabled = screen != "home") {
                    // inside the accounts: a book goes back to the accounts menu first
                    if (screen == "hisab" && hisabTab >= 0) { hisabTab = -1; return@BackHandler }
                    if (screen == "ledger" && ledgerFrom >= 0) { ledgerId = ledgerFrom; ledgerFrom = -1; return@BackHandler }
                    if (screen == "job") { screen = "ledger"; return@BackHandler }
                    screen = when (screen) { "edit", "history", "report" -> "medicine"; "pin" -> "settings"; "ledger" -> "hisab"; else -> "home" }
                }
                when (screen) {
                    "medicine" -> MedicineScreen(data, profileId,
                        selectProfile = { profile = it },
                        back = { screen = "home" },
                        add = { editId = -1L; screen = "edit" },
                        edit = { editId = it; screen = "edit" },
                        tab = medTab, selectTab = { medTab = it })
                    "hisab" -> com.bdcoder.sathi.ui.HisabScreen(hisab, hisabTab, selectTab = { hisabTab = it },
                        back = { screen = "home" }, open = { ledgerId = it; ledgerFrom = -1; contractorTab = 0; screen = "ledger" })
                    "ledger" -> com.bdcoder.sathi.ui.LedgerScreen(hisab, ledgerId,
                        back = { if (ledgerFrom >= 0) { ledgerId = ledgerFrom; ledgerFrom = -1 } else screen = "hisab" },
                        open = { id -> if (hisab.ledger(id)?.parentId == ledgerId) ledgerFrom = ledgerId; ledgerId = id },
                        ctab = contractorTab, selectCtab = { contractorTab = it },
                        openJob = { jobId = it; screen = "job" })
                    "job" -> com.bdcoder.sathi.ui.JobScreen(hisab, jobId) { screen = "ledger" }
                    "edit" -> EditMedicineScreen(data, editId.takeIf { it >= 0 }, profileId) { screen = "medicine" }
                    "history" -> HistoryScreen(data, profileId) { screen = "medicine" }
                    "settings" -> SettingsScreen(data, back = { screen = "home" }, askNotifications = ::requestNotifications, refresh = resumed,
                        setPin = { screen = "pin" })
                    "pin" -> PinSetup { screen = "settings" }
                    else -> HomeScreen(data, open = { if (it == Category.HISAB) { hisabTab = -1; screen = "hisab" } else screen = "medicine" }, settings = { screen = "settings" }, hisab = hisab)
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
        // test builds: look for a newer version (Play builds do nothing here)
        Updater.onResume(this)
        lifecycleScope.launch { Updater.checkIfDue(this@MainActivity) }
    }
}
