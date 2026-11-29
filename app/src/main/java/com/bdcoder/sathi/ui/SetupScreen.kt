package com.bdcoder.sathi.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.PhoneMaker
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.reminder.Volume

/** One step of the first-run guide. [needed] false = already fine on this phone, so it is skipped. */
private class Step(
    val title: () -> String,
    val text: () -> String,
    val button: () -> String,
    val needed: (Context) -> Boolean,
    val act: (Context) -> Unit,
)

private fun steps(askNotifications: () -> Unit): List<Step> = listOf(
    Step({ L.t("নোটিফিকেশন চালু করুন", "Turn on notifications") },
        { L.t("ওষুধের সময় হলে ফোনে নোট দেখানোর জন্য এটা লাগবেই।", "Needed to show a note when a medicine is due.") },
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
)

/**
 * The first-run guide: language, who takes the medicine, then every phone setting that
 * reminders need, one big step at a time, and a test alarm at the end. Settings that are
 * already fine are skipped. It can be opened again from Settings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(data: SathiData, askNotifications: () -> Unit, refresh: Int, finish: () -> Unit) {
    val context = LocalContext.current
    // 0 = language, 1 = person, 2.. = phone settings, last = test
    var page by rememberSaveable { mutableIntStateOf(0) }
    refresh // read: after coming back from an Android settings page the step is checked again
    val all = steps(askNotifications)
    // decided once, so finishing a step never skips the next one
    var plan by rememberSaveable { mutableStateOf("") }
    if (plan.isEmpty()) plan = all.indices.filter { all[it].needed(context) }.joinToString(",").ifEmpty { "-" }
    val open = plan.split(",").mapNotNull { it.toIntOrNull() }.map { all[it] }

    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(C.green), contentAlignment = Alignment.Center) {
                Text("B", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
            Text("  BD সাথী", color = C.text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        when {
            page == 0 -> {
                Big(L.t("স্বাগতম!", "Welcome!"))
                Text(L.t("BD সাথী ওষুধ খাওয়ার সময় কথা বলে মনে করিয়ে দেয়। শুরু করতে ভাষা বেছে নিন।",
                    "BD Sathi reminds you aloud when to take medicine. Choose a language to start."), color = C.muted, fontSize = 18.sp)
                Wide("বাংলা", if (data.bangla) C.green else C.cardHigh) { Store.update { it.copy(bangla = true) }; page = 1 }
                Wide("English", if (!data.bangla) C.green else C.cardHigh) { Store.update { it.copy(bangla = false) }; page = 1 }
            }
            page == 1 -> {
                Big(L.t("কে ওষুধ খাবেন?", "Who takes the medicine?"))
                Text(L.t("একজন বেছে নিন। পরে আরও মানুষ যোগ করা যাবে।", "Pick one. You can add more people later."), color = C.muted, fontSize = 18.sp)
                val first = data.profiles.firstOrNull()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("নিজে") + Profile.RELATIONS).forEach { r ->
                        val on = first?.name == r
                        Text(r, color = if (on) Color.White else C.text, fontSize = 19.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.green else C.card)
                                .clickable {
                                    if (first != null) Store.update { d -> d.copy(profiles = d.profiles.map { if (it.id == first.id) it.copy(name = r) else it }) }
                                }.padding(horizontal = 16.dp, vertical = 10.dp))
                    }
                }
                Wide(L.t("পরের ধাপ", "Next"), C.green) { page = 2 }
            }
            page - 2 < open.size -> {
                val step = open[page - 2]
                Text(L.t("ধাপ ${L.digits((page - 1).toString())} / ${L.digits(open.size.toString())}", "Step ${page - 1} of ${open.size}"),
                    color = C.muted, fontSize = 16.sp)
                Big(step.title())
                Text(step.text(), color = C.muted, fontSize = 18.sp)
                if (step.needed(context)) {
                    Wide(step.button(), C.green) { step.act(context) }
                    TextButton(onClick = { page++ }) { Text(L.t("পরে করব", "Later"), color = C.muted, fontSize = 18.sp) }
                } else {
                    Text(L.t("✓ চালু হয়েছে", "✓ Done"), color = C.green, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Wide(L.t("পরের ধাপ", "Next"), C.green) { page++ }
                }
            }
            else -> {
                Big(L.t("সব তৈরি!", "All set!"))
                Text(L.t("একটা পরীক্ষার এলার্ম বাজিয়ে দেখুন: ১ মিনিট পরে বাজবে। ফোন লক করে রেখে দিন।",
                    "Try a test alarm: it rings in 1 minute. Lock the phone and wait."), color = C.muted, fontSize = 18.sp)
                Wide(L.t("১ মিনিট পরে বাজিয়ে দেখুন", "Ring in 1 minute"), C.green) {
                    Alarms.test(context, 60)
                    android.widget.Toast.makeText(context, L.t("১ মিনিট পরে বাজবে", "Rings in 1 minute"), android.widget.Toast.LENGTH_LONG).show()
                }
                Wide(L.t("ওষুধ যোগ করতে যান", "Go and add a medicine"), C.cardHigh) {
                    Store.update { it.copy(setupDone = true) }
                    finish()
                }
            }
        }
        if (page < 2) {
            TextButton(onClick = { Store.update { it.copy(setupDone = true) }; finish() }) {
                Text(L.t("এড়িয়ে যান", "Skip"), color = C.muted, fontSize = 16.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun Big(text: String) = Text(text, color = C.text, fontSize = 30.sp, fontWeight = FontWeight.Bold,
    modifier = Modifier.semantics { heading() })

@Composable
private fun Wide(text: String, color: Color, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
        shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(64.dp)) {
        Text(text, fontSize = 21.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}
