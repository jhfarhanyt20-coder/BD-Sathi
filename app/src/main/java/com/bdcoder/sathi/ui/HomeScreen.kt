package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.reminder.Schedule
import com.bdcoder.sathi.update.UpdateState
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * Categories of the app. Each one is its own part; a new category is one more
 * entry here plus its screens.
 */
enum class Category { MEDICINE }

@Composable
fun HomeScreen(data: SathiData, open: (Category) -> Unit, settings: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val update by com.bdcoder.sathi.update.Updater.state.collectAsStateWithLifecycle()
    val alarmsReady = com.bdcoder.sathi.reminder.Notifier.allowed(context) && com.bdcoder.sathi.reminder.Alarms.canRingOnTime(context) &&
        com.bdcoder.sathi.reminder.Notifier.fullScreenAllowed(context) && com.bdcoder.sathi.PhoneMaker.lockScreenAllowed(context) != false &&
        !com.bdcoder.sathi.reminder.Volume.tooLow(context)
    val now = LocalDateTime.now()
    val due = data.profiles.sumOf { p ->
        Schedule.day(data, p.id, now.toLocalDate(), now).count { it.state == Schedule.State.DUE || it.state == Schedule.State.LATER }
    }
    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar("BD সাথী", onBack = null) {
            IconButton(onClick = settings) { Icon(Icons.Filled.Settings, contentDescription = L.t("সেটিংস", "Settings"), tint = C.muted) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(L.t("আপনার প্রতিদিনের সাথী", "Your everyday helper"), color = C.muted, fontSize = 17.sp)
            if (update is UpdateState.Available || update is UpdateState.Ready || update is UpdateState.Downloading) {
                Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                    UpdateLine(update)
                    if (update !is UpdateState.Downloading) {
                        SmallButton(L.t("এখনই আপডেট করুন", "Update now"), C.green) {
                            scope.launch { com.bdcoder.sathi.update.Updater.installNow(context) }
                        }
                    }
                }
            }
            if (!alarmsReady) {
                Card(Modifier.fillMaxWidth(), color = C.amberSoft, onClick = settings) {
                    Text(L.t("⚠ এলার্ম পুরোপুরি চালু নেই", "⚠ Alarms are not fully on"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(L.t("ঠিক করতে এখানে চাপুন", "Tap here to fix"), color = C.muted, fontSize = 15.sp)
                }
            }
            CategoryCard(
                icon = Icons.Filled.Medication, color = C.green,
                title = L.t("ওষুধ", "Medicine"),
                subtitle = if (data.medicines.isEmpty()) L.t("ওষুধ খাওয়ার সময় মনে করিয়ে দেবে", "Reminds you when to take medicine")
                else L.t("আজ বাকি ${L.digits(due.toString())} বার", "$due left today"),
                onClick = { open(Category.MEDICINE) },
            )
            CategoryCard(
                icon = Icons.Filled.MoreHoriz, color = C.cardHigh,
                title = L.t("আরও আসছে", "More coming"),
                subtitle = L.t("নতুন সুবিধা শীঘ্রই এখানে যোগ হবে", "New features will appear here soon"),
                onClick = null,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CategoryCard(icon: ImageVector, color: Color, title: String, subtitle: String, onClick: (() -> Unit)?) {
    Card(Modifier.fillMaxWidth(), color = C.card, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)).background(color), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(36.dp))
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(title, color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = C.muted, fontSize = 16.sp)
            }
        }
    }
}
