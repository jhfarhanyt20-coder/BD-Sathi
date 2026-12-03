package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Roofing
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.bdcoder.sathi.data.Job
import com.bdcoder.sathi.data.Kaj
import com.bdcoder.sathi.data.KajData
import com.bdcoder.sathi.data.KajStore
import com.bdcoder.sathi.data.Size
import com.bdcoder.sathi.data.SizeKind

/** Opens the phone's dialer with the number filled in (the person presses call themselves). */
fun dial(context: android.content.Context, phone: String) {
    val digits = phone.map { c -> "০১২৩৪৫৬৭৮৯".indexOf(c).let { i -> if (i >= 0) '0' + i else c } }
        .filter { it.isDigit() || it == '+' }.joinToString("")
    if (digits.isNotEmpty()) runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$digits")))
    }
}

/** The job's address and owner as short lines: "মিরপুর ১০ · রোড ১০ · বাসা ১২", "বিল্ডিং ...", "মালিক ..." */
fun jobLines(j: Job, bn: Boolean = L.bn): List<String> = listOf(
    listOfNotNull(
        j.area.takeIf { it.isNotBlank() },
        j.road.takeIf { it.isNotBlank() }?.let { (if (bn) "রোড " else "Road ") + it },
        j.holding.takeIf { it.isNotBlank() }?.let { (if (bn) "বাসা " else "House ") + it },
    ).joinToString(" · "),
    listOfNotNull(
        j.buildingName.takeIf { it.isNotBlank() },
        j.buildingNo.takeIf { it.isNotBlank() }?.let { (if (bn) "বিল্ডিং নং " else "Building no ") + it },
        j.flat.takeIf { it.isNotBlank() }?.let { (if (bn) "ফ্ল্যাট " else "Flat ") + it },
    ).joinToString(" · "),
    listOfNotNull(
        j.ownerName.takeIf { it.isNotBlank() }?.let { (if (bn) "মালিক: " else "Owner: ") + it },
        j.ownerPhone.takeIf { it.isNotBlank() },
    ).joinToString(" · "),
).filter { it.isNotBlank() }

/** The contractor page: three tabs; the first is the work book (কাজের হিসাব). */
@Composable
fun ContractorScreen(data: KajData, tab: Int, selectTab: (Int) -> Unit, back: () -> Unit, openJob: (Long) -> Unit,
                     openMistri: (Long) -> Unit = {}, openSite: (Long) -> Unit = {}) {
    var adding by remember { mutableStateOf(false) }
    var addingSite by remember { mutableStateOf(false) }
    var addingMistri by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(L.t("ঠিকাদার", "Contractor"), onBack = back)
            Tabs(listOf(L.t("কাজের হিসাব", "Work"), L.t("মিস্ত্রির হিসাব", "Masons"), L.t("সাইট খরচ", "Site costs")),
                listOf(Icons.Filled.HomeWork, Icons.Filled.Groups, Icons.Filled.ReceiptLong), tab.coerceIn(0, 2), C.blue,
                columns = 3, select = selectTab)
            if (tab == 0) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (data.jobs.isEmpty()) item {
                        Text(L.t("এখনো কোনো কাজ নেই। নিচের বাটন দিয়ে কাজ যোগ করুন।", "No work yet. Add one with the button below."),
                            color = C.muted, fontSize = 17.sp)
                    }
                    items(data.jobs.sortedByDescending { it.createdAt }, key = { it.id }) { j ->
                        Card(Modifier.fillMaxWidth(), onClick = { openJob(j.id) }) {
                            val lines = jobLines(j)
                            Text(lines.firstOrNull() ?: L.t("নাম ছাড়া কাজ", "Unnamed work"), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            lines.drop(1).forEach { Text(it, color = if (it.startsWith(L.t("মালিক", "Owner"))) C.text else C.muted, fontSize = 15.sp) }
                            // jobs on the same road are told apart by the owner, so a missing owner is pointed out
                            if (j.ownerName.isBlank() && j.ownerPhone.isBlank())
                                Text(L.t("মালিকের নাম-নম্বর লেখা হয়নি", "Owner's name and number not written"), color = C.amber, fontSize = 14.sp)
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
            if (tab == 1) MistriList(data, openMistri)
            if (tab == 2) SiteList(data, openSite)
        }
        if (tab == 0) ExtendedFloatingActionButton(
            onClick = { adding = true }, containerColor = C.blue, contentColor = Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(L.t("নতুন কাজ", "New work"), fontSize = 18.sp) },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
        if (tab == 2) ExtendedFloatingActionButton(
            onClick = { addingSite = true }, containerColor = C.blue, contentColor = Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(L.t("নতুন সাইট", "New site"), fontSize = 18.sp) },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
        if (tab == 1) ExtendedFloatingActionButton(
            onClick = { addingMistri = true }, containerColor = C.blue, contentColor = Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(L.t("নতুন মিস্ত্রি", "New mason"), fontSize = 18.sp) },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
    }
    if (adding) JobDialog(Job(0), close = { adding = false }) { openJob(it) }
    if (addingMistri) MistriDialog(null, close = { addingMistri = false }) { openMistri(it) }
    if (addingSite) SiteDialog(data, null, close = { addingSite = false }) { openSite(it) }
}

/** Write or change where the work is and whose it is. */
@Composable
fun JobDialog(job: Job, close: () -> Unit, created: (Long) -> Unit) {
    var area by remember { mutableStateOf(job.area) }
    var road by remember { mutableStateOf(job.road) }
    var holding by remember { mutableStateOf(job.holding) }
    var buildingName by remember { mutableStateOf(job.buildingName) }
    var buildingNo by remember { mutableStateOf(job.buildingNo) }
    var flat by remember { mutableStateOf(job.flat) }
    var owner by remember { mutableStateOf(job.ownerName) }
    var phone by remember { mutableStateOf(job.ownerPhone) }
    var confirmDelete by remember { mutableStateOf(false) }
    if (confirmDelete) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text(L.t("এই কাজ মুছবেন?", "Delete this work?")) },
            text = { Text(L.t("এর সব মাপ মুছে যাবে, ফেরত আনা যাবে না।", "All its sizes are deleted and cannot be brought back.")) },
            confirmButton = { TextButton(onClick = { KajStore.deleteJob(job.id); confirmDelete = false; close() }) { Text(L.t("মুছুন", "Delete"), color = C.red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L.t("না", "No")) } })
        return
    }
    @Composable fun Field(v: String, set: (String) -> Unit, label: String, type: KeyboardType = KeyboardType.Text) =
        OutlinedTextField(v, { set(it.take(60)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = type), label = { Text(label) })
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (job.id == 0L) L.t("নতুন কাজ", "New work") else L.t("কাজের ঠিকানা বদলান", "Edit the work")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Field(area, { area = it }, L.t("এলাকা (যেমন: মিরপুর ১০)", "Area (e.g. Mirpur 10)"))
                Field(road, { road = it }, L.t("রোড নং", "Road no"))
                Field(holding, { holding = it }, L.t("বাসা / হোল্ডিং নং", "House / holding no"))
                Field(buildingName, { buildingName = it }, L.t("বিল্ডিংয়ের নাম", "Building name"))
                Field(buildingNo, { buildingNo = it }, L.t("বিল্ডিং নং", "Building no"))
                Field(flat, { flat = it }, L.t("ফ্ল্যাট নং", "Flat no"))
                Field(owner, { owner = it }, L.t("মালিকের নাম", "Owner's name"))
                Field(phone, { phone = it }, L.t("মালিকের মোবাইল নম্বর", "Owner's mobile number"), KeyboardType.Phone)
                if (job.id > 0) TextButton(onClick = { confirmDelete = true }) { Text(L.t("এই কাজ মুছে ফেলুন", "Delete this work"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = listOf(area, road, holding, buildingName, buildingNo, flat, owner, phone).any { it.isNotBlank() }, onClick = {
                val id = KajStore.saveJob(job.copy(area = area.trim(), road = road.trim(), holding = holding.trim(),
                    buildingName = buildingName.trim(), buildingNo = buildingNo.trim(), flat = flat.trim(),
                    ownerName = owner.trim(), ownerPhone = phone.trim()))
                close()
                if (job.id == 0L) created(id)
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** One job: its details small at the top left, its parts (সিলিং, দেওয়াল, গ্রিল...) as tabs, the room sizes below. */
@Composable
fun KajJobScreen(data: KajData, jobId: Long, back: () -> Unit) {
    val job = data.job(jobId) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { back() }; return }
    val context = LocalContext.current
    var partIndex by rememberSaveable(jobId) { mutableStateOf(0) }
    val part = job.parts.getOrNull(partIndex.coerceIn(0, (job.parts.size - 1).coerceAtLeast(0)))
    var editJob by remember { mutableStateOf(false) }
    var newPart by remember { mutableStateOf(false) }
    var editPart by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf<Size?>(null) }
    var heard by remember { mutableStateOf("") }

    val listen = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == android.app.Activity.RESULT_OK && !text.isNullOrBlank() && part != null) {
            val h = Kaj.heard(text)
            heard = text
            size = if (h.amount != null) Size(0, job.id, part, h.room, SizeKind.OTHER, h.amount, unit = h.unit)
            else Size(0, job.id, part, h.room, if (h.width != null || h.length == null) SizeKind.AREA else SizeKind.RUNNING,
                h.length ?: 0.0, h.width ?: 0.0)
        }
    }
    fun speak() {
        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (L.bn) "bn-BD" else "en-US")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                L.t("বলুন, যেমন: মাস্টার বেড দশ ফুট দুই ইঞ্চি বাই আট ফুট পাঁচ ইঞ্চি, অথবা: দরজা বারো টা",
                    "Say e.g.: master bed ten feet two inch by eight feet five inch, or: doors twelve pcs"))
        runCatching { listen.launch(intent) }.onFailure {
            android.widget.Toast.makeText(context, L.t("এই ফোনে মুখে বলে লেখার সুবিধা নেই। Google অ্যাপ চালু আছে কিনা দেখুন।",
                "This phone has no speech typing. Check that the Google app is on."), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().background(C.bg)) {
        // the title says which job this is: its address
        TopBar(jobLines(job).firstOrNull() ?: L.t("কাজের হিসাব", "Work"), onBack = back) {
            if (job.ownerPhone.isNotBlank()) IconButton(onClick = { dial(context, job.ownerPhone) }) {
                Icon(Icons.Filled.Call, contentDescription = L.t("মালিককে কল করুন", "Call the owner"), tint = C.green)
            }
            IconButton(onClick = { shareExcel(context, job.area.ifBlank { "kaj" }, com.bdcoder.sathi.data.Excel.job(data, job, L.bn)) }) {
                Icon(Icons.Filled.TableView, contentDescription = L.t("Excel বের করুন", "Make Excel"), tint = C.green)
            }
            IconButton(onClick = { editJob = true }) { Icon(Icons.Filled.Edit, contentDescription = L.t("ঠিকানা বদলান", "Edit details"), tint = C.muted) }
        }
        // the details, small, top left
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            jobLines(job).drop(1).forEach { Text(it, color = C.muted, fontSize = 14.sp, lineHeight = 18.sp) }
        }
        Spacer(Modifier.height(8.dp))
        // the parts as tabs, plus one tile to add a new part
        Tabs(job.parts + L.t("+ নতুন", "+ New"), job.parts.map { partIcon(it) } + Icons.Filled.Add,
            if (part == null) -1 else partIndex.coerceIn(0, job.parts.size - 1), C.blue, columns = 4) { i ->
            if (i == job.parts.size) newPart = true else partIndex = i
        }
        if (part == null) {
            Text(L.t("\"+ নতুন\" চেপে আপনার কাজের ভাগ যোগ করুন, যেমন: রং, ওয়্যারিং, দরজা, প্লাম্বিং।",
                "Tap \"+ New\" to add the parts of your work, e.g. paint, wiring, doors, plumbing."),
                color = C.muted, fontSize = 16.sp, modifier = Modifier.padding(16.dp))
            return@Column
        }
        val sizes = data.sizesOf(job.id, part)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(part, color = C.text, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = { editPart = true }) { Text("✎ " + L.t("নাম বদলান / মুছুন", "Rename / delete"), color = C.muted, fontSize = 14.sp) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("+ " + L.t("মাপ লিখুন", "Add a size"), C.blue) { heard = ""; size = Size(0, job.id, part, "", SizeKind.AREA, 0.0) }
                    SmallButton("🎤 " + L.t("মুখে বলুন", "Say it"), C.green) { speak() }
                }
            }
            if (sizes.isEmpty()) item {
                Text(L.t("এখনো কোনো মাপ নেই।", "No sizes yet."), color = C.muted, fontSize = 16.sp)
            }
            items(sizes, key = { it.id }) { s ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card).clickable { heard = ""; size = s }
                    .padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.room.ifBlank { "–" }, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        if (s.kind != SizeKind.OTHER) Text(Kaj.length(s.length, L.bn) + if (s.kind == SizeKind.AREA) " × " + Kaj.length(s.width, L.bn) else "",
                            color = C.muted, fontSize = 14.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Kaj.totalText(s.kind, s.total, L.bn, s.unit), color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        if (s.rate > 0) Text("× ৳ " + Kaj.money(s.rate, L.bn) + " = ৳ " + Kaj.money(s.taka, L.bn),
                            color = C.green, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (sizes.isNotEmpty()) item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    Text(L.t("মোট ", "Total ") + part, color = C.muted, fontSize = 15.sp)
                    Kaj.totals(sizes, L.bn).forEach { Text(it, color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                    if (sizes.any { it.rate > 0 }) Text(L.t("মোট টাকা ", "Total ") + "৳ " + Kaj.money(sizes.sumOf { it.taka }, L.bn),
                        color = C.green, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }

    if (editJob) JobDialog(job, close = { editJob = false }) {}
    if (newPart) PartDialog(null, close = { newPart = false }) { name ->
        KajStore.addPart(job.id, name)
        partIndex = job.parts.size
    }
    if (editPart && part != null) PartDialog(part, close = { editPart = false },
        delete = { KajStore.deletePart(job.id, part); partIndex = 0 }) { name -> KajStore.renamePart(job.id, part, name) }
    size?.let { s -> SizeDialog(s, heard, close = { size = null }) }
}

/** a picture per common part; others get a ruler */
private fun partIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector = when {
    name.contains("সিলিং") || name.contains("ceiling", true) -> Icons.Filled.Roofing
    name.contains("দেওয়াল") || name.contains("দেয়াল") || name.contains("ওয়াল") || name.contains("wall", true) -> Icons.Filled.Wallpaper
    name.contains("গ্রিল") || name.contains("grill", true) -> Icons.Filled.Window
    else -> Icons.Filled.Straighten
}

/** Name a new part, or rename / delete one. */
@Composable
private fun PartDialog(old: String?, close: () -> Unit, delete: () -> Unit = {}, save: (String) -> Unit) {
    var name by remember { mutableStateOf(old ?: "") }
    var sure by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (old == null) L.t("নতুন ভাগ", "New part") else L.t("ভাগের নাম", "Part name")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(30) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(L.t("নাম (যেমন: রং, টাইলস)", "Name (e.g. paint, tiles)")) })
                if (old != null) {
                    if (!sure) TextButton(onClick = { sure = true }) { Text(L.t("এই ভাগ মুছে ফেলুন", "Delete this part"), color = C.red) }
                    else TextButton(onClick = { delete(); close() }) {
                        Text(L.t("নিশ্চিত, এর সব মাপসহ মুছুন", "Sure, delete it with all its sizes"), color = C.red)
                    }
                }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { save(name.trim()); close() }) { Text(L.t("রাখুন", "Save")) } },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** One room's size: room name, square or running feet, length (and width) in feet and inches. */
@Composable
private fun SizeDialog(start: Size, heard: String, close: () -> Unit) {
    fun ft(inches: Double) = if (inches > 0) (inches / 12).toInt().toString() else ""
    fun inch(inches: Double) = if (inches > 0) Kaj.number(inches - (inches / 12).toInt() * 12, false).let { if (it == "0") "" else it } else ""
    var room by remember { mutableStateOf(start.room) }
    var kind by remember { mutableStateOf(start.kind) }
    var lf by remember { mutableStateOf(ft(start.length)) }
    var li by remember { mutableStateOf(inch(start.length)) }
    var wf by remember { mutableStateOf(ft(start.width)) }
    var wi by remember { mutableStateOf(inch(start.width)) }
    var qty by remember { mutableStateOf(if (start.kind == SizeKind.OTHER && start.length > 0) Kaj.number(start.length, false) else "") }
    var unit by remember { mutableStateOf(start.unit) }
    var rate by remember { mutableStateOf(if (start.rate > 0) Kaj.number(start.rate, false) else "") }
    val rateValue = if (rate.isBlank()) 0.0 else Kaj.amount(rate)
    val length = if (kind == SizeKind.OTHER) Kaj.amount(qty) else Kaj.inches(lf, li)
    val width = Kaj.inches(wf, wi)
    val ok = length != null && (kind != SizeKind.AREA || width != null)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(start.part) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (heard.isNotBlank()) Text(L.t("শুনেছি: ", "Heard: ") + "\"$heard\"", color = C.muted, fontSize = 14.sp)
                OutlinedTextField(room, { room = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(L.t("কোথায় / কী (যেমন: মাস্টার বেড)", "Where / what (e.g. master bed)")) })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (k in SizeKind.entries) {
                        val on = kind == k
                        Text(when (k) {
                            SizeKind.AREA -> L.t("স্কয়ার ফিট", "Square ft")
                            SizeKind.RUNNING -> L.t("রানিং ফিট", "Running ft")
                            SizeKind.OTHER -> L.t("অন্য মাপ", "Other")
                        },
                            color = if (on) Color.White else C.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.blue else C.cardHigh)
                                .clickable { kind = k }.padding(horizontal = 14.dp, vertical = 9.dp))
                    }
                }
                if (kind == SizeKind.OTHER) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(qty, { qty = it.take(10) }, singleLine = true, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = qty.isNotBlank() && length == null,
                            label = { Text(L.t("কত", "How much")) })
                        OutlinedTextField(unit, { unit = it.take(15) }, singleLine = true, modifier = Modifier.weight(1f),
                            label = { Text(L.t("একক (টা, কেজি, মিটার...)", "Unit (pcs, kg, m...)")) })
                    }
                } else {
                    FeetInch(L.t("লম্বা", "Length"), lf, { lf = it }, li, { li = it })
                    if (kind == SizeKind.AREA) FeetInch(L.t("চওড়া", "Width"), wf, { wf = it }, wi, { wi = it })
                }
                // taka for one unit: one sq ft, one running ft, one piece...
                val per = when (kind) {
                    SizeKind.AREA -> L.t("স্কয়ার ফিট", "sq ft")
                    SizeKind.RUNNING -> L.t("রানিং ফিট", "running ft")
                    SizeKind.OTHER -> unit.trim().ifBlank { L.t("একক", "unit") }
                }
                OutlinedTextField(rate, { rate = it.take(10) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), isError = rateValue == null,
                    label = { Text(L.t("প্রতি $per কত টাকা (ঐচ্ছিক)", "Taka per $per (optional)")) })
                if (ok && (rateValue ?: 0.0) > 0) Text("= ৳ " + Kaj.money(Kaj.total(kind, length!!, width ?: 0.0) * rateValue!!, L.bn),
                    color = C.green, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (ok) Text("= " + Kaj.totalText(kind, Kaj.total(kind, length!!, width ?: 0.0), L.bn, unit.trim()),
                    color = C.green, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (start.id > 0) TextButton(onClick = { KajStore.deleteSize(start.id); close() }) { Text(L.t("এই মাপ মুছুন", "Delete this size"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = ok && rateValue != null, onClick = {
                KajStore.saveSize(start.copy(room = room.trim(), kind = kind, length = length ?: return@TextButton,
                    width = if (kind == SizeKind.AREA) width ?: return@TextButton else 0.0,
                    unit = if (kind == SizeKind.OTHER) unit.trim() else "", rate = rateValue ?: 0.0))
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

@Composable
private fun FeetInch(label: String, feet: String, setFeet: (String) -> Unit, inch: String, setInch: (String) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = C.text, fontSize = 16.sp, modifier = Modifier.width(56.dp))
        OutlinedTextField(feet, { setFeet(it.take(5)) }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(L.t("ফুট", "ft")) })
        OutlinedTextField(inch, { setInch(it.take(5)) }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), label = { Text(L.t("ইঞ্চি", "in")) })
    }
}
