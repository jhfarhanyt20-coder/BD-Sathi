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

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { resumed++ }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Store.init(this)
        if (savedInstanceState == null && !Notifier.allowed(this)) requestNotifications()

        setContent {
            SathiTheme {
                val data by Store.data.collectAsStateWithLifecycle()
                // screens: home, medicine, edit, history, settings
                var screen by rememberSaveable { mutableStateOf("home") }
                var editId by rememberSaveable { mutableLongStateOf(-1L) }
                var profile by rememberSaveable { mutableLongStateOf(-1L) }
                val profileId = data.profiles.firstOrNull { it.id == profile }?.id ?: data.profiles.firstOrNull()?.id ?: -1L
                resumed // read so the screen recomposes after returning from Android settings

                BackHandler(enabled = screen != "home") {
                    screen = when (screen) { "edit", "history" -> "medicine"; else -> "home" }
                }
                when (screen) {
                    "medicine" -> MedicineScreen(data, profileId,
                        selectProfile = { profile = it },
                        back = { screen = "home" },
                        add = { editId = -1L; screen = "edit" },
                        edit = { editId = it; screen = "edit" },
                        history = { screen = "history" })
                    "edit" -> EditMedicineScreen(data, editId.takeIf { it >= 0 }, profileId) { screen = "medicine" }
                    "history" -> HistoryScreen(data, profileId) { screen = "medicine" }
                    "settings" -> SettingsScreen(data, back = { screen = "home" }, askNotifications = ::requestNotifications, refresh = resumed)
                    else -> HomeScreen(data, open = { if (it == Category.MEDICINE) screen = "medicine" }, settings = { screen = "settings" })
                }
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
