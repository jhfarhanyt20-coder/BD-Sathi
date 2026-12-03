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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
        if (data.mistris.isEmpty()) item {
            Text(L.t("এখনো কোনো মিস্ত্রি নেই। নিচের বাটন দিয়ে মিস্ত্রি যোগ করুন।", "No mason yet. Add one with the button below."),
                color = C.muted, fontSize = 17.sp)
        }
        items(data.mistris.sortedWith(compareBy<Mistri> { it.closedOn != null }.thenByDescending { it.createdAt }), key = { it.id }) { m ->
            val sum = Hazira.sum(m, data.daysOf(m.id))
            Card(Modifier.fillMaxWidth(), color = if (m.closedOn != null) C.cardHigh else C.card, onClick = { open(m.id) }) {
                Text(m.name, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(listOfNotNull(m.phone.takeIf { it.isNotBlank() }?.let { L.digits(it) }, L.t("হাজিরা ", "Wage ") + tk(m.rate))
                    .joinToString(" · "), color = C.muted, fontSize = 14.sp)
                Text(L.t("পাওনা ", "Owed ") + tk(sum.owed) + (m.closedOn?.let { L.t(" · ক্লোজ ", " · closed ") + HazWords.date(it) } ?: ""),
                    color = if (sum.owed < 0) C.red else C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        item { Spacer(Modifier.height(80.dp)) }
    }
}

object HazWords {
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
    val sum = Hazira.sum(m, days)
    var edit by remember { mutableStateOf(false) }
    var day by remember { mutableStateOf<MistriDay?>(null) }
    var closing by remember { mutableStateOf(false) }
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
            listOfNotNull(m.phone.takeIf { it.isNotBlank() }?.let { L.digits(it) }, L.t("দিনের হাজিরা ", "Wage a day ") + tk(m.rate))
                .forEach { Text(it, color = C.muted, fontSize = 14.sp) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    Line(L.t("কাজের দিন (P)", "Days present (P)"), L.digits(sum.present.toString()))
                    Line(L.t("অনুপস্থিত (A)", "Days absent (A)"), L.digits(sum.absent.toString()), C.red)
                    Line(L.t("মোট হাজিরা", "Wages in all"), tk(sum.wages))
                    Line(L.t("মোট দিল", "Given in all"), tk(sum.given), C.blue)
                    Line(L.t("বাকি পাওনা", "Still owed"), tk(sum.owed), if (sum.owed < 0) C.red else C.green, big = true)
                }
            }
            if (!open) item {
                Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                    Text(L.t("হিসাব ক্লোজ হয়েছে ", "Closed on ") + HazWords.date(m.closedOn!!), color = C.text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton(L.t("Excel বের করুন", "Make Excel"), C.green) { shareExcel(context, m.name, Excel.mistri(m, days, L.bn)) }
                        SmallButton(L.t("আবার খুলুন", "Open again"), C.cardHigh) { KajStore.closeMistri(m.id, null) }
                    }
                }
            }
            if (open) item {
                SmallButton("+ " + L.t("দিন লিখুন", "Write a day"), C.blue) {
                    day = MistriDay(0, m.id, LocalDate.now(), true)
                }
            }
            // the sheet
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                    listOf(L.t("তারিখ", "Date") to 1.5f, "P/A" to 0.6f, L.t("হাজিরা", "Wage") to 1f, L.t("দিল", "Given") to 1f, L.t("পাওনা", "Owed") to 1.1f)
                        .forEach { (h, w) -> Text(h, color = C.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(w)) }
                }
            }
            if (rows.isEmpty()) item {
                Text(L.t("এখনো কোনো দিন লেখা হয়নি।", "No days written yet."), color = C.muted, fontSize = 16.sp, modifier = Modifier.padding(8.dp))
            }
            items(rows.reversed(), key = { it.day.id }) { r ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.card)
                    .clickable(enabled = open) { day = r.day }.padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(HazWords.date(r.day.date).substringBeforeLast(" "), color = C.text, fontSize = 15.sp, modifier = Modifier.weight(1.5f))
                    Text(if (r.day.present) "P" else "A", color = if (r.day.present) C.green else C.red, fontSize = 18.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.6f))
                    Text(if (r.wage > 0) Hazira.format(r.wage, L.bn) else "–", color = C.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(if (r.day.given > 0) Hazira.format(r.day.given, L.bn) else "–", color = C.blue, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Text(Hazira.format(r.owedAfter, L.bn), color = if (r.owedAfter < 0) C.red else C.text, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.1f))
                }
            }
            if (open && rows.isNotEmpty()) item {
                TextButton(onClick = { closing = true }) {
                    Text(L.t("✓ হিসাব ক্লোজ করুন (কাজ শেষ)", "✓ Close the account (work finished)"), color = C.green, fontSize = 17.sp)
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }

    if (edit) MistriDialog(m, close = { edit = false }) {}
    day?.let { d -> DayDialog(m, d, isNew = d.id == 0L, close = { day = null }) }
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

/** One day: date, P or A, taka given. */
@Composable
private fun DayDialog(m: Mistri, start: MistriDay, isNew: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    var date by remember { mutableStateOf(start.date) }
    var present by remember { mutableStateOf(start.present) }
    var given by remember { mutableStateOf(if (start.given > 0) start.given.toString() else "") }
    val givenValue = Hazira.taka(given)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(m.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(L.t("তারিখ: ", "Date: ") + HazWords.date(date), color = C.text, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        android.app.DatePickerDialog(context, { _, y, mo, d -> date = LocalDate.of(y, mo + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }) { Text(L.t("বদলান", "Change"), color = C.blue) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((p, label, color) in listOf(Triple(true, L.t("P  হাজির", "P  present"), C.green), Triple(false, L.t("A  অনুপস্থিত", "A  absent"), C.red))) {
                        val on = present == p
                        Text(label, color = if (on) Color.White else C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) color else C.cardHigh)
                                .clickable { present = p }.padding(vertical = 14.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                OutlinedTextField(given, { given = it.take(8) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), isError = givenValue == null,
                    label = { Text(L.t("কত টাকা দিল (না দিলে খালি)", "Taka given (empty if none)")) })
                if (!isNew) TextButton(onClick = { KajStore.deleteDay(start.id); close() }) { Text(L.t("এই দিন মুছুন", "Delete this day"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = givenValue != null, onClick = {
                KajStore.saveDay(start.copy(date = date, present = present, given = givenValue ?: 0))
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}
