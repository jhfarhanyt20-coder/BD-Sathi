package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.HisabData
import com.bdcoder.sathi.data.HisabStore
import com.bdcoder.sathi.data.Kind
import com.bdcoder.sathi.data.Ledger
import com.bdcoder.sathi.data.Money
import com.bdcoder.sathi.data.Spoken
import java.time.LocalDate

/** Opens the phone's dialer with the number filled in (the person presses call themselves). */
fun dial(context: android.content.Context, phone: String) {
    val digits = phone.filter { it.isDigit() || it == '+' || it in "০১২৩৪৫৬৭৮৯" }
        .map { c -> "০১২৩৪৫৬৭৮৯".indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")
    if (digits.isNotEmpty()) runCatching {
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:$digits")))
    }
}

/** One day being written: attendance, money taken that day, and a note. */
private data class DayDraft(val date: LocalDate, val attendance: Spoken.Attendance?, val taken: Long, val heard: String = "")

/**
 * A mason's or worker's own account: every day P (present) or A (absent), the money taken that
 * day, and what is still owed, counted on by itself. No limit on days; close it when the work ends.
 */
@Composable
fun WorkerScreen(data: HisabData, ledger: Ledger, back: () -> Unit, edit: () -> Unit) {
    val context = LocalContext.current
    val entries = data.entriesOf(ledger.id)
    val t = Money.totals(ledger.book, entries)
    val rows = Money.dayRows(entries)
    val today = LocalDate.now()
    val todayRow = rows.firstOrNull { it.date == today }
    val contractor = data.ledger(ledger.parentId)
    var draft by remember { mutableStateOf<DayDraft?>(null) }
    var closing by remember { mutableStateOf(false) }
    val open = ledger.closedOn == null

    // the phone's own speech typing (free, works with the Google app); Bangla when the app is in Bangla
    val listen = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == android.app.Activity.RESULT_OK && !heard.isNullOrBlank()) {
            val d = Spoken.day(heard, LocalDate.now())
            val before = rows.firstOrNull { it.date == d.date }
            draft = DayDraft(d.date, d.attendance ?: before?.let { attendanceOf(it) }, d.taken ?: before?.taken ?: 0, heard)
        }
    }
    fun speak() {
        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (L.bn) "bn-BD" else "en-US")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, L.t("বলুন, যেমন: আজ হাজির, পাঁচশো টাকা নিলাম", "Say e.g.: present today, took 500"))
        runCatching { listen.launch(intent) }.onFailure {
            android.widget.Toast.makeText(context, L.t("এই ফোনে মুখে বলে লেখার সুবিধা নেই। Google অ্যাপ চালু আছে কিনা দেখুন।",
                "This phone has no speech typing. Check that the Google app is on."), android.widget.Toast.LENGTH_LONG).show()
        }
    }

    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(ledger.name, onBack = back) {
            if (ledger.phone.isNotBlank()) IconButton(onClick = { dial(context, ledger.phone) }) {
                Icon(Icons.Filled.Call, contentDescription = L.t("কল করুন", "Call"), tint = C.green)
            }
            IconButton(onClick = {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, HisabWords.statement(data, ledger))
                runCatching { context.startActivity(android.content.Intent.createChooser(send, L.t("হিসাব পাঠান", "Send the account"))) }
            }) { Icon(Icons.Filled.Share, contentDescription = L.t("হিসাব পাঠান", "Send the account"), tint = C.muted) }
            IconButton(onClick = edit) { Icon(Icons.Filled.Edit, contentDescription = L.t("বদলান", "Edit"), tint = C.muted) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    listOfNotNull(
                        contractor?.let { L.t("ঠিকাদার: ", "Contractor: ") + it.name },
                        ledger.phone.takeIf { it.isNotBlank() }?.let { L.t("মোবাইল: ", "Mobile: ") + L.digits(it) },
                        L.t("দিনের হাজিরা: ", "Wage a day: ") + Money.taka(ledger.rate, L.bn),
                    ).forEach { Text(it, color = C.muted, fontSize = 15.sp) }
                    WorkerTotals(entries)
                    Text(HisabWords.balance(ledger.book, t.balance), color = moneyColor(HisabWords.good(ledger.book, t.balance)),
                        fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (!open) item {
                Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                    Text(L.t("হিসাব ক্লোজ হয়েছে ", "Account closed on ") + HisabWords.date(ledger.closedOn!!), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    SmallButton(L.t("আবার খুলুন", "Open again"), C.cardHigh) { HisabStore.reopen(ledger.id) }
                }
            }
            if (open) item {
                // today, in two big buttons and the money taken
                Card(Modifier.fillMaxWidth()) {
                    Text(L.t("আজ ", "Today ") + HisabWords.date(today) + ": " + when {
                        todayRow == null -> L.t("এখনো দেওয়া হয়নি", "not marked yet")
                        todayRow.absent -> L.t("অনুপস্থিত (A)", "absent (A)")
                        todayRow.days == 0.5 -> L.t("আধা দিন", "half day")
                        todayRow.days > 0 -> L.t("হাজির (P)", "present (P)")
                        else -> L.t("শুধু টাকা নেওয়া", "money only")
                    }, color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigChoice(L.t("P\nহাজির", "P\nPresent"), C.green, Modifier.weight(1f)) {
                            HisabStore.setDay(ledger, today, 1.0, false, todayRow?.taken ?: 0)
                        }
                        BigChoice(L.t("A\nআসেনি", "A\nAbsent"), C.red, Modifier.weight(1f)) {
                            HisabStore.setDay(ledger, today, 0.0, true, todayRow?.taken ?: 0)
                        }
                        BigChoice(L.t("৳\nটাকা নিল", "৳\nTook money"), C.blue, Modifier.weight(1f)) {
                            draft = DayDraft(today, todayRow?.let { attendanceOf(it) }, todayRow?.taken ?: 0)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SmallButton("🎤 " + L.t("মুখে বলুন", "Say it"), C.green) { speak() }
                        TextButton(onClick = { draft = DayDraft(today.minusDays(1), null, 0) }) {
                            Text(L.t("অন্য দিন লিখুন", "Write another day"), color = C.muted, fontSize = 15.sp)
                        }
                    }
                }
            }
            if (rows.isNotEmpty()) item {
                // the table head
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                    listOf(L.t("তারিখ", "Date") to 1.4f, "P/A" to 0.7f, L.t("হাজিরা", "Wage") to 1f, L.t("নিল", "Took") to 1f, L.t("পাওনা", "Owed") to 1.1f)
                        .forEach { (h, w) -> Text(h, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(w)) }
                }
            }
            items(rows, key = { it.date.toString() }) { r ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.card)
                    .clickable(enabled = open) { draft = DayDraft(r.date, attendanceOf(r), r.taken) }
                    .padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(L.digits("${r.date.dayOfMonth}") + " " + r.date.month.getDisplayName(java.time.format.TextStyle.SHORT,
                        if (L.bn) java.util.Locale.forLanguageTag("bn") else java.util.Locale.ENGLISH),
                        color = C.text, fontSize = 15.sp, modifier = Modifier.weight(1.4f))
                    val (mark, color) = when {
                        r.absent -> "A" to C.red
                        r.days == 0.5 -> "½" to C.amber
                        r.days > 0 -> "P" to C.green
                        else -> "–" to C.muted
                    }
                    Text(mark, color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.7f))
                    Text(if (r.wage > 0) Money.format(r.wage, L.bn) else "–", color = C.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(if (r.taken > 0) Money.format(r.taken, L.bn) else "–", color = C.blue, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(Money.format(r.owedAfter, L.bn), color = if (r.owedAfter < 0) C.red else C.text, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.1f))
                }
            }
            if (rows.isEmpty()) item {
                Text(L.t("প্রতিদিন P বা A চাপুন। যেদিন টাকা নেয় \"টাকা নিল\" চাপুন। নিচে দিনের তালিকা আর পাওনা নিজে থেকে আসবে।",
                    "Tap P or A every day, and \"Took money\" when money is taken. The day list and what is owed appear below."),
                    color = C.muted, fontSize = 15.sp)
            }
            if (open && rows.isNotEmpty()) item {
                TextButton(onClick = { closing = true }) {
                    Text(L.t("✓ হিসাব ক্লোজ করুন (কাজ শেষ)", "✓ Close the account (work finished)"), color = C.green, fontSize = 17.sp)
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }

    draft?.let { d -> DayDialog(ledger, d, close = { draft = null }) }
    if (closing) {
        AlertDialog(onDismissRequest = { closing = false },
            title = { Text(L.t("হিসাব ক্লোজ: ", "Close: ") + ledger.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    WorkerTotals(entries)
                    Text(HisabWords.balance(ledger.book, t.balance), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text(L.t("সব দিনের তালিকা থেকে যাবে। পরে চাইলে আবার খোলা যাবে।", "The day list stays. You can open it again later."), color = C.muted)
                }
            },
            confirmButton = { TextButton(onClick = { HisabStore.close(ledger.id, LocalDate.now()); closing = false }) { Text(L.t("ক্লোজ করুন", "Close it")) } },
            dismissButton = { TextButton(onClick = { closing = false }) { Text(L.t("না", "No")) } })
    }
}

private fun attendanceOf(r: Money.DayRow): Spoken.Attendance? = when {
    r.absent -> Spoken.Attendance.ABSENT
    r.days == 0.5 -> Spoken.Attendance.HALF
    r.days > 0 -> Spoken.Attendance.PRESENT
    else -> null
}

/** Days worked, days absent, wages, money taken: the whole account in a few lines. */
@Composable
fun WorkerTotals(entries: List<com.bdcoder.sathi.data.Entry>) {
    val t = Money.totals(com.bdcoder.sathi.data.Book.HAJIRA, entries)
    Row { Text(L.t("কাজের দিন", "Days worked"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(Money.daysText(Money.daysWorked(entries), L.bn) + L.t(" দিন", " days"), color = C.text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    Row { Text(L.t("অনুপস্থিত", "Absent"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(L.digits(Money.daysAbsent(entries).toString()) + L.t(" দিন", " days"), color = C.red, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    Row { Text(L.t("মোট হাজিরা", "Wages in all"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(Money.taka(t.billSum, L.bn), color = C.text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    Row { Text(L.t("মোট টাকা নিল", "Money taken"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(Money.taka(t.outSum - t.inSum, L.bn), color = C.blue, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun BigChoice(text: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 22.sp,
        modifier = modifier.fillMaxHeight().clip(RoundedCornerShape(14.dp)).background(color).clickable(onClick = onClick)
            .padding(vertical = 14.dp))
}

/** Write or change one day: P / half / A, and the money taken that day. Also shows what was heard. */
@Composable
private fun DayDialog(ledger: Ledger, start: DayDraft, close: () -> Unit) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(start.date) }
    var att by remember { mutableStateOf(start.attendance) }
    var taken by remember { mutableStateOf(if (start.taken > 0) Money.format(start.taken, false).replace(",", "") else "") }
    val takenValue = if (taken.isBlank()) 0L else Money.parse(taken)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(ledger.name + " · " + HisabWords.date(date)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (start.heard.isNotBlank()) {
                    Text(L.t("শুনেছি: ", "Heard: ") + "\"${start.heard}\"", color = C.muted, fontSize = 14.sp)
                    Text(L.t("ঠিক আছে কিনা দেখে \"রাখুন\" চাপুন।", "Check it, then tap Save."), color = C.muted, fontSize = 14.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((a, label, color) in listOf(Triple(Spoken.Attendance.PRESENT, L.t("P হাজির", "P present"), C.green),
                        Triple(Spoken.Attendance.HALF, L.t("½ আধা", "½ half"), C.amber),
                        Triple(Spoken.Attendance.ABSENT, L.t("A আসেনি", "A absent"), C.red))) {
                        val on = att == a
                        Text(label, color = if (on) Color.White else C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) color else C.cardHigh)
                                .clickable { att = if (on) null else a }.padding(horizontal = 12.dp, vertical = 9.dp))
                    }
                }
                OutlinedTextField(taken, { taken = it.take(12) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = takenValue == null,
                    label = { Text(L.t("সেদিন কত টাকা নিল (না নিলে খালি)", "Money taken that day (empty if none)")) })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(L.t("তারিখ বদলান", "Change date"), color = C.blue, fontSize = 15.sp, modifier = Modifier.clickable {
                        android.app.DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }.padding(vertical = 6.dp))
                    Spacer(Modifier.width(8.dp))
                    if (att != null && ledger.rate > 0) Text(L.t("হাজিরা ", "Wage ") + Money.taka(
                        if (att == Spoken.Attendance.ABSENT) 0 else Money.wage(ledger.rate, if (att == Spoken.Attendance.HALF) 0.5 else 1.0), L.bn),
                        color = C.muted, fontSize = 15.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = takenValue != null, onClick = {
                val days = when (att) { Spoken.Attendance.PRESENT -> 1.0; Spoken.Attendance.HALF -> 0.5; else -> 0.0 }
                HisabStore.setDay(ledger, date, days, att == Spoken.Attendance.ABSENT, takenValue ?: 0)
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}
