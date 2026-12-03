package com.bdcoder.sathi.ui

import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bdcoder.sathi.BuildConfig
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.reminder.Voice
import com.bdcoder.sathi.update.UpdateState
import com.bdcoder.sathi.update.Updater
import kotlinx.coroutines.launch

/** Phone makers that stop alarms of apps unless "Autostart" / battery settings allow them. */
internal val STRICT_MAKERS = setOf("xiaomi", "redmi", "poco", "oppo", "realme", "vivo", "iqoo", "oneplus", "huawei", "honor", "infinix", "tecno", "itel")

internal fun openFirst(context: Context, intents: List<Intent>): Boolean {
    for (i in intents) {
        if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return true
    }
    return false
}

internal fun autostartIntents(context: Context): List<Intent> = listOf(
    Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
    Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity")),
    Intent().setComponent(ComponentName("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity")),
    Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity")),
    Intent().setComponent(ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")),
    Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")),
    Intent().setComponent(ComponentName("com.transsion.phonemaster", "com.cyin.himgr.autostart.AutoStartActivity")),
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")),
)

@Composable
fun SettingsScreen(data: SathiData, back: () -> Unit, askNotifications: () -> Unit, refresh: Int, setPin: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasBangla by remember { mutableStateOf<Boolean?>(null) }
    var testing by remember { mutableStateOf(false) }
    var rate by remember { mutableFloatStateOf(data.speechRate) }
    LaunchedEffect(refresh) { Voice.hasBangla(context) { hasBangla = it } }
    val exact = Alarms.canRingOnTime(context)
    val notes = Notifier.allowed(context)
    val fullScreen = Notifier.fullScreenAllowed(context)
    val battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    val strictPhone = Build.MANUFACTURER.lowercase() in STRICT_MAKERS || Build.BRAND.lowercase() in STRICT_MAKERS
    val update by Updater.state.collectAsStateWithLifecycle()
    var pendingRestore by remember { mutableStateOf<com.bdcoder.sathi.data.Backup.Contents?>(null) }
    val saveBackup = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val n = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.bdcoder.sathi.data.Backup.export(context, uri) }
            Toast.makeText(context, if (n != null) L.t("ব্যাকআপ তৈরি হয়েছে", "Backup saved") else L.t("ব্যাকআপ তৈরি করা গেল না", "Could not save the backup"),
                Toast.LENGTH_LONG).show()
        }
    }
    val openBackup = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val c = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { com.bdcoder.sathi.data.Backup.read(context, uri) }
            if (c == null) Toast.makeText(context, L.t("এটা BD সাথীর ব্যাকআপ ফাইল না", "This is not a BD Sathi backup"), Toast.LENGTH_LONG).show()
            else pendingRestore = c
        }
    }

    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("সেটিংস", "Settings"), onBack = back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {

            // ---- language and voice
            Section(Icons.Filled.RecordVoiceOver, L.t("ভাষা ও কথা", "Language and voice"))
            Card(Modifier.fillMaxWidth()) {
                Toggle(L.t("বাংলা ভাষা", "Bangla language"), data.bangla) { on -> Store.update { it.copy(bangla = on) } }
                Divider()
                Toggle(L.t("কথা বলে মনে করাবে", "Say the reminder aloud"), data.voiceOn) { on -> Store.update { it.copy(voiceOn = on) } }
                Divider()
                Text(L.t("কথার গতি", "Speaking speed") + ": " +
                    if (rate < 0.75f) L.t("ধীরে", "slow") else if (rate > 1.0f) L.t("দ্রুত", "fast") else L.t("মাঝারি", "normal"),
                    color = C.muted, fontSize = 15.sp)
                Slider(value = rate, onValueChange = { rate = it }, valueRange = 0.6f..1.2f,
                    onValueChangeFinished = { Store.update { it.copy(speechRate = rate) } },
                    colors = SliderDefaults.colors(thumbColor = C.green, activeTrackColor = C.green, inactiveTrackColor = C.line,
                        activeTickColor = C.green, inactiveTickColor = C.muted))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton(if (testing) L.t("বলছে...", "Speaking...") else L.t("ভয়েস শুনে দেখুন", "Test the voice"), C.green) {
                        testing = true
                        // only the phone's voice, no family name (real reminders call the person by their own name)
                        val text = L.speech("", L.t("প্রেশারের ওষুধ", "blood pressure medicine"),
                            L.t("১টা", "1 tablet"), Food.AFTER, data.bangla)
                        Voice.say(context, text, data.bangla, rate) { testing = false }
                    }
                    SmallButton(L.t("ফোনের ভয়েস সেটিংস", "Phone voice settings"), C.cardHigh) {
                        openFirst(context, listOf(Intent("com.android.settings.TTS_SETTINGS"), Intent(Settings.ACTION_SETTINGS)))
                    }
                }
                if (data.bangla && hasBangla == false) {
                    Text(L.t("ফোনে বাংলা ভয়েস নেই। Google Speech Services থেকে বাংলা ভয়েস নামিয়ে নিন।",
                        "No Bangla voice on this phone. Install it from Google Speech Services."), color = C.amber, fontSize = 15.sp)
                }
                Text(L.t("আরও আপন করতে: ওষুধ পেজে মানুষের নামে চাপ দিয়ে নিজের কণ্ঠে রেকর্ড করুন।",
                    "For a warmer voice: tap a person's name on the medicine page and record your own voice."),
                    color = C.muted, fontSize = 14.sp)
            }

            // ---- reminders: a test, then everything the phone must allow
            Section(Icons.Filled.NotificationsActive, L.t("মনে করানো", "Reminders"))
            Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                Text(L.t("মনে করানো পরীক্ষা করুন", "Test a reminder"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(L.t("১ মিনিট পরে একটা পরীক্ষার এলার্ম বাজবে। ফোন লক করে রেখে দেখুন।",
                    "A test alarm rings in 1 minute. Lock the phone and wait."), color = C.muted, fontSize = 15.sp)
                SmallButton(L.t("১ মিনিট পরে বাজিয়ে দেখুন", "Ring in 1 minute"), C.green) {
                    Alarms.test(context, 60)
                    Toast.makeText(context, L.t("১ মিনিট পরে বাজবে", "Rings in 1 minute"), Toast.LENGTH_LONG).show()
                }
            }
            val quiet = remember(refresh) { com.bdcoder.sathi.reminder.Volume.tooLow(context) }
            var raised by remember { mutableStateOf(false) }
            val lockOk = remember(refresh) { com.bdcoder.sathi.PhoneMaker.lockScreenAllowed(context) }
            Card(Modifier.fillMaxWidth()) {
                Text(L.t("ফোনের অনুমতি", "Phone permissions"), color = C.muted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Divider()
                Status(L.t("নোটিফিকেশন", "Notifications"), notes,
                    L.t("বন্ধ আছে, তাই মনে করাতে পারবে না", "Off, so reminders cannot show"), onFix = askNotifications)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Divider()
                    Status(L.t("ঠিক সময়ে বাজবে", "Ring on time"), exact,
                        L.t("চালু না করলে দেরিতে বাজতে পারে", "Without it reminders can be late")) {
                        openFirst(context, listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))))
                    }
                }
                if (Build.VERSION.SDK_INT >= 34) {
                    Divider()
                    Status(L.t("লক স্ক্রিনে বড় এলার্ম পেজ", "Full-screen alarm page"), fullScreen,
                        L.t("চালু করলে ফোন লক থাকলেও ছবিসহ বড় পেজ খুলবে", "Turn on to show the big page with the photo on the lock screen")) {
                        openFirst(context, listOf(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))))
                    }
                }
                Divider()
                Status(L.t("ব্যাটারি সেভার থেকে মুক্ত", "Not stopped by battery saver"), battery,
                    L.t("ব্যাটারি সেটিংসে BD সাথীকে \"No restrictions\" দিন", "Set BD Sathi to \"No restrictions\" in battery settings")) {
                    openFirst(context, listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))))
                }
                Divider()
                Status(L.t("এলার্মের ভলিউম", "Alarm volume"), !quiet || raised,
                    L.t("খুব কম, এলার্ম শোনা নাও যেতে পারে", "Very low, the alarm may not be heard")) {
                    com.bdcoder.sathi.reminder.Volume.raise(context)
                    raised = true
                }
            }
            if (lockOk != true) {
                // Xiaomi/Redmi/Oppo/Vivo: their own "Show on Lock screen" permission
                Card(Modifier.fillMaxWidth(), color = C.amberSoft) {
                    Text(L.t("লক স্ক্রিনের উপরে ছবিসহ এলার্ম", "Alarm with photo over the lock screen"),
                        color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(L.t("এই ফোনে \"Show on Lock screen\" (লক স্ক্রিনে দেখান) আর \"Display pop-up windows while running in the background\" দুটোই চালু করুন। না হলে ছবির পেজ লক খোলার পরে দেখা যায়।",
                        "On this phone turn on both \"Show on Lock screen\" and \"Display pop-up windows while running in the background\". Otherwise the photo page only appears after unlocking."),
                        color = C.muted, fontSize = 15.sp)
                    SmallButton(L.t("চালু করুন", "Turn on"), C.green) { com.bdcoder.sathi.PhoneMaker.openLockScreenSettings(context) }
                }
            }
            if (strictPhone) {
                Card(Modifier.fillMaxWidth(), color = C.amberSoft) {
                    Text(L.t("${Build.BRAND} ফোনের জন্য জরুরি", "Important for ${Build.BRAND} phones"),
                        color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(L.t("এই ফোন অনেক সময় অ্যাপ বন্ধ করে দেয়, তখন এলার্ম বাজে না। \"Autostart\" চালু করুন আর ব্যাটারিতে \"No restrictions\" দিন।",
                        "This phone often stops apps, and then alarms don't ring. Turn on \"Autostart\" and set battery to \"No restrictions\"."),
                        color = C.muted, fontSize = 15.sp)
                    SmallButton(L.t("Autostart চালু করুন", "Open Autostart"), C.green) { openFirst(context, autostartIntents(context)) }
                }
            }

            // ---- how it looks
            Section(Icons.Filled.Palette, L.t("দেখতে কেমন", "Look"))
            Card(Modifier.fillMaxWidth()) {
                Toggle(L.t("সাদা রঙের থিম", "Light theme"), data.lightTheme) { on -> Store.update { it.copy(lightTheme = on) } }
                Divider()
                Toggle(L.t("বড় লেখা", "Bigger text"), data.bigText) { on -> Store.update { it.copy(bigText = on) } }
            }

            // ---- safety
            Section(Icons.Filled.Lock, L.t("নিরাপত্তা", "Safety"))
            Card(Modifier.fillMaxWidth()) {
                Text(L.t("PIN লক", "PIN lock"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(L.t("অন্য কেউ যেন অ্যাপ খুলে কিছু বদলাতে না পারে। এলার্ম PIN ছাড়াই বাজবে।",
                    "So nobody else can open the app and change things. Alarms still ring without the PIN."),
                    color = C.muted, fontSize = 15.sp)
                if (data.pinHash.isEmpty()) {
                    SmallButton(L.t("PIN চালু করুন", "Turn on PIN"), C.green, setPin)
                } else {
                    Text(L.t("✓ PIN চালু আছে", "✓ PIN is on"), color = C.green, fontSize = 15.sp)
                    androidx.compose.material3.TextButton(onClick = { Store.update { it.copy(pinHash = "") } }) {
                        Text(L.t("PIN বন্ধ করুন", "Turn off PIN"), color = C.muted)
                    }
                }
            }

            // ---- backup
            Section(Icons.Filled.CloudUpload, L.t("ব্যাকআপ", "Backup"))
            Card(Modifier.fillMaxWidth()) {
                Text(L.t("Google Drive-এ নিজে থেকে ব্যাকআপ", "Automatic backup to Google Drive"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(L.t("ফোনের Google ব্যাকআপ চালু থাকলে সব ওষুধ আর হিসাব নিজে থেকে আপনার Google Drive-এ থাকে (দিনে একবার, Wi-Fi থাকলে)। নতুন ফোনে একই Google অ্যাকাউন্টে ঢুকে BD সাথী বসালে সব ফিরে আসে।",
                    "With the phone's Google backup on, all medicines and accounts go to your own Google Drive (once a day, on Wi-Fi). Install BD Sathi on a new phone with the same Google account and everything comes back."),
                    color = C.muted, fontSize = 15.sp)
                SmallButton(L.t("Google ব্যাকআপ চালু করুন", "Turn on Google backup"), C.green) { openGoogleBackup(context) }
            }
            Card(Modifier.fillMaxWidth()) {
                Text(L.t("ব্যাকআপ ফাইল", "Backup file"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(L.t("নিজের হাতে রাখতে: সব ওষুধ, হিসাব, ছবি আর ইতিহাস একটা ব্যাকআপ ফাইলে বানিয়ে Drive বা WhatsApp-এ রেখে দিন।",
                    "So nothing is lost when you change or lose the phone: save a backup file and keep it on Drive or WhatsApp."),
                    color = C.muted, fontSize = 15.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton(L.t("ব্যাকআপ নিন", "Save backup"), C.green) {
                        runCatching { saveBackup.launch(com.bdcoder.sathi.data.Backup.suggestedName()) }
                    }
                    SmallButton(L.t("ফেরত আনুন", "Restore"), C.cardHigh) {
                        runCatching { openBackup.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }
                    }
                }
            }

            pendingRestore?.let { c ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { pendingRestore = null },
                    title = { Text(L.t("ব্যাকআপ থেকে ফেরত আনবেন?", "Restore this backup?")) },
                    text = {
                        Text(L.t("এতে ${L.digits(c.data.profiles.size.toString())} জন মানুষ আর ${L.digits(c.data.medicines.size.toString())}টা ওষুধ আছে। এই ফোনের এখনকার সব তথ্য এটা দিয়ে বদলে যাবে।",
                            "It has ${c.data.profiles.size} people and ${c.data.medicines.size} medicines. Everything on this phone now is replaced by it."))
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            com.bdcoder.sathi.data.Backup.restore(context, c)
                            Alarms.rescheduleAll(context)
                            pendingRestore = null
                            Toast.makeText(context, L.t("ফেরত আনা হয়েছে", "Restored"), Toast.LENGTH_LONG).show()
                        }) { Text(L.t("ফেরত আনুন", "Restore"), color = C.green) }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { pendingRestore = null }) { Text(L.t("বাতিল", "Cancel")) } },
                )
            }

            // ---- the app itself
            Section(Icons.Filled.Info, L.t("অ্যাপ", "App"))
            val crash = remember(refresh) { com.bdcoder.sathi.CrashLog.last(context) }
            var crashGone by remember { mutableStateOf(false) }
            if (crash != null && !crashGone) {
                Card(Modifier.fillMaxWidth(), color = C.redSoft) {
                    Text(L.t("অ্যাপ আগে একবার বন্ধ হয়ে গিয়েছিল", "The app stopped once"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(L.t("রিপোর্টটা পাঠালে সমস্যাটা ঠিক করা যাবে। এতে শুধু অ্যাপের ভেতরের তথ্য আছে, আপনার ওষুধের তথ্য নেই।",
                        "Sending the report helps fix it. It only has technical details, none of your medicines."),
                        color = C.muted, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton(L.t("রিপোর্ট পাঠান", "Send report"), C.green) { com.bdcoder.sathi.CrashLog.share(context, crash) }
                        androidx.compose.material3.TextButton(onClick = { com.bdcoder.sathi.CrashLog.clear(context); crashGone = true }) {
                            Text(L.t("মুছুন", "Delete"), color = C.muted)
                        }
                    }
                }
            }
            if (Updater.enabled) {
                Card(Modifier.fillMaxWidth()) {
                    Text(L.t("আপডেট", "Updates"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(L.t("এই ভার্সন: ", "This version: ") + L.digits(BuildConfig.VERSION_NAME), color = C.muted, fontSize = 15.sp)
                    UpdateLine(update)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (update) {
                            is UpdateState.Available, is UpdateState.Ready, is UpdateState.NeedsPermission ->
                                SmallButton(L.t("এখনই আপডেট করুন", "Update now"), C.green) { scope.launch { Updater.installNow(context) } }
                            is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> Unit
                            else -> SmallButton(L.t("আপডেট দেখুন", "Check for updates"), C.cardHigh) { scope.launch { Updater.check(context) } }
                        }
                    }
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Text("BD সাথী " + L.digits(BuildConfig.VERSION_NAME), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(L.t("আপনার সব তথ্য শুধু এই ফোনেই থাকে, কোথাও পাঠানো হয় না।",
                    "All your data stays on this phone. Nothing is sent anywhere."), color = C.muted, fontSize = 15.sp)
                Text(L.t("এই অ্যাপ শুধু মনে করিয়ে দেয়, চিকিৎসার পরামর্শ দেয় না।",
                    "This app only reminds you; it does not give medical advice."), color = C.muted, fontSize = 15.sp)
                Text("© 2026 Jamil Hussain (JH Farhan), BDCoder AI", color = C.muted, fontSize = 13.sp)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

/** A group heading: picture and name. */
@Composable
private fun Section(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String) {
    Row(Modifier.padding(top = 8.dp, start = 4.dp).semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(icon, contentDescription = null, tint = C.green, modifier = Modifier.size(22.dp))
        Text("  $title", color = C.green, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Divider() = androidx.compose.material3.HorizontalDivider(color = C.line, modifier = Modifier.padding(vertical = 2.dp))

@Composable
fun UpdateLine(s: UpdateState) {
    val (text, color) = when (s) {
        is UpdateState.Checking -> L.t("দেখছে...", "Checking...") to C.muted
        is UpdateState.UpToDate -> L.t("সবচেয়ে নতুন ভার্সন আছে", "You have the latest version") to C.green
        is UpdateState.Available -> L.t("নতুন ভার্সন ${L.digits(s.version)} আছে", "New version ${s.version} is available") to C.amber
        is UpdateState.Downloading -> L.t("নামাচ্ছে... ${L.digits((s.progress * 100).toInt().toString())}%", "Downloading... ${(s.progress * 100).toInt()}%") to C.muted
        is UpdateState.Ready -> L.t("নতুন ভার্সন ${L.digits(s.version)} তৈরি, এক চাপে ইনস্টল", "Version ${s.version} is ready to install") to C.green
        is UpdateState.NeedsPermission -> L.t("\"এই উৎস থেকে অ্যাপ\" অনুমতি দিন, তারপর ফিরে আসুন", "Allow \"install from this source\", then come back") to C.amber
        is UpdateState.Installing -> L.t("ইনস্টল হচ্ছে...", "Installing...") to C.muted
        is UpdateState.Problem -> L.t(s.bangla, s.english) to C.red
        else -> "" to C.muted
    }
    if (text.isNotEmpty()) Text(text, color = color, fontSize = 15.sp)
}

@Composable
private fun Status(title: String, ok: Boolean, problem: String, onFix: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(if (ok) L.t("✓ চালু আছে", "✓ On") else problem, color = if (ok) C.green else C.amber, fontSize = 14.sp)
        }
        if (!ok) SmallButton(L.t("চালু করুন", "Turn on"), C.green, onFix)
    }
}

/** A setting that is on or off: the whole line can be tapped; the switch says চালু / বন্ধ in words. */
@Composable
private fun Toggle(text: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value = on, role = Role.Switch, onValueChange = change).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = C.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
        OnOff(on)
    }
}

/** The switch itself: a wide pill, green with "চালু" when on, grey with "বন্ধ" when off; the knob slides. */
@Composable
fun OnOff(on: Boolean) {
    val knob by androidx.compose.animation.core.animateDpAsState(if (on) 40.dp else 2.dp, label = "knob")
    val track by androidx.compose.animation.animateColorAsState(if (on) C.green else C.line, label = "track")
    androidx.compose.foundation.layout.Box(Modifier.size(width = 76.dp, height = 36.dp).clip(RoundedCornerShape(50)).background(track)) {
        Text(if (on) L.t("চালু", "ON") else L.t("বন্ধ", "OFF"), color = if (on) Color.White else C.text, fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(if (on) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 10.dp))
        androidx.compose.foundation.layout.Box(Modifier.offset(x = knob).align(Alignment.CenterStart).size(32.dp)
            .clip(RoundedCornerShape(50)).background(Color.White))
    }
}
