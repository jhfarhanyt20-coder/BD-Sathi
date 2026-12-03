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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.TableView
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
import com.bdcoder.sathi.data.Cost
import com.bdcoder.sathi.data.Excel
import com.bdcoder.sathi.data.Hazira
import com.bdcoder.sathi.data.KajData
import com.bdcoder.sathi.data.KajStore
import com.bdcoder.sathi.data.Site
import java.time.LocalDate

/** The site's title and its short detail lines (from the work book when linked). */
fun siteLines(data: KajData, s: Site): Pair<String, List<String>> {
    val job = data.job(s.jobId)
    return if (job != null) {
        val lines = jobLines(job)
        (lines.firstOrNull() ?: L.t("কাজ", "Work")) to lines.drop(1)
    } else s.name.ifBlank { L.t("নাম ছাড়া সাইট", "Unnamed site") } to listOf(s.address).filter { it.isNotBlank() }
}

private fun tk(v: Long) = "৳ " + Hazira.format(v, L.bn)

/** The sites in the contractor's third tab, each with what was spent. */
@Composable
fun SiteList(data: KajData, open: (Long) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (data.sites.isEmpty()) item {
            Text(L.t("এখনো কোনো সাইট নেই। নিচের বাটন দিয়ে সাইট যোগ করুন।", "No site yet. Add one with the button below."),
                color = C.muted, fontSize = 17.sp)
        }
        items(data.sites.sortedByDescending { it.createdAt }, key = { it.id }) { s ->
            val (title, lines) = siteLines(data, s)
            Card(Modifier.fillMaxWidth(), onClick = { open(s.id) }) {
                Text(title, color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                lines.forEach { Text(it, color = C.muted, fontSize = 14.sp) }
                Text(L.t("মোট খরচ ", "Spent ") + tk(data.costsOf(s.id).sumOf { it.amount }), color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

/** Add or change a site: pick one of the work book's jobs, or write a name and address. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SiteDialog(data: KajData, site: Site?, close: () -> Unit, created: (Long) -> Unit) {
    var jobId by remember { mutableStateOf(site?.jobId ?: 0L) }
    var name by remember { mutableStateOf(site?.name ?: "") }
    var address by remember { mutableStateOf(site?.address ?: "") }
    var sure by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (site == null) L.t("নতুন সাইট", "New site") else L.t("সাইট বদলান", "Edit site")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (data.jobs.isNotEmpty()) {
                    Text(L.t("কাজের হিসাব থেকে বাছুন:", "Pick from the work book:"), color = C.text, fontSize = 16.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        data.jobs.forEach { j ->
                            val on = jobId == j.id
                            Text(jobLines(j).firstOrNull() ?: L.t("কাজ", "Work"), color = if (on) Color.White else C.text, fontSize = 15.sp,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.blue else C.cardHigh)
                                    .clickable { jobId = if (on) 0 else j.id }.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                    Text(L.t("অথবা আলাদা লিখুন:", "Or write it on its own:"), color = C.text, fontSize = 16.sp)
                }
                OutlinedTextField(name, { name = it.take(50); if (it.isNotBlank()) jobId = 0 }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    enabled = jobId == 0L, label = { Text(L.t("সাইটের নাম", "Site name")) })
                OutlinedTextField(address, { address = it.take(80) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    enabled = jobId == 0L, label = { Text(L.t("ঠিকানা", "Address")) })
                if (site != null) {
                    if (!sure) TextButton(onClick = { sure = true }) { Text(L.t("এই সাইট মুছে ফেলুন", "Delete this site"), color = C.red) }
                    else TextButton(onClick = { KajStore.deleteSite(site.id); close() }) { Text(L.t("নিশ্চিত, সব খরচসহ মুছুন", "Sure, delete with all costs"), color = C.red) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = jobId != 0L || name.isNotBlank(), onClick = {
                val s = (site ?: Site(0)).copy(jobId = jobId, name = if (jobId != 0L) "" else name.trim(), address = if (jobId != 0L) "" else address.trim())
                val id = KajStore.saveSite(s)
                close()
                if (site == null) created(id)
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** One site: details small at the top left, then every cost (what, taka, day) and the total. */
@Composable
fun SiteScreen(data: KajData, siteId: Long, back: () -> Unit) {
    val site = data.site(siteId) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { back() }; return }
    val context = LocalContext.current
    val costs = data.costsOf(site.id)
    val (title, lines) = siteLines(data, site)
    var edit by remember { mutableStateOf(false) }
    var cost by remember { mutableStateOf<Cost?>(null) }
    var heard by remember { mutableStateOf("") }

    val listen = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == android.app.Activity.RESULT_OK && !text.isNullOrBlank()) {
            val (what, amount) = Hazira.cost(text)
            heard = text
            cost = Cost(0, site.id, LocalDate.now(), what, amount ?: 0)
        }
    }
    fun speak() {
        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (L.bn) "bn-BD" else "en-US")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, L.t("বলুন, যেমন: সিমেন্ট দশ বস্তা পাঁচ হাজার টাকা", "Say e.g.: cement ten bags five thousand taka"))
        runCatching { listen.launch(intent) }.onFailure {
            android.widget.Toast.makeText(context, L.t("এই ফোনে মুখে বলে লেখার সুবিধা নেই। Google অ্যাপ চালু আছে কিনা দেখুন।",
                "This phone has no speech typing. Check that the Google app is on."), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("সাইট খরচ", "Site costs"), onBack = back) {
            IconButton(onClick = { shareExcel(context, title, Excel.site(data, site, title, lines, L.bn)) }) {
                Icon(Icons.Filled.TableView, contentDescription = L.t("Excel বের করুন", "Make Excel"), tint = C.green)
            }
            IconButton(onClick = { edit = true }) { Icon(Icons.Filled.Edit, contentDescription = L.t("বদলান", "Edit"), tint = C.muted) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(title, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            lines.forEach { Text(it, color = C.muted, fontSize = 14.sp) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t("মোট খরচ", "Spent in all"), color = C.muted, fontSize = 17.sp, modifier = Modifier.weight(1f))
                        Text(tk(costs.sumOf { it.amount }), color = C.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("+ " + L.t("খরচ লিখুন", "Write a cost"), C.blue) { heard = ""; cost = Cost(0, site.id, LocalDate.now(), "", 0) }
                    SmallButton("🎤 " + L.t("মুখে বলুন", "Say it"), C.green) { speak() }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    listOf(L.t("তারিখ", "Date") to 1.2f, L.t("কী খরচ", "What") to 2f, L.t("টাকা", "Taka") to 1.1f)
                        .forEach { (h, w) -> Text(h, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(w)) }
                }
            }
            if (costs.isEmpty()) item {
                Text(L.t("এখনো কোনো খরচ লেখা হয়নি।", "No costs written yet."), color = C.muted, fontSize = 16.sp, modifier = Modifier.padding(8.dp))
            }
            items(costs, key = { it.id }) { c ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.card).clickable { heard = ""; cost = c }
                    .padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(HazWords.date(c.date).substringBeforeLast(" "), color = C.muted, fontSize = 14.sp, modifier = Modifier.weight(1.2f))
                    Text(c.what.ifBlank { "–" }, color = C.text, fontSize = 15.sp, modifier = Modifier.weight(2f))
                    Text(Hazira.format(c.amount, L.bn), color = C.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.1f))
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }
    if (edit) SiteDialog(data, site, close = { edit = false }) {}
    cost?.let { c -> CostDialog(c, heard, close = { cost = null }) }
}

/** One cost: what (details), how many taka, which day. Shows what was heard when it was said. */
@Composable
private fun CostDialog(start: Cost, heard: String, close: () -> Unit) {
    val context = LocalContext.current
    var what by remember { mutableStateOf(start.what) }
    var amount by remember { mutableStateOf(if (start.amount > 0) start.amount.toString() else "") }
    var date by remember { mutableStateOf(start.date) }
    val value = Hazira.taka(amount)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (start.id == 0L) L.t("খরচ লিখুন", "Write a cost") else L.t("খরচ বদলান", "Edit cost")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (heard.isNotBlank()) Text(L.t("শুনেছি: ", "Heard: ") + "\"$heard\"", color = C.muted, fontSize = 14.sp)
                OutlinedTextField(what, { what = it.take(120) }, modifier = Modifier.fillMaxWidth(), maxLines = 3,
                    label = { Text(L.t("কী খরচ (যেমন: সিমেন্ট ১০ বস্তা)", "What (e.g. cement 10 bags)")) })
                OutlinedTextField(amount, { amount = it.take(9) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = amount.isNotBlank() && value == null,
                    label = { Text(L.t("কত টাকা", "How many taka")) })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L.t("তারিখ: ", "Date: ") + HazWords.date(date), color = C.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        android.app.DatePickerDialog(context, { _, y, mo, d -> date = LocalDate.of(y, mo + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }) { Text(L.t("বদলান", "Change"), color = C.blue) }
                }
                if (start.id > 0) TextButton(onClick = { KajStore.deleteCost(start.id); close() }) { Text(L.t("এই খরচ মুছুন", "Delete this cost"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = {
                KajStore.saveCost(start.copy(what = what.trim(), amount = value ?: return@TextButton, date = date))
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}
