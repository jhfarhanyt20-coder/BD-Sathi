package com.bdcoder.sathi.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.PhoneMaker
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.reminder.Volume

/** One step of the first start. [needed] false = already fine on this phone, so it is not shown. */
private class Step(
    val title: () -> String,
    val text: () -> String,
    val button: () -> String,
    val needed: (Context) -> Boolean,
    val act: (Context) -> Unit,
    /** a step whose state the app cannot read (Google backup): shown once, "done" is the person's word */
    val unknown: Boolean = false,
)

/** Opens the phone's Google backup settings (the page differs between phones). */
fun openGoogleBackup(context: Context) = openFirst(context, listOf(
    Intent("android.settings.BACKUP_AND_RESET_SETTINGS"),
    Intent("com.google.android.gms.backup.ACTION_BACKUP_SETTINGS"),
    Intent(Settings.ACTION_PRIVACY_SETTINGS),
    Intent(Settings.ACTION_SETTINGS),
))

private fun steps(askNotifications: () -> Unit): List<Step> = listOf(
    Step({ L.t("নোটিফিকেশন চালু করুন", "Turn on notifications") },
        { L.t("ওষুধের সময় আর খরচ লেখার কথা মনে করাতে এটা লাগবেই।", "Needed to remind you of medicines and expenses.") },
        { L.t("চালু করুন", "Turn on") },
        { !Notifier.allowed(it) }, { askNotifications() }),
    Step({ L.t("ঠিক সময়ে বাজবে", "Ring on time") },
        { L.t("পরের পেজে BD সাথী-র পাশে সুইচ চালু করুন, তারপর ফিরে আসুন।", "On the next page turn on the switch for BD Sathi, then come back.") },
        { L.t("চালু করুন", "Turn on") },
        { !Alarms.canRingOnTime(it) },
        { c -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) openFirst(c, listOf(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${c.packageName}")))) }),
    Step({ L.t("লক স্ক্রিনে বড় এলার্ম পেজ", "Big alarm page on the lock screen") },
        { L.t("ফোন লক থাকলেও ওষুধের ছবিসহ বড় পেজ খুলবে।", "The big page with the medicine photo opens even when the phone is locked.") },
        { L.t("চালু করুন", "Turn on") },
        { !Notifier.fullScreenAllowed(it) },
        { c -> if (Build.VERSION.SDK_INT >= 34) openFirst(c, listOf(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${c.packageName}")))) }),
    Step({ L.t("লক স্ক্রিনের উপরে দেখান", "Show on the lock screen") },
        { L.t("এই ফোনে \"Show on Lock screen\" আর \"Display pop-up windows while running in the background\" দুটোই চালু করুন।",
            "On this phone turn on \"Show on Lock screen\" and \"Display pop-up windows while running in the background\".") },
        { L.t("চালু করুন", "Turn on") },
        { PhoneMaker.lockScreenAllowed(it) == false }, { PhoneMaker.openLockScreenSettings(it) }),
    Step({ L.t("ব্যাটারি সেভার", "Battery saver") },
        { L.t("ব্যাটারি সেভার যেন BD সাথী বন্ধ না করে: \"No restrictions\" / \"Unrestricted\" বেছে নিন।",
            "So battery saving never stops BD Sathi: choose \"No restrictions\" / \"Unrestricted\".") },
        { L.t("চালু করুন", "Open") },
        { c -> !c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName) },
        { c -> openFirst(c, listOf(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))) }),
    Step({ L.t("Autostart", "Autostart") },
        { L.t("${Build.BRAND} ফোন অনেক সময় অ্যাপ বন্ধ করে দেয়। BD সাথী-র Autostart চালু করুন।",
            "${Build.BRAND} phones often stop apps. Turn on Autostart for BD Sathi.") },
        { L.t("চালু করুন", "Open") },
        { Build.MANUFACTURER.lowercase() in STRICT_MAKERS || Build.BRAND.lowercase() in STRICT_MAKERS },
        { c -> openFirst(c, autostartIntents(c)) }),
    Step({ L.t("এলার্মের ভলিউম", "Alarm volume") },
        { L.t("এলার্মের ভলিউম খুব কম। কম থাকলে মনে করানো শোনা যাবে না।", "The alarm volume is very low, so reminders may not be heard.") },
        { L.t("ভলিউম বাড়ান", "Turn it up") },
        { Volume.tooLow(it) }, { Volume.raise(it) }),
    Step({ L.t("Google Drive-এ নিজে থেকে ব্যাকআপ", "Automatic backup to Google Drive") },
        { L.t("ফোনের Google ব্যাকআপ চালু থাকলে অ্যাপের সব হিসাব আর ওষুধের তালিকা নিজে থেকে আপনার Google Drive-এ থাকে। ফোন হারালে নতুন ফোনে একই Google অ্যাকাউন্টে ঢুকলে সব ফিরে আসে। পরের পেজে \"Backup by Google\" চালু করুন।",
            "With the phone's Google backup on, all accounts and medicines go to your own Google Drive by themselves. On a new phone with the same Google account everything comes back. On the next page turn on \"Backup by Google\".") },
        { L.t("ব্যাকআপ সেটিংস খুলুন", "Open backup settings") },
        { true }, { openGoogleBackup(it) }, unknown = true),
)

/**
 * The first start: the language, then every phone setting that reminders need and the Google
 * backup, one big step at a time. Settings that are already fine are not shown. Every step can be
 * skipped ("পরে করব"); all of them are in Settings too.
 */
@Composable
fun SetupScreen(askNotifications: () -> Unit, refresh: Int, finish: () -> Unit) {
    val context = LocalContext.current
    // 0 = language, 1.. = the phone settings
    var page by rememberSaveable { mutableIntStateOf(0) }
    refresh // read: after coming back from an Android settings page the step is checked again
    val all = steps(askNotifications)
    // decided once, so finishing a step never skips the next one
    var plan by rememberSaveable { mutableStateOf("") }
    if (plan.isEmpty()) plan = all.indices.filter { all[it].needed(context) }.joinToString(",").ifEmpty { "-" }
    val open = plan.split(",").mapNotNull { it.toIntOrNull() }.map { all[it] }
    var tapped by rememberSaveable { mutableStateOf(false) }
    fun done() {
        Store.update { it.copy(setupDone = true) }
        finish()
    }
    fun next() { tapped = false; if (page >= open.size) done() else page++ }

    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(C.green), contentAlignment = Alignment.Center) {
                Text("B", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
            }
            Text("  BD সাথী", color = C.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        if (page == 0) {
            Big("ভাষা বেছে নিন\nChoose a language")
            Wide("বাংলা", C.green) { Store.update { it.copy(bangla = true) }; next() }
            Wide("English", C.green) { Store.update { it.copy(bangla = false) }; next() }
        } else {
            val step = open[page - 1]
            Text(L.t("ধাপ ${L.digits(page.toString())} / ${L.digits(open.size.toString())}", "Step $page of ${open.size}"),
                color = C.muted, fontSize = 16.sp)
            Big(step.title())
            Text(step.text(), color = C.muted, fontSize = 18.sp)
            val fine = if (step.unknown) tapped else !step.needed(context)
            if (!fine) {
                Wide(step.button(), C.green) { tapped = true; step.act(context) }
                TextButton(onClick = { next() }) { Text(L.t("পরে করব (সেটিংস থেকে করা যাবে)", "Later (it is in Settings)"), color = C.muted, fontSize = 17.sp) }
            } else {
                Text(L.t("✓ হয়েছে", "✓ Done"), color = C.green, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Wide(if (page >= open.size) L.t("অ্যাপে ঢুকুন", "Open the app") else L.t("পরের ধাপ", "Next"), C.green) { next() }
            }
            TextButton(onClick = { done() }) { Text(L.t("সব এড়িয়ে অ্যাপে ঢুকুন", "Skip all and open the app"), color = C.muted, fontSize = 15.sp) }
        }
    }
}

@Composable
private fun Big(text: String) = Text(text, color = C.text, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 36.sp,
    modifier = Modifier.semantics { heading() })

@Composable
private fun Wide(text: String, color: Color, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
    }
}
