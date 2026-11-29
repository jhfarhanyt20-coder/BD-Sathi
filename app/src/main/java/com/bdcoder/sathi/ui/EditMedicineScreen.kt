package com.bdcoder.sathi.ui

import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.launch
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.NameReader
import com.bdcoder.sathi.data.Photos
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Schedule
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** line separator for the per-time amounts kept in saved form state */
private const val NL = "\n"

/** Common times, one tap each (no AM/PM mistakes). */
private val PRESETS = listOf(LocalTime.of(8, 0), LocalTime.of(13, 0), LocalTime.of(17, 0), LocalTime.of(21, 0), LocalTime.of(22, 0))

/** Bangla or English digits typed by the user -> number. */
private fun number(text: String): Int? =
    text.map { c -> val i = "০১২৩৪৫৬৭৮৯".indexOf(c); if (i >= 0) '0' + i else c }
        .joinToString("").trim().toIntOrNull()

/** "আজ রাত ১১:২৩" / "কাল সকাল ৮:০০" / "৩ ডিসেম্বর সকাল ৮:০০" */
fun whenText(at: LocalDateTime): String {
    val today = LocalDate.now()
    val day = when (at.toLocalDate()) {
        today -> L.t("আজ", "Today")
        today.plusDays(1) -> L.t("কাল", "Tomorrow")
        else -> L.digits(at.dayOfMonth.toString()) + "/" + L.digits(at.monthValue.toString())
    }
    return "$day ${L.time(at.toLocalTime())}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditMedicineScreen(data: SathiData, medicineId: Long?, profileId: Long, done: () -> Unit) {
    val context = LocalContext.current
    val old = medicineId?.let { data.medicine(it) }
    // rememberSaveable: the form survives turning the phone and the camera app closing BD Sathi
    var name by rememberSaveable { mutableStateOf(old?.name ?: "") }
    var dose by rememberSaveable { mutableStateOf(old?.dose ?: "") }
    val times = rememberSaveable(saver = listSaver(save = { it.map(LocalTime::toString) },
        restore = { saved -> mutableStateListOf<LocalTime>().apply { addAll(saved.map(LocalTime::parse)) } })) {
        mutableStateListOf<LocalTime>().apply { addAll(old?.times ?: emptyList()) }
    }
    var food by rememberSaveable { mutableStateOf(old?.food ?: Food.AFTER) }
    var days by rememberSaveable { mutableStateOf(old?.days?.takeIf { it > 0 }?.toString() ?: "") }
    var stock by rememberSaveable { mutableStateOf(old?.stock?.toString() ?: "") }
    var perTake by rememberSaveable { mutableStateOf((old?.perTake ?: 1).toString()) }
    var owner by rememberSaveable { mutableStateOf(old?.profileId ?: profileId) }
    var photo by rememberSaveable { mutableStateOf(old?.photo) }
    // the photo is loaded in the background, never on the screen thread
    val photoBitmap by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, photo) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.load(context, photo) }
    }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var working by remember { mutableStateOf(false) }
    var restart by rememberSaveable { mutableStateOf(false) }
    var asNeeded by rememberSaveable { mutableStateOf(old?.asNeeded == true) }
    // which days: 0 = every day, 1 = every other day, 2 = chosen days of the week
    var pattern by rememberSaveable { mutableStateOf(when { (old?.everyDays ?: 1) > 1 -> 1; old?.weekdays?.isNotEmpty() == true -> 2; else -> 0 }) }
    var weekdays by rememberSaveable { mutableStateOf(old?.weekdays?.sorted()?.joinToString(",") ?: "") }
    // a different amount at each time (optional)
    var perTime by rememberSaveable { mutableStateOf(old?.doseAt?.isNotEmpty() == true || old?.perTakeAt?.isNotEmpty() == true) }
    var doseAtText by rememberSaveable { mutableStateOf(old?.doseAt?.entries?.joinToString(NL) { it.key + "=" + it.value } ?: "") }
    var perTakeAtText by rememberSaveable { mutableStateOf(old?.perTakeAt?.entries?.joinToString(NL) { it.key + "=" + it.value } ?: "") }
    fun parseMap(text: String) = text.lines().mapNotNull { l -> l.split("=", limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
    fun withEntry(text: String, key: String, value: String) =
        (parseMap(text) + (key to value)).filterValues { it.isNotBlank() }.entries.joinToString(NL) { it.key + "=" + it.value }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var reading by remember { mutableStateOf(false) }

    fun usePicture(uri: Uri?) {
        if (uri == null || working) return
        working = true
        scope.launch {
            // big camera photos take a few seconds to shrink: do it in the background
            val saved = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                Photos.save(context, uri, old?.id ?: 0)
            }
            working = false
            if (saved == null) {
                Toast.makeText(context, L.t("ছবিটা নেওয়া গেল না, আবার চেষ্টা করুন", "Could not use that picture, try again"),
                    Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (photo != old?.photo) Photos.delete(context, photo) // an unsaved earlier pick
            photo = saved
            // read the name printed on the strip
            reading = true
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                NameReader.read(context, saved) { found ->
                    reading = false
                    suggestions = found
                    if (name.isBlank() && found.isNotEmpty()) name = found.first()
                }
            }
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { usePicture(it) }
    val cameraUri = remember {
        FileProvider.getUriForFile(context, "com.bdcoder.sathi.files", Photos.cameraTarget(context))
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) usePicture(cameraUri) }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = L.t("ওষুধের নাম লিখুন", "Enter the medicine name"); return }
        if (times.isEmpty() && !asNeeded) { error = L.t("অন্তত একটা সময় বেছে নিন", "Choose at least one time"); return }
        val d = if (days.isBlank()) 0 else number(days)
        if (d == null || d < 0 || d > 3650) { error = L.t("কতদিন: সঠিক সংখ্যা লিখুন", "Days: enter a valid number"); return }
        val s = if (stock.isBlank()) null else number(stock)
        if (stock.isNotBlank() && (s == null || s < 0)) { error = L.t("কয়টা আছে: সঠিক সংখ্যা লিখুন", "Stock: enter a valid number"); return }
        val per = number(perTake)?.coerceIn(1, 20) ?: 1
        val id = old?.id ?: Store.newId()
        val newTimes = if (asNeeded) emptyList() else times.distinct().sorted()
        // new times or a restarted course count from now: past days are not rewritten as "missed"
        val chosenDays = weekdays.split(",").mapNotNull { it.toIntOrNull() }.filter { it in 1..7 }.toSet()
        if (!asNeeded && pattern == 2 && chosenDays.isEmpty()) { error = L.t("অন্তত একটা দিন বেছে নিন", "Choose at least one day"); return }
        val newWeekdays = if (pattern == 2) chosenDays else emptySet()
        val newEvery = if (pattern == 1) 2 else 1
        val keys = newTimes.map { it.toString() }.toSet()
        val newDoseAt = if (perTime) parseMap(doseAtText).filterKeys { it in keys }.filterValues { it.isNotBlank() } else emptyMap()
        val newPerTakeAt = if (perTime) parseMap(perTakeAtText).filterKeys { it in keys }
            .mapValues { number(it.value)?.coerceIn(1, 20) ?: 0 }.filterValues { it > 0 } else emptyMap()
        val freshRules = old == null || restart || newTimes != old.times || newWeekdays != old.weekdays || newEvery != old.everyDays
        val med = Medicine(
            id = id, profileId = owner, name = n, dose = dose.trim(), times = newTimes,
            food = food, startDate = if (old == null || restart || (newEvery > 1 && newEvery != old.everyDays)) LocalDate.now() else old.startDate,
            days = d, stock = s, perTake = per,
            active = true, lowStockWarned = old?.lowStockWarned == true && s == old.stock,
            photo = photo,
            createdAt = if (freshRules) System.currentTimeMillis() else old!!.createdAt,
            weekdays = newWeekdays, everyDays = newEvery, doseAt = newDoseAt, perTakeAt = newPerTakeAt,
            asNeeded = asNeeded,
        )
        if (old != null && old.photo != photo) Photos.delete(context, old.photo)
        old?.let { o ->
            Alarms.cancel(context, o.id, o.times)
            // notes of removed times must not stay on the screen
            o.times.filter { it !in newTimes }.forEach { com.bdcoder.sathi.reminder.Notifier.clear(context, o.id, it) }
        }
        Store.update { st -> st.copy(medicines = st.medicines.filterNot { it.id == id } + med) }
        Alarms.rescheduleAll(context)
        if (!asNeeded) Schedule.firstRing(med, LocalDateTime.now())?.let {
            Toast.makeText(context, L.t("প্রথম মনে করাবে: ", "First reminder: ") + whenText(it), Toast.LENGTH_LONG).show()
        }
        done()
    }

    Column(Modifier.fillMaxSize().background(C.bg).imePadding()) {
        TopBar(if (old == null) L.t("নতুন ওষুধ", "New medicine") else L.t("ওষুধ বদলান", "Edit medicine"), onBack = done)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {

            Label(L.t("কার ওষুধ", "For"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                data.profiles.forEach { p -> Choice(p.name, p.id == owner) { owner = p.id } }
            }

            Label(L.t("ওষুধের ছবি (পাতা বা বাক্সের) - ছবি দিলে নাম নিজেই বসে যাবে", "Photo of the strip or box - the name fills in by itself"))
            val shownPhoto = photoBitmap
            if (shownPhoto != null) {
                Image(shownPhoto.asImageBitmap(), contentDescription = name, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallButton("📷 " + L.t("ছবি তুলুন", "Take photo"), C.green) { runCatching { camera.launch(cameraUri) } }
                SmallButton("🖼 " + L.t("গ্যালারি", "Gallery"), C.cardHigh) {
                    runCatching { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }
                if (photo != null) TextButton(onClick = { photo = null }) {
                    Text(L.t("সরান", "Remove"), color = C.muted)
                }
            }

            Label(L.t("ওষুধের নাম", "Medicine name"))
            OutlinedTextField(name, { name = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(L.t("যেমন: নাপা", "e.g. Napa")) })
            if (working) Text(L.t("ছবি তৈরি হচ্ছে...", "Preparing the photo..."), color = C.muted, fontSize = 15.sp)
            if (reading) Text(L.t("ছবি থেকে নাম পড়ছে...", "Reading the name from the photo..."), color = C.muted, fontSize = 15.sp)
            if (suggestions.isNotEmpty()) {
                Text(L.t("ছবিতে পাওয়া নাম (চাপ দিয়ে বেছে নিন):", "Names found in the photo (tap one):"), color = C.muted, fontSize = 15.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggestions.forEach { sgt -> Choice(sgt, name == sgt) { name = sgt } }
                }
            }

            Label(L.t("প্রতিবার কতটুকু", "How much each time"))
            OutlinedTextField(dose, { dose = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(L.t("যেমন: ১টা, আধা চামচ", "e.g. 1 tablet")) })

            Choice((if (asNeeded) "✓ " else "") + L.t("শুধু দরকার হলে খাবেন (যেমন ব্যথা বা জ্বর হলে)", "Only when needed (pain, fever...)"), asNeeded) {
                asNeeded = !asNeeded
            }
            if (asNeeded) Text(L.t("এর কোনো এলার্ম বাজবে না। খেলে ওষুধ পেজে 'এইমাত্র খেলাম' চাপবেন।",
                "No alarm for this one. After taking it, tap 'I just took it' on the medicine page."), color = C.muted, fontSize = 14.sp)
            if (!asNeeded) {
            Label(L.t("কখন খাবেন (চাপ দিয়ে বেছে নিন)", "When (tap to choose)"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { t ->
                    val on = t in times
                    Choice((if (on) "✓ " else "") + L.time(t), on) { if (on) times.remove(t) else times.add(t) }
                }
                times.filter { it !in PRESETS }.sorted().forEach { t -> Choice("✓ " + L.time(t) + "  ✕", true) { times.remove(t) } }
                Choice("+ " + L.t("অন্য সময়", "Other time"), false) { picking = true }
            }

            if (times.size > 1) {
                Choice((if (perTime) "✓ " else "") + L.t("প্রতি বেলায় আলাদা মাত্রা", "A different amount at each time"), perTime) { perTime = !perTime }
                if (perTime) {
                    times.sorted().forEach { t ->
                        val key = t.toString()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(L.time(t), color = C.text, fontSize = 16.sp, modifier = Modifier.width(96.dp))
                            OutlinedTextField(parseMap(doseAtText)[key] ?: "", { v -> doseAtText = withEntry(doseAtText, key, v.take(30)) },
                                singleLine = true, modifier = Modifier.weight(1.4f), label = { Text(L.t("কতটুকু", "Amount")) },
                                placeholder = { Text(dose.ifBlank { L.t("১টা", "1 tablet") }) })
                            OutlinedTextField(parseMap(perTakeAtText)[key] ?: "", { v -> perTakeAtText = withEntry(perTakeAtText, key, v.take(2)) },
                                singleLine = true, modifier = Modifier.weight(1f), label = { Text(L.t("কয়টা", "Count")) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                    }
                }
            }

            Label(L.t("কোন দিন খাবেন", "Which days"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(L.t("প্রতিদিন", "Every day"), pattern == 0) { pattern = 0 }
                Choice(L.t("একদিন পর পর", "Every other day"), pattern == 1) { pattern = 1 }
                Choice(L.t("নির্দিষ্ট দিনে", "Chosen days"), pattern == 2) { pattern = 2 }
            }
            if (pattern == 2) {
                // Saturday first, as in Bangladesh
                val names = listOf(6 to L.t("শনি", "Sat"), 7 to L.t("রবি", "Sun"), 1 to L.t("সোম", "Mon"), 2 to L.t("মঙ্গল", "Tue"),
                    3 to L.t("বুধ", "Wed"), 4 to L.t("বৃহঃ", "Thu"), 5 to L.t("শুক্র", "Fri"))
                val chosen = weekdays.split(",").mapNotNull { it.toIntOrNull() }.toSet()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    names.forEach { (n, label) ->
                        val on = n in chosen
                        Choice(label, on) { weekdays = (if (on) chosen - n else chosen + n).sorted().joinToString(",") }
                    }
                }
            }
            if (pattern == 1) Text(L.t("আজ থেকে শুরু, তারপর একদিন পর পর", "Starting today, then every other day"), color = C.muted, fontSize = 14.sp)
            }

            Label(L.t("খাওয়ার আগে না পরে", "Before or after food"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Choice(L.food(Food.BEFORE), food == Food.BEFORE) { food = Food.BEFORE }
                Choice(L.food(Food.AFTER), food == Food.AFTER) { food = Food.AFTER }
                Choice(L.t("যেকোনো সময়", "Any time"), food == Food.ANY) { food = Food.ANY }
            }

            Label(L.t("কতদিন খাবেন (খালি রাখলে চলতেই থাকবে)", "For how many days (empty = no end)"))
            OutlinedTextField(days, { days = it.take(4) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                placeholder = { Text(L.t("যেমন: ৭", "e.g. 7")) })

            if (old != null && old.days > 0) {
                val endText = old.endDate?.let { e -> L.digits("${e.dayOfMonth}/${e.monthValue}") } ?: ""
                Text(L.t("এই কোর্স শেষ হবে: $endText", "This course ends: $endText"), color = C.muted, fontSize = 15.sp)
                Choice((if (restart) "✓ " else "") + L.t("আজ থেকে আবার শুরু করুন", "Start again from today"), restart) { restart = !restart }
            }

            Label(L.t("এখন কয়টা আছে (ঐচ্ছিক, শেষ হওয়ার আগে জানাবে)", "How many you have (optional, warns before it runs out)"))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(stock, { stock = it.take(5) }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(L.t("মোট", "Total")) })
                OutlinedTextField(perTake, { perTake = it.take(2) }, singleLine = true, modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = { Text(L.t("প্রতিবার কয়টা", "Per dose")) })
            }

            if (error.isNotEmpty()) Text(error, color = C.red, fontSize = 16.sp)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SmallButton(L.t("সেভ করুন", "Save"), C.green) { save() }
                if (old != null) SmallButton(L.t("মুছে ফেলুন", "Delete"), C.redSoft) { confirmDelete = true }
            }
            Text(L.t("এই অ্যাপ শুধু মনে করিয়ে দেয়। ওষুধ ও মাত্রা ডাক্তারের কথামতো দিন।",
                "This app only reminds you. Follow your doctor for medicines and doses."), color = C.muted, fontSize = 14.sp)
            Spacer(Modifier.height(40.dp))
        }
    }

    if (picking) {
        TimeDialog(start = LocalTime.now().plusMinutes(2).withSecond(0).withNano(0),
            close = { picking = false }) { t -> if (t !in times) times.add(t); picking = false }
    }

    if (confirmDelete && old != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(L.t("${old.name} মুছবেন?", "Delete ${old.name}?")) },
            text = { Text(L.t("এর সব মনে করানো বন্ধ হবে।", "Its reminders will stop.")) },
            confirmButton = {
                TextButton(onClick = {
                    com.bdcoder.sathi.reminder.Family.deleteMedicine(context, old)
                    confirmDelete = false
                    done()
                }) { Text(L.t("মুছুন", "Delete"), color = C.red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L.t("বাতিল", "Cancel")) } },
        )
    }
}

/**
 * Time picker without AM/PM confusion: "সকাল" or "রাত" is chosen with big buttons
 * and the result is shown in words before saving.
 */
@Composable
private fun TimeDialog(start: LocalTime, close: () -> Unit, pick: (LocalTime) -> Unit) {
    var hour12 by remember { mutableStateOf((start.hour % 12).let { if (it == 0) 12 else it }) }
    var minute by remember { mutableStateOf(start.minute) }
    var pm by remember { mutableStateOf(start.hour >= 12) }
    val time = LocalTime.of((hour12 % 12) + if (pm) 12 else 0, minute)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(L.t("সময় বেছে নিন", "Choose a time")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()) {
                Text(L.time(time), color = C.green, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Choice(L.t("সকাল (AM)", "AM"), !pm) { pm = false }
                    Choice(L.t("দুপুর/রাত (PM)", "PM"), pm) { pm = true }
                }
                Stepper(L.t("ঘণ্টা", "Hour"), L.digits(hour12.toString()),
                    minus = { hour12 = if (hour12 == 1) 12 else hour12 - 1 }, plus = { hour12 = if (hour12 == 12) 1 else hour12 + 1 })
                Stepper(L.t("মিনিট", "Minute"), L.digits("%02d".format(minute)),
                    minus = { minute = (minute + 59) % 60 }, plus = { minute = (minute + 1) % 60 },
                    minus5 = { minute = (minute + 55) % 60 }, plus5 = { minute = (minute + 5) % 60 })
            }
        },
        confirmButton = { TextButton(onClick = { pick(time) }) { Text(L.t("ঠিক আছে", "OK"), fontSize = 18.sp) } },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

@Composable
private fun Stepper(label: String, value: String, minus: () -> Unit, plus: () -> Unit,
                    minus5: (() -> Unit)? = null, plus5: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = C.muted, fontSize = 16.sp, modifier = Modifier.size(width = 58.dp, height = 24.dp))
        minus5?.let { Round("−5", it) }
        Round("−", minus)
        Text(value, color = C.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
        Round("+", plus)
        plus5?.let { Round("+5", it) }
    }
}

@Composable
private fun Round(text: String, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(50)).background(C.cardHigh).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { Text(text, color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Label(text: String) = Text(text, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) {
    Text(text, color = if (on) Color.White else C.text, fontSize = 17.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.green else C.card)
            .selectable(selected = on, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp))
}
