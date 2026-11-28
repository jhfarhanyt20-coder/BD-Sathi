package com.bdcoder.sathi.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.BuildConfig
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.reminder.Voice

@Composable
fun SettingsScreen(data: SathiData, back: () -> Unit, askNotifications: () -> Unit, refresh: Int) {
    val context = LocalContext.current
    var hasBangla by remember { mutableStateOf<Boolean?>(null) }
    var testing by remember { mutableStateOf(false) }
    LaunchedEffect(refresh) { Voice.hasBangla(context) { hasBangla = it } }
    val exact = Alarms.canRingOnTime(context)
    val notes = Notifier.allowed(context)

    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("সেটিংস", "Settings"), onBack = back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {

            Card(Modifier.fillMaxWidth()) {
                Toggle(L.t("বাংলা ভাষা", "Bangla language"), data.bangla) { on -> Store.update { it.copy(bangla = on) } }
                Toggle(L.t("কথা বলে মনে করাবে", "Say the reminder aloud"), data.voiceOn) { on -> Store.update { it.copy(voiceOn = on) } }
                SmallButton(if (testing) L.t("বলছে...", "Speaking...") else L.t("ভয়েস শুনে দেখুন", "Test the voice"), C.green) {
                    testing = true
                    val text = L.speech("আব্বা", L.t("প্রেশারের ওষুধ", "blood pressure medicine"),
                        L.t("১টা", "1 tablet"), Food.AFTER, data.bangla)
                    Voice.say(context, text, data.bangla) { testing = false }
                }
                if (data.bangla && hasBangla == false) {
                    Text(L.t("ফোনে বাংলা ভয়েস নেই। Google Speech Services থেকে বাংলা ভয়েস নামিয়ে নিন।",
                        "No Bangla voice on this phone. Install it from Google Speech Services."), color = C.amber, fontSize = 15.sp)
                    SmallButton(L.t("ভয়েস সেটিংস খুলুন", "Open voice settings"), C.cardHigh) {
                        runCatching { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }
                }
            }

            Card(Modifier.fillMaxWidth(), color = if (notes) C.card else C.redSoft) {
                Text(L.t("নোটিফিকেশন", "Notifications"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(if (notes) L.t("চালু আছে", "On") else L.t("বন্ধ আছে, তাই মনে করাতে পারবে না", "Off, so reminders cannot show"),
                    color = C.muted, fontSize = 15.sp)
                if (!notes) SmallButton(L.t("চালু করুন", "Turn on"), C.green, askNotifications)
            }

            Card(Modifier.fillMaxWidth(), color = if (exact) C.card else C.amberSoft) {
                Text(L.t("ঠিক সময়ে বাজবে", "Ring on time"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(if (exact) L.t("চালু আছে", "On")
                else L.t("চালু না করলে কয়েক মিনিট দেরিতে বাজতে পারে", "Without it reminders can be a few minutes late"),
                    color = C.muted, fontSize = 15.sp)
                if (!exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SmallButton(L.t("চালু করুন", "Turn on"), C.green) {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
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

@Composable
private fun Toggle(text: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = C.text, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = change,
            colors = SwitchDefaults.colors(checkedTrackColor = C.green))
    }
}
