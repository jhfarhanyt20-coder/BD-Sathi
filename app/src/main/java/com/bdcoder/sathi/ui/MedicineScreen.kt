package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Doses
import com.bdcoder.sathi.reminder.Schedule
import java.time.LocalDateTime

@Composable
fun MedicineScreen(
    data: SathiData,
    profileId: Long,
    selectProfile: (Long) -> Unit,
    back: () -> Unit,
    add: () -> Unit,
    edit: (Long) -> Unit,
    history: () -> Unit,
) {
    val context = LocalContext.current
    // the list follows the clock: a dose turns "due" without leaving the screen
    var tick by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    val now = remember(tick) { LocalDateTime.now() }
    val today = now.toLocalDate()
    val doses = Schedule.day(data, profileId, today, now)
    val missedWeek = Schedule.missed(data, profileId, 7, now).size
    var newProfile by remember { mutableStateOf(false) }
    var editProfile by remember { mutableStateOf<Profile?>(null) }

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(L.t("ওষুধ", "Medicine"), onBack = back) {
                IconButton(onClick = history) { Icon(Icons.Filled.History, contentDescription = L.t("ইতিহাস", "History"), tint = C.muted) }
            }
            // whose medicines
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                data.profiles.forEach { p ->
                    val on = p.id == profileId
                    Text((if (p.voiceFile != null) "🎤 " else "") + p.name + if (on) "  ✎" else "", color = if (on) androidx.compose.ui.graphics.Color.White else C.text, fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.green else C.card)
                            .clickable { if (on) editProfile = p else selectProfile(p.id) }
                            .padding(horizontal = 16.dp, vertical = 9.dp))
                }
                Text("+ " + L.t("মানুষ যোগ", "Add person"), color = C.green, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(50)).background(C.card)
                        .clickable { newProfile = true }.padding(horizontal = 16.dp, vertical = 9.dp))
            }
            Text(L.t("✎ চিহ্ন দেওয়া নামে চাপ দিলে নাম বদলানো, কণ্ঠ রেকর্ড বা মুছে ফেলা যায়",
                "Tap the name with ✎ to rename, record a voice or delete"),
                color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(L.t("আজকের ওষুধ", "Today"), color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (doses.isEmpty()) {
                    Card(Modifier.fillMaxWidth()) {
                        Text(L.t("আজ কোনো ওষুধ নেই। নিচের বাটন দিয়ে ওষুধ যোগ করুন।",
                            "No medicine today. Add one with the button below."), color = C.muted, fontSize = 17.sp)
                    }
                }
                doses.forEach { d -> DoseRow(d,
                    taken = { Doses.mark(context, d.medicine.id, today, d.time, DoseStatus.TAKEN) },
                    skip = { Doses.mark(context, d.medicine.id, today, d.time, DoseStatus.SKIPPED) },
                    undo = { Doses.unmark(d.medicine.id, today, d.time) })
                }
                if (missedWeek > 0) {
                    Card(Modifier.fillMaxWidth(), color = C.redSoft, onClick = history) {
                        Text(L.t("গত ৭ দিনে ${L.digits(missedWeek.toString())} বার ওষুধ খাওয়া হয়নি", "$missedWeek doses missed in the last 7 days"),
                            color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(L.t("দেখতে চাপুন", "Tap to see"), color = C.muted, fontSize = 15.sp)
                    }
                }
                val whenNeeded = data.medicines.filter { it.profileId == profileId && it.asNeeded && it.active }
                if (whenNeeded.isNotEmpty()) {
                    Text(L.t("দরকার হলে খাওয়ার ওষুধ", "When needed"), color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    whenNeeded.forEach { m ->
                        val todays = data.logs.filter { it.medicineId == m.id && it.date == today && it.status == DoseStatus.TAKEN }.sortedBy { it.time }
                        Card(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Thumb(m.photo)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(m.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (todays.isEmpty()) L.t("আজ খাওয়া হয়নি", "Not taken today")
                                    else L.t("আজ ${L.digits(todays.size.toString())} বার: ", "Today ${todays.size}x: ") + todays.joinToString(", ") { L.time(it.time) },
                                        color = C.muted, fontSize = 15.sp)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                SmallButton(L.t("এইমাত্র খেলাম", "I just took it"), C.green) {
                                    Doses.mark(context, m.id, today, java.time.LocalTime.now().withSecond(0).withNano(0), DoseStatus.TAKEN)
                                }
                                todays.lastOrNull()?.let { last ->
                                    TextButton(onClick = { Doses.unmark(m.id, today, last.time) }) { Text(L.t("ভুল হয়েছে", "Undo"), color = C.muted) }
                                }
                            }
                        }
                    }
                }
                val mine = data.medicines.filter { it.profileId == profileId }
                if (mine.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(L.t("সব ওষুধ", "All medicines"), color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    mine.forEach { m ->
                        Card(Modifier.fillMaxWidth(), onClick = { edit(m.id) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Thumb(m.photo)
                                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                    Text(m.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (m.asNeeded) L.t("দরকার হলে", "When needed") else m.times.joinToString(", ") { L.time(it) },
                                        color = C.muted, fontSize = 15.sp)
                                    if (!m.runsOn(today) && m.endDate != null && today.isAfter(m.endDate)) {
                                        Text(L.t("কোর্স শেষ", "Course finished"), color = C.muted, fontSize = 14.sp)
                                    }
                                }
                                m.stock?.let { s ->
                                    if (m.lowStock) Pill(L.t("${L.digits(s.toString())} টা বাকি", "$s left"), C.text, C.amberSoft)
                                    else Pill(L.t("${L.digits(s.toString())} টা", "$s left"), C.muted, C.cardHigh)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(90.dp))
            }
        }
        ExtendedFloatingActionButton(
            onClick = add, containerColor = C.green, contentColor = androidx.compose.ui.graphics.Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(L.t("ওষুধ যোগ করুন", "Add medicine"), fontSize = 18.sp) },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
    }

    if (newProfile) {
        ProfileDialog(null, close = { newProfile = false }) { selectProfile(it) }
    }
    editProfile?.let { p -> ProfileDialog(p, close = { editProfile = null }) {} }
}

@Composable
private fun DoseRow(d: Schedule.Dose, taken: () -> Unit, skip: () -> Unit, undo: () -> Unit) {
    val color = when (d.state) {
        Schedule.State.DONE -> C.green
        Schedule.State.SKIPPED, Schedule.State.SKIPPED_BEFORE_START -> C.muted
        Schedule.State.MISSED -> C.red
        Schedule.State.DUE -> C.amber
        Schedule.State.LATER -> C.blue
    }
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Dot(color)
            Box(Modifier.padding(start = 10.dp)) { Thumb(d.medicine.photo, 64) }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(L.time(d.time), color = C.muted, fontSize = 15.sp)
                Text(d.medicine.name, color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                val detail = listOf(d.medicine.doseFor(d.time), L.food(d.medicine.food)).filter { it.isNotBlank() }.joinToString(" · ")
                if (detail.isNotBlank()) Text(detail, color = C.muted, fontSize = 15.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when (d.state) {
                Schedule.State.DONE -> {
                    Pill(L.t("খাওয়া হয়েছে", "Taken"), C.text, C.greenSoft)
                    TextButton(onClick = undo) { Text(L.t("ভুল হয়েছে", "Undo"), color = C.muted) }
                }
                Schedule.State.SKIPPED -> {
                    Pill(L.t("বাদ দেওয়া", "Skipped"), C.muted, C.cardHigh)
                    TextButton(onClick = undo) { Text(L.t("ভুল হয়েছে", "Undo"), color = C.muted) }
                }
                else -> {
                    val farAhead = d.state == Schedule.State.LATER &&
                        java.time.Duration.between(java.time.LocalTime.now(), d.time).toMinutes() > 60
                    if (farAhead) {
                        // a big "Taken" button hours early is easy to tap by mistake
                        Pill(L.t("পরে", "Later"), C.muted, C.cardHigh)
                        TextButton(onClick = taken) { Text(L.t("আগেই খেয়ে ফেলেছি", "Already took it"), color = C.muted) }
                    } else {
                        if (d.state == Schedule.State.MISSED) Pill(L.t("মিস হয়েছে", "Missed"), C.text, C.redSoft)
                        SmallButton(L.t("খেয়েছি", "Taken"), C.green, taken)
                        TextButton(onClick = skip) { Text(L.t("বাদ দিন", "Skip"), color = C.muted) }
                    }
                }
            }
        }
    }
}
