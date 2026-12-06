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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Call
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
import com.bdcoder.sathi.data.Excel
import com.bdcoder.sathi.data.Hazira
import com.bdcoder.sathi.data.KajData
import com.bdcoder.sathi.data.KajStore
import com.bdcoder.sathi.data.Mistri
import com.bdcoder.sathi.data.MistriDay
import java.time.LocalDate
import kotlinx.coroutines.flow.first

private fun tk(v: Long) = "৳ " + Hazira.format(v, L.bn)

/** Makes the Excel file and opens the share list; a short message if it fails. */
fun shareExcel(context: android.content.Context, name: String, sheet: Excel.Sheet) {
    runCatching { Excel.share(context, Excel.file(context, name, listOf(sheet))) }.onFailure {
        android.widget.Toast.makeText(context, L.t("Excel ফাইল বানানো গেল না", "Could not make the Excel file"), android.widget.Toast.LENGTH_LONG).show()
    }
}

/** The masons in the contractor's second tab. */
@Composable
fun MistriList(data: KajData, open: (Long) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { HaziraReminderCard(data.haziraReminder) }
        if (data.mistris.isEmpty()) item {
            Text(L.t("এখনো কোনো মিস্ত্রি নেই। নিচের বাটন দিয়ে মিস্ত্রি যোগ করুন।", "No mason yet. Add one with the button below."),
                color = C.muted, fontSize = 17.sp)
        }
        items(data.mistris.sortedWith(compareBy<Mistri> { it.closedOn != null }.thenByDescending { it.createdAt }), key = { it.id }) { m ->
            val sum = Hazira.sum(m, data.daysOf(m.id))
            Card(Modifier.fillMaxWidth(), color = if (m.closedOn != null) C.cardHigh else C.card, onClick = { open(m.id) }) {
                Text(m.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(m.phone.takeIf { it.isNotBlank() }?.let { L.digits(it) }, L.t("হাজিরা ", "Wage ") + tk(m.rateOn(LocalDate.now())))
                    .joinToString(" · "), color = C.muted, fontSize = 14.sp)
                Text(L.t("পাওনা ", "Owed ") + tk(sum.owed) + (m.closedOn?.let { L.t(" · ক্লোজ ", " · closed ") + HazWords.date(it) } ?: ""),
                    color = if (sum.owed < 0) C.red else C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

object HazWords {
    /** 03/12/2026, in Bangla digits when the app is in Bangla */
    fun day(d: LocalDate, bn: Boolean = L.bn) = L.digits("%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year), bn)

    fun date(d: LocalDate, bn: Boolean = L.bn) = L.digits("${d.dayOfMonth}", bn) + " " +
        d.month.getDisplayName(java.time.format.TextStyle.SHORT, if (bn) java.util.Locale.forLanguageTag("bn") else java.util.Locale.ENGLISH) +
        " " + L.digits("${d.year}", bn)
}

/** Add or change a mason: name, number, wage for a day. Delete from here too. */
@Composable
fun MistriDialog(m: Mistri?, close: () -> Unit, created: (Long) -> Unit) {
    var name by remember { mutableStateOf(m?.name ?: "") }
    var phone by remember { mutableStateOf(m?.phone ?: "") }
    var rate by remember { mutableStateOf(m?.rate?.toString() ?: "") }
    var sure by remember { mutableStateOf(false) }
    val rateValue = Hazira.taka(rate)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (m == null) L.t("নতুন মিস্ত্রি", "New mason") else L.t("মিস্ত্রি বদলান", "Edit mason")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(L.t("মিস্ত্রির নাম", "Mason's name")) })
                OutlinedTextField(phone, { phone = it.take(20) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), label = { Text(L.t("মোবাইল নম্বর", "Mobile number")) })
                OutlinedTextField(rate, { rate = it.take(8) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = rate.isNotBlank() && rateValue == null,
                    label = { Text(L.t("দিনের হাজিরা কত টাকা", "Wage for one day (Tk)")) })
                if (m != null) {
                    if (!sure) TextButton(onClick = { sure = true }) { Text(L.t("এই মিস্ত্রি মুছে ফেলুন", "Delete this mason"), color = C.red) }
                    else TextButton(onClick = { KajStore.deleteMistri(m.id); close() }) {
                        Text(L.t("নিশ্চিত, সব দিনের হিসাবসহ মুছুন", "Sure, delete with all days"), color = C.red)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && rateValue != null, onClick = {
                val id = KajStore.saveMistri((m ?: Mistri(0, "", rate = 1)).copy(name = name.trim(), phone = phone.trim(), rate = rateValue ?: return@TextButton))
                close()
                if (m == null) created(id)
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** One mason: details small at the top left, then the sheet: date, P/A, wage, taka given, owed. */
@Composable
fun MistriScreen(data: KajData, mistriId: Long, back: () -> Unit) {
    val m = data.mistri(mistriId) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { back() }; return }
    val context = LocalContext.current
    val days = data.daysOf(m.id)
    val rows = Hazira.rows(m, days)
    val sheet = Hazira.sheet(m, days, LocalDate.now())
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // open at the newest days, like scrolling to the bottom of a sheet
    androidx.compose.runtime.LaunchedEffect(m.id) {
        val count = androidx.compose.runtime.snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
        listState.scrollToItem(count - 1)
    }
    val sum = Hazira.sum(m, days)
    var edit by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var rateDay by remember { mutableStateOf<LocalDate?>(null) }
    var showSum by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val open = m.closedOn == null

    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("মিস্ত্রির হিসাব", "Mason's account"), onBack = back) {
            if (m.phone.isNotBlank()) IconButton(onClick = { dial(context, m.phone) }) {
                Icon(Icons.Filled.Call, contentDescription = L.t("কল করুন", "Call"), tint = C.green)
            }
            IconButton(onClick = { shareExcel(context, m.name, Excel.mistri(m, days, L.bn)) }) {
                Icon(Icons.Filled.TableView, contentDescription = L.t("Excel বের করুন", "Make Excel"), tint = C.green)
            }
            IconButton(onClick = { edit = true }) { Icon(Icons.Filled.Edit, contentDescription = L.t("বদলান", "Edit"), tint = C.muted) }
        }
        // the mason's details, small, top left
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Text(m.name, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            listOfNotNull(m.phone.takeIf { it.isNotBlank() }?.let { L.digits(it) },
                L.t("দিনের হাজিরা ", "Wage a day ") + tk(m.rateOn(LocalDate.now())) +
                    if (m.rateFrom.isNotEmpty()) L.t(" (শুরুতে ", " (at first ") + tk(m.rate) + ")" else "")
                .forEach { Text(it, color = C.muted, fontSize = 14.sp) }
        }
        LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(16.dp)) {
            item {
                // folded to one line so the sheet starts high up; a tap opens the whole account
                Card(Modifier.fillMaxWidth(), color = C.cardHigh, onClick = { showSum = !showSum }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(L.t("বাকি পাওনা ", "Still owed ") + tk(sum.owed), color = if (sum.owed < 0) C.red else C.green,
                            fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(L.t("${L.digits(sum.present.toString())} দিন কাজ", "${sum.present} days") + if (showSum) "  ▴" else "  ▾",
                            color = C.muted, fontSize = 15.sp)
                    }
                    if (showSum) {
                        Line(L.t("কাজের দিন (P)", "Days present (P)"), L.digits(sum.present.toString()))
                        Line(L.t("অনুপস্থিত (A)", "Days absent (A)"), L.digits(sum.absent.toString()), C.red)
                        Line(L.t("মোট হাজিরা", "Wages in all"), tk(sum.wages))
                        Line(L.t("মোট দিল", "Given in all"), tk(sum.given), C.blue)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (!open) item {
                Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                    Text(L.t("হিসাব ক্লোজ হয়েছে ", "Closed on ") + HazWords.date(m.closedOn!!), color = C.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton(L.t("Excel বের করুন", "Make Excel"), C.green) { shareExcel(context, m.name, Excel.mistri(m, days, L.bn)) }
                        SmallButton(L.t("আবার খুলুন", "Open again"), C.cardHigh) { KajStore.closeMistri(m.id, null) }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            if (open) item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L.t("শুরু: ", "Starts: ") + HazWords.date(m.start), color = C.muted, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        android.app.DatePickerDialog(context, { _, y, mo, d -> KajStore.saveMistri(m.copy(startDate = LocalDate.of(y, mo + 1, d))) },
                            m.start.year, m.start.monthValue - 1, m.start.dayOfMonth).show()
                    }) { Text(L.t("শুরুর তারিখ বদলান", "Change the first day"), color = C.blue, fontSize = 15.sp) }
                }
                Text(L.t("ছকে সরাসরি লিখুন: P/A ঘরে চাপলে বদলায় (ফাঁকা → P → A), \"দিল\" ঘরে টাকা লিখুন। হাজিরা বাড়লে যেদিন থেকে বেড়েছে সেই দিনের \"হাজিরা\" ঘরে চাপুন।",
                    "Write straight in the sheet: tap P/A to change it (blank → P → A), type the taka in \"Given\". When the wage goes up, tap the \"Wage\" cell of the day it starts."),
                    color = C.muted, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
            }
            // the sheet: one line per date, blank days too
            item { SheetHead() }
            itemsIndexed(sheet, key = { _, it -> it.date.toString() }) { i, line -> SheetLine(m, line, i + 1, open) { rateDay = line.date } }
            item { SheetTotal(sum) }
            if (open && rows.isNotEmpty()) item {
                TextButton(onClick = { closing = true }) {
                    Text(L.t("✓ হিসাব ক্লোজ করুন (কাজ শেষ)", "✓ Close the account (work finished)"), color = C.green, fontSize = 17.sp)
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }

    if (edit) MistriDialog(m, close = { edit = false }) {}
    rateDay?.let { d -> RateDialog(m, d) { rateDay = null } }
    if (closing) {
        AlertDialog(onDismissRequest = { closing = false },
            title = { Text(L.t("হিসাব ক্লোজ: ", "Close: ") + m.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Line(L.t("কাজের দিন (P)", "Days present (P)"), L.digits(sum.present.toString()))
                    Line(L.t("অনুপস্থিত (A)", "Days absent (A)"), L.digits(sum.absent.toString()))
                    Line(L.t("মোট হাজিরা", "Wages in all"), tk(sum.wages))
                    Line(L.t("মোট দিল", "Given in all"), tk(sum.given))
                    Line(L.t("বাকি পাওনা", "Still owed"), tk(sum.owed), big = true)
                    Text(L.t("ক্লোজ করলে পুরো হিসাবের Excel ফাইল বের হবে।", "Closing makes the Excel file of the whole account."), color = C.muted)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    KajStore.closeMistri(m.id, LocalDate.now())
                    closing = false
                    shareExcel(context, m.name, Excel.mistri(m.copy(closedOn = LocalDate.now()), days, L.bn))
                }) { Text(L.t("ক্লোজ করে Excel বের করুন", "Close and make Excel")) }
            },
            dismissButton = { TextButton(onClick = { closing = false }) { Text(L.t("না", "No")) } })
    }
}

@Composable
private fun Line(label: String, value: String, color: Color = C.text, big: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.muted, fontSize = if (big) 17.sp else 15.sp, modifier = Modifier.weight(1f))
        Text(value, color = color, fontSize = if (big) 20.sp else 16.sp, fontWeight = FontWeight.Bold)
    }
}

// the sheet's columns (Excel-like): row number, date, P/A, wage, taka given, owed
private val W_NO = 0.5f
private val W_DATE = 1.75f
private val W_PA = 0.6f
private val W_WAGE = 0.95f
private val W_GIVEN = 1.05f
private val W_OWED = 1.05f

/** One cell of the grid: its share of the width, full row height, a thin line round it. */
private fun androidx.compose.foundation.layout.RowScope.cell(w: Float, bg: Color) =
    Modifier.weight(w).fillMaxHeight().background(bg).border(0.5.dp, C.line)

@Composable
private fun CellText(text: String, modifier: Modifier, color: Color = C.text, bold: Boolean = false, end: Boolean = false, size: Int = 15) {
    androidx.compose.foundation.layout.Box(modifier.padding(horizontal = 6.dp, vertical = 9.dp),
        contentAlignment = if (end) Alignment.CenterEnd else Alignment.Center) {
        Text(text, color = color, fontSize = size.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
    }
}

/** The grid's heading row, shaded like a spreadsheet's. */
@Composable
private fun SheetHead() {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        listOf("#" to W_NO, L.t("তারিখ", "Date") to W_DATE, "P/A" to W_PA, L.t("হাজিরা", "Wage") to W_WAGE,
            L.t("দিল", "Given") to W_GIVEN, L.t("পাওনা", "Owed") to W_OWED)
            .forEach { (h, w) -> CellText(h, cell(w, C.cardHigh), bold = true, size = 14) }
    }
}

/** The totals row under the grid: days present, wages, taka given, still owed. */
@Composable
private fun SheetTotal(sum: Hazira.Sum) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        CellText("", cell(W_NO, C.cardHigh))
        CellText(L.t("মোট", "Total"), cell(W_DATE, C.cardHigh), bold = true)
        CellText(L.digits(sum.present.toString()) + "P", cell(W_PA, C.cardHigh), color = C.green, bold = true, size = 14)
        CellText(Hazira.format(sum.wages, L.bn), cell(W_WAGE, C.cardHigh), bold = true, end = true)
        CellText(Hazira.format(sum.given, L.bn), cell(W_GIVEN, C.cardHigh), color = C.blue, bold = true, end = true)
        CellText(Hazira.format(sum.owed, L.bn), cell(W_OWED, C.cardHigh), color = if (sum.owed < 0) C.red else C.green, bold = true, end = true)
    }
}

/** One editable line of the mason's sheet: number, date, P/A (tap to change), wage, taka given (typed in place), owed. */
@Composable
private fun SheetLine(m: Mistri, line: Hazira.Line, no: Int, open: Boolean, changeRate: () -> Unit) {
    var given by remember(line.date, line.day?.given) { mutableStateOf(line.day?.given?.takeIf { it > 0 }?.toString() ?: "") }
    var focused by remember { mutableStateOf(false) }
    val today = line.date == LocalDate.now()
    val bg = if (today) C.greenSoft else C.card
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        CellText(L.digits(no.toString()), cell(W_NO, C.cardHigh), color = C.muted, size = 13)
        // day, month and year: wages are often paid long after the work
        CellText(HazWords.day(line.date), cell(W_DATE, bg), color = if (line.day == null) C.muted else C.text, bold = today, size = 14)
        val (mark, color) = when (line.day?.present) { true -> "P" to C.green; false -> "A" to C.red; null -> "" to C.muted }
        CellText(mark, cell(W_PA, bg).clickable(enabled = open) {
            val next = when (line.day?.present) { null -> true; true -> false; false -> null }
            KajStore.setCell(m.id, line.date, next, Hazira.taka(given) ?: 0)
        }, color = color, bold = true, size = 18)
        // the wage follows the mason's wage for that day; a tap here changes it from this day on
        val raised = line.date in m.rateFrom
        CellText((if (raised) "↑" else "") + if (line.wage > 0) Hazira.format(line.wage, L.bn) else "",
            cell(W_WAGE, bg).clickable(enabled = open, onClick = changeRate), color = if (raised) C.green else C.text, bold = raised, end = true)
        androidx.compose.foundation.layout.Box(cell(W_GIVEN, bg)
            // the cell being typed in gets a green frame, like the active cell of a spreadsheet
            .then(if (focused) Modifier.border(2.dp, C.green) else Modifier)
            .padding(horizontal = 6.dp, vertical = 9.dp), contentAlignment = Alignment.CenterEnd) {
            androidx.compose.foundation.text.BasicTextField(given, { v ->
                val t = v.filter { it.isDigit() || it in "০১২৩৪৫৬৭৮৯" }.take(7)
                given = t
                Hazira.taka(t)?.let { KajStore.setCell(m.id, line.date, line.day?.present, it) }
            }, enabled = open, singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(color = C.blue, fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.End),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(C.blue),
                // shown in Bangla digits like the rest of the sheet (one digit stays one digit, so the cursor is right)
                visualTransformation = { t -> androidx.compose.ui.text.input.TransformedText(
                    androidx.compose.ui.text.AnnotatedString(L.digits(t.text)), androidx.compose.ui.text.input.OffsetMapping.Identity) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused })
        }
        CellText(Hazira.format(line.owedAfter, L.bn), cell(W_OWED, bg), color = if (line.owedAfter < 0) C.red else C.text,
            bold = true, end = true)
    }
}

/** The wage from one day on: that day and every later one use it, earlier days keep theirs. */
@Composable
private fun RateDialog(m: Mistri, from: LocalDate, close: () -> Unit) {
    var rate by remember { mutableStateOf(m.rateOn(from).toString()) }
    val value = Hazira.taka(rate)?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(HazWords.day(from) + L.t(" থেকে দিনের হাজিরা", ": wage from this day")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(rate, { rate = it.take(7) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = value == null,
                    label = { Text(L.t("দিনের হাজিরা কত টাকা", "Wage for one day (Tk)")) })
                Text(L.t("এই দিন আর এর পরের সব দিন এই হাজিরায় হিসাব হবে। আগের দিনগুলো আগের হাজিরাতেই থাকবে।",
                    "This day and every later day use this wage. Earlier days keep the old one."), color = C.muted, fontSize = 14.sp)
                if (from in m.rateFrom) TextButton(onClick = {
                    KajStore.setRateFrom(m.id, from, m.copy(rateFrom = m.rateFrom - from).rateOn(from)); close()
                }) { Text(L.t("এই দিনের বদল মুছুন (আগের হাজিরায় ফেরত)", "Undo this change (back to the earlier wage)"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = { KajStore.setRateFrom(m.id, from, value ?: return@TextButton); close() }) {
                Text(L.t("রাখুন", "Save"))
            }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** The daily "write today's hazira" reminder: off, or at the contractor's own time. */
@Composable
private fun HaziraReminderCard(time: java.time.LocalTime?) {
    val context = LocalContext.current
    fun pick(start: java.time.LocalTime) {
        android.app.TimePickerDialog(context, { _, h, min ->
            KajStore.setHaziraReminder(java.time.LocalTime.of(h, min))
            com.bdcoder.sathi.reminder.ExpenseReminder.schedule(context)
        }, start.hour, start.minute, false).show()
    }
    Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Alarm, contentDescription = null, tint = if (time == null) C.muted else C.green)
            Text("  " + if (time == null) L.t("হাজিরা উঠানোর কথা মনে করানো বন্ধ", "Wage reminder off")
                else L.t("প্রতিদিন ", "Every day at ") + L.time(time) + L.t(" এ হাজিরা উঠানোর কথা মনে করাবে", ": reminder to write wages"),
                color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallButton(if (time == null) L.t("সময় দিন", "Set a time") else L.t("সময় বদলান", "Change time"), C.green) {
                pick(time ?: java.time.LocalTime.of(18, 0))
            }
            if (time != null) SmallButton(L.t("বন্ধ করুন", "Turn off"), C.cardHigh) {
                KajStore.setHaziraReminder(null)
                com.bdcoder.sathi.reminder.ExpenseReminder.schedule(context)
            }
        }
    }
}
