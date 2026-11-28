package com.bdcoder.sathi.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import java.time.LocalDate
import java.time.LocalTime

private val PRESETS = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(21, 0))

/** Bangla or English digits typed by the user -> number. */
private fun number(text: String): Int? =
    text.map { c -> val i = "০১২৩৪৫৬৭৮৯".indexOf(c); if (i >= 0) '0' + i else c }
        .joinToString("").trim().toIntOrNull()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditMedicineScreen(data: SathiData, medicineId: Long?, profileId: Long, done: () -> Unit) {
    val context = LocalContext.current
    val old = medicineId?.let { data.medicine(it) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var dose by remember { mutableStateOf(old?.dose ?: "") }
    val times = remember { mutableStateListOf<LocalTime>().apply { addAll(old?.times ?: listOf(LocalTime.of(8, 0))) } }
    var food by remember { mutableStateOf(old?.food ?: Food.AFTER) }
    var days by remember { mutableStateOf(old?.days?.takeIf { it > 0 }?.toString() ?: "") }
    var stock by remember { mutableStateOf(old?.stock?.toString() ?: "") }
    var perTake by remember { mutableStateOf((old?.perTake ?: 1).toString()) }
    var owner by remember { mutableStateOf(old?.profileId ?: profileId) }
    var error by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    fun pickTime(start: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(context, { _, h, m -> onPicked(LocalTime.of(h, m)) }, start.hour, start.minute, false).show()
    }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { error = L.t("ওষুধের নাম লিখুন", "Enter the medicine name"); return }
        if (times.isEmpty()) { error = L.t("অন্তত একটা সময় দিন", "Add at least one time"); return }
        val d = if (days.isBlank()) 0 else number(days)
        if (d == null || d < 0 || d > 3650) { error = L.t("কতদিন: সঠিক সংখ্যা লিখুন", "Days: enter a valid number"); return }
        val s = if (stock.isBlank()) null else number(stock)
        if (stock.isNotBlank() && (s == null || s < 0)) { error = L.t("কয়টা আছে: সঠিক সংখ্যা লিখুন", "Stock: enter a valid number"); return }
        val per = number(perTake)?.coerceIn(1, 20) ?: 1
        val id = old?.id ?: Store.newId()
        val med = Medicine(
            id = id, profileId = owner, name = n, dose = dose.trim(), times = times.distinct().sorted(),
            food = food, startDate = old?.startDate ?: LocalDate.now(), days = d, stock = s, perTake = per,
            active = true, lowStockWarned = old?.lowStockWarned == true && s == old.stock,
        )
        old?.let { Alarms.cancel(context, it.id, it.times) }
        Store.update { st -> st.copy(medicines = st.medicines.filterNot { it.id == id } + med) }
        Alarms.rescheduleAll(context)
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

            Label(L.t("ওষুধের নাম", "Medicine name"))
            OutlinedTextField(name, { name = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(L.t("যেমন: নাপা", "e.g. Napa")) })

            Label(L.t("প্রতিবার কতটুকু", "How much each time"))
            OutlinedTextField(dose, { dose = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(L.t("যেমন: ১টা, আধা চামচ", "e.g. 1 tablet")) })

            Label(L.t("কখন খাবেন", "When"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                times.sorted().forEach { t ->
                    Choice(L.time(t) + "  ✕", true) { times.remove(t) }
                }
                Choice("+ " + L.t("সময় যোগ", "Add time"), false) {
                    val suggestion = PRESETS.firstOrNull { it !in times } ?: LocalTime.of(12, 0)
                    pickTime(suggestion) { if (it !in times) times.add(it) }
                }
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

    if (confirmDelete && old != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(L.t("${old.name} মুছবেন?", "Delete ${old.name}?")) },
            text = { Text(L.t("এর সব মনে করানো বন্ধ হবে।", "Its reminders will stop.")) },
            confirmButton = {
                TextButton(onClick = {
                    Alarms.cancel(context, old.id, old.times)
                    Store.update { st -> st.copy(medicines = st.medicines.filterNot { it.id == old.id }) }
                    confirmDelete = false
                    done()
                }) { Text(L.t("মুছুন", "Delete"), color = C.red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L.t("বাতিল", "Cancel")) } },
        )
    }
}

@Composable
private fun Label(text: String) = Text(text, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) {
    Text(text, color = if (on) Color.White else C.text, fontSize = 17.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.green else C.card)
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp))
}
