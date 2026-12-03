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
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Groups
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

/** The medicine page in five tabs: today, all medicines, history, stock, family. */
@Composable
fun MedicineScreen(
    data: SathiData,
    profileId: Long,
    selectProfile: (Long) -> Unit,
    back: () -> Unit,
    add: () -> Unit,
    edit: (Long) -> Unit,
    tab: Int = 0,
    selectTab: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    // the list follows the clock: a dose turns "due" without leaving the screen
    var tick by remember { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); tick++ } }
    val now = remember(tick) { LocalDateTime.now() }
    val today = now.toLocalDate()
    var newProfile by remember { mutableStateOf(false) }
    var editProfile by remember { mutableStateOf<Profile?>(null) }
    val tabs = listOf(L.t("আজ", "Today"), L.t("সব ওষুধ", "All medicines"), L.t("ইতিহাস", "History"),
        L.t("স্টক", "Stock"), L.t("পরিবার", "Family"))
    val current = tab.coerceIn(0, tabs.size - 1)

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(L.t("ওষুধ", "Medicine") + (data.profile(profileId)?.name?.takeIf { current != 4 }?.let { " · $it" } ?: ""), onBack = back)
            Tabs(tabs, listOf(Icons.Filled.Today, Icons.Filled.Medication, Icons.Filled.History,
                Icons.Filled.Inventory2, Icons.Filled.Groups), current, C.green, columns = 5, select = selectTab)
            if (current != 4) {
                // whose medicines
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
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
            }
            when (current) {
                2 -> HistoryBody(data, profileId)
                else -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (current) {
                        0 -> TodayTab(data, profileId, now, showHistory = { selectTab(2) }, context = context)
                        1 -> AllTab(data, profileId, today, edit)
                        3 -> StockTab(data, profileId, edit)
                        4 -> FamilyTab(data, now, open = { selectProfile(it); selectTab(0) }, editProfile = { editProfile = it }, add = { newProfile = true })
                    }
                    Spacer(Modifier.height(90.dp))
                }
            }
        }
        if (current == 0 || current == 1) {
            ExtendedFloatingActionButton(
                onClick = add, containerColor = C.green, contentColor = androidx.compose.ui.graphics.Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(L.t("ওষুধ যোগ করুন", "Add medicine"), fontSize = 18.sp) },
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            )
        }
    }

    if (newProfile) {
        ProfileDialog(null, close = { newProfile = false }) { selectProfile(it) }
    }
    editProfile?.let { p -> ProfileDialog(p, close = { editProfile = null }) {} }
}

@Composable
private fun TodayTab(data: SathiData, profileId: Long, now: LocalDateTime, showHistory: () -> Unit, context: android.content.Context) {
    val today = now.toLocalDate()
    val doses = Schedule.day(data, profileId, today, now)
    val missedWeek = Schedule.missed(data, profileId, 7, now).size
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
        Card(Modifier.fillMaxWidth(), color = C.redSoft, onClick = showHistory) {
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
}

@Composable
private fun AllTab(data: SathiData, profileId: Long, today: java.time.LocalDate, edit: (Long) -> Unit) {
    val mine = data.medicines.filter { it.profileId == profileId }
    if (mine.isEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Text(L.t("এখনো কোনো ওষুধ যোগ করা হয়নি।", "No medicine added yet."), color = C.muted, fontSize = 17.sp)
        }
        return
    }
    val (running, finished) = mine.partition { m -> m.active && (m.endDate == null || !today.isAfter(m.endDate)) }
    for ((title, list) in listOf(L.t("চলছে", "Ongoing") to running, L.t("শেষ বা বন্ধ", "Finished or stopped") to finished)) {
        if (list.isEmpty()) continue
        Text(title + " (${L.digits(list.size.toString())})", color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        list.forEach { m -> MedicineCard(m, today) { edit(m.id) } }
    }
    Text(L.t("ওষুধে চাপ দিলে বদলানো, বন্ধ বা মুছে ফেলা যায়।", "Tap a medicine to change, stop or delete it."), color = C.muted, fontSize = 13.sp)
}

@Composable
private fun MedicineCard(m: com.bdcoder.sathi.data.Medicine, today: java.time.LocalDate, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Thumb(m.photo)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(m.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text(if (m.asNeeded) L.t("দরকার হলে", "When needed") else m.times.joinToString(", ") { L.time(it) },
                    color = C.muted, fontSize = 15.sp)
                if (!m.active) Text(L.t("বন্ধ আছে", "Stopped"), color = C.muted, fontSize = 14.sp)
                else if (m.endDate != null && today.isAfter(m.endDate)) Text(L.t("কোর্স শেষ", "Course finished"), color = C.muted, fontSize = 14.sp)
            }
            m.stock?.let { s ->
                if (m.lowStock) Pill(L.t("${L.digits(s.toString())} টা বাকি", "$s left"), C.text, C.amberSoft)
                else Pill(L.t("${L.digits(s.toString())} টা", "$s left"), C.muted, C.cardHigh)
            }
        }
    }
}

/** Stock: how long each medicine lasts, add what was bought, send a buying list. */
@Composable
private fun StockTab(data: SathiData, profileId: Long, edit: (Long) -> Unit) {
    val context = LocalContext.current
    val mine = data.medicines.filter { it.profileId == profileId && it.active }
    val counted = mine.filter { it.stock != null }.sortedBy { it.daysLeft ?: Int.MAX_VALUE }
    val notCounted = mine.filter { it.stock == null }
    var buying by remember { mutableStateOf<com.bdcoder.sathi.data.Medicine?>(null) }
    val low = data.medicines.filter { it.active && it.lowStock }
    if (low.isNotEmpty()) {
        Card(Modifier.fillMaxWidth(), color = C.amberSoft) {
            Text(L.t("শীঘ্রই কিনতে হবে: ${L.digits(low.size.toString())}টা ওষুধ", "Buy soon: ${low.size} medicines"),
                color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(low.joinToString(", ") { m -> m.name + (data.profile(m.profileId)?.name?.let { " ($it)" } ?: "") }, color = C.text, fontSize = 15.sp)
            SmallButton(L.t("কেনার তালিকা পাঠান", "Send the buying list"), C.green) {
                val text = L.t("ওষুধ কিনতে হবে:", "Medicines to buy:") + "\n" + low.joinToString("\n") { m ->
                    "• ${m.name}" + (data.profile(m.profileId)?.name?.let { " ($it)" } ?: "") +
                        L.t(" — ${L.digits(m.stock.toString())}টা বাকি", " — ${m.stock} left")
                }
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, text)
                runCatching { context.startActivity(android.content.Intent.createChooser(send, L.t("তালিকা পাঠান", "Send the list"))) }
            }
        }
    }
    if (counted.isEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Text(L.t("কোনো ওষুধের স্টক গোনা হচ্ছে না। ওষুধ বদলাতে গিয়ে \"কয়টা আছে\" লিখলে এখানে দেখাবে কত দিন চলবে।",
                "No medicine's stock is counted. Enter \"how many you have\" on a medicine to see how long it lasts."), color = C.muted, fontSize = 16.sp)
        }
    }
    counted.forEach { m ->
        Card(Modifier.fillMaxWidth(), color = if (m.lowStock) C.amberSoft else C.card) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Thumb(m.photo)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(m.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                    Text(L.t("${L.digits(m.stock.toString())}টা আছে", "${m.stock} left"), color = C.text, fontSize = 16.sp)
                    Text(m.daysLeft?.let { L.t("আনুমানিক ${L.digits(it.toString())} দিন চলবে", "Lasts about $it days") }
                        ?: L.t("দরকার হলে খাওয়ার ওষুধ", "Taken when needed"), color = if (m.lowStock) C.amber else C.muted, fontSize = 15.sp)
                }
            }
            SmallButton(L.t("কিনেছি, যোগ করুন", "Bought, add to stock"), C.green) { buying = m }
        }
    }
    if (notCounted.isNotEmpty()) {
        Text(L.t("স্টক গোনা হচ্ছে না (চাপ দিয়ে সংখ্যা দিন):", "Stock not counted (tap to enter it):"), color = C.muted, fontSize = 15.sp)
        notCounted.forEach { m ->
            Text("• " + m.name, color = C.text, fontSize = 17.sp, modifier = Modifier.clickable { edit(m.id) }.padding(vertical = 6.dp))
        }
    }
    buying?.let { m ->
        var count by remember(m.id) { mutableStateOf("") }
        val n = count.map { c -> "০১২৩৪৫৬৭৮৯".indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("").trim().toIntOrNull()?.takeIf { it in 1..9999 }
        AlertDialog(onDismissRequest = { buying = null },
            title = { Text(L.t("${m.name}: কয়টা কিনলেন?", "${m.name}: how many did you buy?")) },
            text = {
                androidx.compose.material3.OutlinedTextField(count, { count = it.take(4) }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                    label = { Text(L.t("ট্যাবলেট বা ডোজের সংখ্যা", "Tablets or doses")) })
            },
            confirmButton = {
                TextButton(enabled = n != null, onClick = {
                    Store.update { d -> d.copy(medicines = d.medicines.map {
                        if (it.id == m.id) it.copy(stock = (it.stock ?: 0) + (n ?: 0)).let { x -> x.copy(lowStockWarned = x.lowStock) } else it
                    }) }
                    com.bdcoder.sathi.Widget.refresh(context)
                    buying = null
                }) { Text(L.t("যোগ করুন", "Add")) }
            },
            dismissButton = { TextButton(onClick = { buying = null }) { Text(L.t("বাতিল", "Cancel")) } })
    }
}

/** Everyone at a glance: today's doses, missed this week, medicines running low. */
@Composable
private fun FamilyTab(data: SathiData, now: LocalDateTime, open: (Long) -> Unit, editProfile: (Profile) -> Unit, add: () -> Unit) {
    Text(L.t("পরিবারের সবার আজকের অবস্থা। নামে চাপ দিলে তার ওষুধ খুলবে।", "Everyone's day at a glance. Tap a name to open their medicines."),
        color = C.muted, fontSize = 15.sp)
    data.profiles.forEach { p ->
        val doses = Schedule.day(data, p.id, now.toLocalDate(), now)
        val taken = doses.count { it.state == Schedule.State.DONE }
        val missed = Schedule.missed(data, p.id, 7, now).size
        val meds = data.medicines.count { it.profileId == p.id && it.active }
        val low = data.medicines.count { it.profileId == p.id && it.active && it.lowStock }
        Card(Modifier.fillMaxWidth(), onClick = { open(p.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (p.voiceFile != null) "🎤 " else "") + p.name, color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { editProfile(p) }) { Text("✎ " + L.t("বদলান", "Edit"), color = C.muted) }
            }
            Text(L.t("${L.digits(meds.toString())}টা ওষুধ চলছে", "$meds medicines"), color = C.muted, fontSize = 15.sp)
            if (doses.isNotEmpty()) Text(L.t("আজ ${L.digits(taken.toString())}/${L.digits(doses.size.toString())} বার খাওয়া হয়েছে", "Today $taken/${doses.size} taken"),
                color = if (taken == doses.size) C.green else C.text, fontSize = 16.sp)
            if (missed > 0) Text(L.t("গত ৭ দিনে ${L.digits(missed.toString())} বার মিস", "$missed missed in 7 days"), color = C.red, fontSize = 15.sp)
            if (low > 0) Text(L.t("${L.digits(low.toString())}টা ওষুধ শীঘ্রই কিনতে হবে", "$low medicines to buy soon"), color = C.amber, fontSize = 15.sp)
        }
    }
    SmallButton("+ " + L.t("মানুষ যোগ করুন", "Add a person"), C.green, add)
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
