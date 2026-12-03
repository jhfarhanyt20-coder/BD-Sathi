package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.HisabData
import com.bdcoder.sathi.data.HisabStore
import com.bdcoder.sathi.data.Job
import com.bdcoder.sathi.data.Ledger
import com.bdcoder.sathi.data.Measure
import com.bdcoder.sathi.data.Money
import java.time.LocalDate

/** Words for jobs and measurements. */
object JobWords {
    /** ready-made parts to measure, one tap each */
    val ITEMS_BN = listOf("দেওয়াল", "সিলিং", "গ্রিল", "মেঝে", "টাইলস", "রং", "প্লাস্টার", "ছাদ", "দরজা", "জানালা", "সিঁড়ি", "বাথরুম")
    val ITEMS_EN = listOf("Wall", "Ceiling", "Grill", "Floor", "Tiles", "Paint", "Plaster", "Roof", "Door", "Window", "Stairs", "Bathroom")

    /** "রোড ৫, বাসা ১২, মিরপুর" */
    fun title(j: Job, bn: Boolean = L.bn): String = listOfNotNull(
        j.road.takeIf { it.isNotBlank() }?.let { (if (bn) "রোড " else "Road ") + L.digits(it, bn) },
        j.house.takeIf { it.isNotBlank() }?.let { (if (bn) "বাসা " else "House ") + L.digits(it, bn) },
        j.area.takeIf { it.isNotBlank() },
    ).joinToString(", ").ifBlank { if (bn) "নাম ছাড়া কাজ" else "Unnamed job" }

    fun sqft(v: Double, bn: Boolean = L.bn): String {
        val whole = Math.round(v * 100) / 100.0
        val text = if (whole == Math.floor(whole)) Money.format(whole.toLong() * 100, bn) else L.digits("%.2f".format(java.util.Locale.ROOT, whole), bn)
        return text + if (bn) " স্কয়ার ফিট" else " sq ft"
    }

    /** the job as plain text, to send */
    fun statement(data: HisabData, j: Job, bn: Boolean = L.bn): String {
        val lines = mutableListOf(title(j, bn))
        if (j.ownerName.isNotBlank() || j.ownerPhone.isNotBlank()) lines += (if (bn) "কাজ: " else "For: ") + listOf(j.ownerName, j.ownerPhone).filter { it.isNotBlank() }.joinToString(" · ")
        data.ledger(j.contractorId)?.let { lines += (if (bn) "ঠিকাদার: " else "Contractor: ") + it.name }
        if (j.note.isNotBlank()) lines += j.note
        lines += ""
        val ms = data.measuresOf(j.id)
        ms.forEach { m ->
            lines += "${m.item}: ${sqft(m.sqft, bn)}" + if (m.rate > 0) " × ${Money.taka(m.rate, bn)} = ${Money.taka(m.amount, bn)}" else ""
        }
        lines += ""
        lines += (if (bn) "মোট মাপ: " else "Total size: ") + sqft(ms.sumOf { it.sqft }, bn)
        if (ms.any { it.rate > 0 }) lines += (if (bn) "মোট টাকা: " else "Total: ") + Money.taka(ms.sumOf { it.amount }, bn)
        j.closedOn?.let { lines += (if (bn) "কাজ শেষ: " else "Finished: ") + HisabWords.date(it, bn) }
        lines += ""
        lines += if (bn) "— BD সাথী অ্যাপের হিসাব" else "— from the BD Sathi app"
        return lines.joinToString("\n")
    }
}

/** A mason or worker in the contractor's list: days, owed, and close / delete right there. */
@Composable
fun WorkerCard(data: HisabData, w: Ledger, open: () -> Unit) {
    val we = data.entriesOf(w.id)
    val wt = Money.totals(w.book, we)
    var ask by remember { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth(), color = if (w.closedOn != null) C.cardHigh else C.card, onClick = open) {
        Text(w.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text(listOf(
            L.t("কাজ ", "Worked ") + Money.daysText(Money.daysWorked(we), L.bn) + L.t(" দিন", " days"),
            L.t("অনুপস্থিত ", "Absent ") + L.digits(Money.daysAbsent(we).toString()),
            L.t("নিল ", "Took ") + Money.taka(wt.outSum - wt.inSum, L.bn),
        ).joinToString(" · "), color = C.muted, fontSize = 14.sp)
        Text(HisabWords.balance(w.book, wt.balance), color = moneyColor(HisabWords.good(w.book, wt.balance)), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (w.closedOn != null) {
                Text(L.t("ক্লোজ হয়েছে ", "Closed ") + HisabWords.date(w.closedOn), color = C.green, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { HisabStore.reopen(w.id) }) { Text(L.t("আবার খুলুন", "Open again"), color = C.muted) }
            } else {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { ask = "close" }) { Text("✓ " + L.t("ক্লোজ", "Close"), color = C.green) }
            }
            TextButton(onClick = { ask = "delete" }) { Text(L.t("মুছুন", "Delete"), color = C.red) }
        }
    }
    ask?.let { what ->
        AlertDialog(onDismissRequest = { ask = null },
            title = { Text(if (what == "close") L.t("${w.name}-এর হিসাব ক্লোজ?", "Close ${w.name}'s account?") else L.t("${w.name}-কে মুছবেন?", "Delete ${w.name}?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (what == "close") {
                        WorkerTotals(we)
                        Text(HisabWords.balance(w.book, wt.balance), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    } else Text(L.t("তার সব দিনের হিসাব মুছে যাবে, ফেরত আনা যাবে না। কাজ শেষ হলে মুছে না দিয়ে ক্লোজ করুন।",
                        "All their days are deleted and cannot be brought back. When the work ends, close instead of deleting."))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (what == "close") HisabStore.close(w.id, LocalDate.now()) else HisabStore.deleteLedger(w.id)
                    ask = null
                }) { Text(if (what == "close") L.t("ক্লোজ করুন", "Close it") else L.t("মুছুন", "Delete"), color = if (what == "close") C.green else C.red) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(L.t("না", "No")) } })
    }
}

@Composable
fun JobCard(data: HisabData, j: Job, open: () -> Unit) {
    val ms = data.measuresOf(j.id)
    Card(Modifier.fillMaxWidth(), color = if (j.closedOn != null) C.cardHigh else C.card, onClick = open) {
        Text(JobWords.title(j), color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        listOf(j.ownerName, L.digits(j.ownerPhone)).filter { it.isNotBlank() }.joinToString(" · ").takeIf { it.isNotBlank() }
            ?.let { Text(it, color = C.muted, fontSize = 15.sp) }
        Text(L.t("${L.digits(ms.size.toString())}টা মাপ · মোট ", "${ms.size} parts · ") + JobWords.sqft(ms.sumOf { it.sqft }) +
            if (ms.any { it.rate > 0 }) " · " + Money.taka(ms.sumOf { it.amount }, L.bn) else "", color = C.text, fontSize = 15.sp)
        j.closedOn?.let { Text(L.t("কাজ শেষ ", "Finished ") + HisabWords.date(it), color = C.green, fontSize = 14.sp) }
    }
}

/** One job: the house, whose work, and every measured part with its size and money. */
@Composable
fun JobScreen(data: HisabData, jobId: Long, back: () -> Unit) {
    val job = data.job(jobId) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { back() }; return }
    val context = LocalContext.current
    val ms = data.measuresOf(job.id)
    var editJob by remember { mutableStateOf(false) }
    var measure by remember { mutableStateOf<Measure?>(null) }
    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(JobWords.title(job), onBack = back) {
            if (job.ownerPhone.isNotBlank()) IconButton(onClick = { dial(context, job.ownerPhone) }) {
                Icon(Icons.Filled.Call, contentDescription = L.t("কল করুন", "Call"), tint = C.green)
            }
            IconButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, JobWords.statement(data, job))
                runCatching { context.startActivity(android.content.Intent.createChooser(send, L.t("মাপ পাঠান", "Send the sizes"))) }
            }) { Icon(Icons.Filled.Share, contentDescription = L.t("মাপ পাঠান", "Send the sizes"), tint = C.muted) }
            IconButton(onClick = { editJob = true }) { Icon(Icons.Filled.Edit, contentDescription = L.t("বদলান", "Edit"), tint = C.muted) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    listOfNotNull(
                        job.ownerName.takeIf { it.isNotBlank() }?.let { L.t("কার কাজ: ", "Whose work: ") + it },
                        job.ownerPhone.takeIf { it.isNotBlank() }?.let { L.t("মোবাইল: ", "Mobile: ") + L.digits(it) },
                        data.ledger(job.contractorId)?.let { L.t("ঠিকাদার: ", "Contractor: ") + it.name },
                        job.note.takeIf { it.isNotBlank() },
                    ).forEach { Text(it, color = C.text, fontSize = 16.sp) }
                    Row { Text(L.t("মোট মাপ", "Total size"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(JobWords.sqft(ms.sumOf { it.sqft }), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                    if (ms.any { it.rate > 0 }) Row { Text(L.t("মোট টাকা", "Total money"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(Money.taka(ms.sumOf { it.amount }, L.bn), color = C.green, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                }
            }
            job.closedOn?.let { done ->
                item {
                    Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                        Text(L.t("কাজ শেষ ", "Finished ") + HisabWords.date(done), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        SmallButton(L.t("আবার খুলুন", "Open again"), C.cardHigh) { HisabStore.saveJob(job.copy(closedOn = null)) }
                    }
                }
            }
            if (job.closedOn == null) item {
                SmallButton("+ " + L.t("মাপ যোগ করুন (দেওয়াল, সিলিং, গ্রিল...)", "Add a size (wall, ceiling, grill...)"), C.blue) {
                    measure = Measure(0, job.id, "", 0.0)
                }
            }
            if (ms.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    listOf(L.t("কী", "Part") to 1.3f, L.t("স্কয়ার ফিট", "Sq ft") to 1.1f, L.t("রেট", "Rate") to 0.8f, L.t("টাকা", "Money") to 1.1f)
                        .forEach { (h, w) -> Text(h, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(w)) }
                }
            }
            items(ms, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).clickable { measure = m }
                    .padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1.3f)) {
                        Text(m.item, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        if (m.note.isNotBlank()) Text(m.note, color = C.muted, fontSize = 13.sp)
                    }
                    Text(JobWords.sqft(m.sqft).substringBefore(" "), color = C.text, fontSize = 15.sp, modifier = Modifier.weight(1.1f))
                    Text(if (m.rate > 0) Money.format(m.rate, L.bn) else "–", color = C.muted, fontSize = 15.sp, modifier = Modifier.weight(0.8f))
                    Text(if (m.rate > 0) Money.format(m.amount, L.bn) else "–", color = C.green, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1.1f))
                }
            }
            if (job.closedOn == null && ms.isNotEmpty()) item {
                TextButton(onClick = { HisabStore.saveJob(job.copy(closedOn = LocalDate.now())) }) {
                    Text(L.t("✓ কাজ শেষ, ক্লোজ করুন", "✓ Work finished, close it"), color = C.green, fontSize = 17.sp)
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }
    if (editJob) JobDialog(job, close = { editJob = false }) {}
    measure?.let { m -> MeasureDialog(m, close = { measure = null }) }
}

/** Start or change a job: road, house, area, whose work and their number. */
@Composable
fun JobDialog(job: Job, close: () -> Unit, created: (Long) -> Unit) {
    var road by remember { mutableStateOf(job.road) }
    var house by remember { mutableStateOf(job.house) }
    var area by remember { mutableStateOf(job.area) }
    var owner by remember { mutableStateOf(job.ownerName) }
    var phone by remember { mutableStateOf(job.ownerPhone) }
    var note by remember { mutableStateOf(job.note) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text(L.t("এই কাজ মুছবেন?", "Delete this job?")) },
            text = { Text(L.t("এর সব মাপ মুছে যাবে, ফেরত আনা যাবে না।", "All its sizes are deleted and cannot be brought back.")) },
            confirmButton = { TextButton(onClick = { HisabStore.deleteJob(job.id); confirmDelete = false; close() }) { Text(L.t("মুছুন", "Delete"), color = C.red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L.t("না", "No")) } })
        return
    }
    @Composable fun Field(v: String, set: (String) -> Unit, label: String, type: KeyboardType = KeyboardType.Text) =
        OutlinedTextField(v, { set(it.take(60)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = type), label = { Text(label) })
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (job.id == 0L) L.t("নতুন বাড়ির কাজ", "New job") else L.t("কাজ বদলান", "Edit job")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(road, { road = it }, L.t("রোড নম্বর", "Road number"))
                Field(house, { house = it }, L.t("বাসা নম্বর", "House number"))
                Field(area, { area = it }, L.t("এলাকা (ঐচ্ছিক)", "Area (optional)"))
                Field(owner, { owner = it }, L.t("কার কাজ (স্যার / মালিকের নাম)", "Whose work (owner's name)"))
                Field(phone, { phone = it }, L.t("তার মোবাইল নম্বর", "Their mobile number"), KeyboardType.Phone)
                Field(note, { note = it }, L.t("অন্য কথা (ঐচ্ছিক)", "Other notes (optional)"))
                if (job.id > 0) TextButton(onClick = { confirmDelete = true }) { Text(L.t("এই কাজ মুছে ফেলুন", "Delete this job"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = listOf(road, house, area, owner).any { it.isNotBlank() }, onClick = {
                val id = HisabStore.saveJob(job.copy(road = road.trim(), house = house.trim(), area = area.trim(),
                    ownerName = owner.trim(), ownerPhone = phone.trim(), note = note.trim()))
                close()
                if (job.id == 0L) created(id)
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** Add or change one measured part: what, how many square feet (or length x width), the rate. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MeasureDialog(m: Measure, close: () -> Unit) {
    var item by remember { mutableStateOf(m.item) }
    var size by remember { mutableStateOf(if (m.sqft > 0) JobWords.sqft(m.sqft, false).substringBefore(" ").replace(",", "") else "") }
    var rate by remember { mutableStateOf(if (m.rate > 0) Money.format(m.rate, false).replace(",", "") else "") }
    var note by remember { mutableStateOf(m.note) }
    val sqft = Money.sqft(size)
    val rateValue = if (rate.isBlank()) 0L else Money.parse(rate)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (m.id == 0L) L.t("মাপ যোগ করুন", "Add a size") else L.t("মাপ বদলান", "Edit size")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (if (L.bn) JobWords.ITEMS_BN else JobWords.ITEMS_EN).forEach { name ->
                        val on = item == name
                        Text(name, color = if (on) Color.White else C.text, fontSize = 15.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.blue else C.cardHigh)
                                .clickable { item = name }.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
                OutlinedTextField(item, { item = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(L.t("কী (অথবা নিজে লিখুন)", "Part (or type it)")) })
                OutlinedTextField(size, { size = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    isError = size.isNotBlank() && sqft == null,
                    label = { Text(L.t("কত স্কয়ার ফিট", "How many square feet")) },
                    supportingText = {
                        Text(if (sqft != null && Regex("[x×*+]").containsMatchIn(size)) L.t("মোট ", "Total ") + JobWords.sqft(sqft)
                        else L.t("লম্বা x চওড়াও লেখা যায়: ১০x১২", "Length x width works too: 10x12"))
                    })
                OutlinedTextField(rate, { rate = it.take(10) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = rateValue == null,
                    label = { Text(L.t("প্রতি স্কয়ার ফিট কত টাকা (ঐচ্ছিক)", "Tk per square foot (optional)")) },
                    supportingText = {
                        if (sqft != null && (rateValue ?: 0) > 0) Text(L.t("মোট ", "Total ") + Money.taka(Math.round(sqft * rateValue!!), L.bn))
                    })
                OutlinedTextField(note, { note = it.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(L.t("কোথায় / অন্য কথা (ঐচ্ছিক)", "Where / note (optional)")) })
                if (m.id > 0) TextButton(onClick = { HisabStore.deleteMeasure(m.id); close() }) { Text(L.t("এই মাপ মুছুন", "Delete this size"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = item.isNotBlank() && sqft != null && rateValue != null, onClick = {
                HisabStore.saveMeasure(m.copy(item = item.trim(), sqft = sqft ?: return@TextButton, rate = rateValue ?: 0, note = note.trim()))
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}
