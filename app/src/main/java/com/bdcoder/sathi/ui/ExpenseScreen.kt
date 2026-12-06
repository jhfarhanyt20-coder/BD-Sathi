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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Excel
import com.bdcoder.sathi.data.Expense
import com.bdcoder.sathi.data.Hazira
import com.bdcoder.sathi.data.KajData
import com.bdcoder.sathi.data.KajStore
import com.bdcoder.sathi.reminder.ExpenseReminder
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

private fun tk(v: Long) = "৳ " + Hazira.format(v, L.bn)

/** The person's own daily expenses, with a daily reminder at their chosen time. */
@Composable
fun ExpenseScreen(data: KajData, back: () -> Unit) {
    val context = LocalContext.current
    val list = data.expensesNewest
    val today = LocalDate.now()
    var edit by remember { mutableStateOf<Expense?>(null) }
    var heard by remember { mutableStateOf("") }

    val listen = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == android.app.Activity.RESULT_OK && !text.isNullOrBlank()) {
            val (what, amount) = Hazira.cost(text)
            heard = text
            edit = Expense(0, LocalDate.now(), what, amount ?: 0)
        }
    }
    fun speak() {
        val intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (L.bn) "bn-BD" else "en-US")
            .putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, L.t("বলুন, যেমন: বাজার পাঁচশো টাকা", "Say e.g.: groceries five hundred taka"))
        runCatching { listen.launch(intent) }.onFailure {
            android.widget.Toast.makeText(context, L.t("এই ফোনে মুখে বলে লেখার সুবিধা নেই। Google অ্যাপ চালু আছে কিনা দেখুন।",
                "This phone has no speech typing. Check that the Google app is on."), android.widget.Toast.LENGTH_LONG).show()
        }
    }
    fun pickTime(start: LocalTime) {
        android.app.TimePickerDialog(context, { _, h, m ->
            KajStore.setExpenseReminder(LocalTime.of(h, m))
            ExpenseReminder.schedule(context)
        }, start.hour, start.minute, false).show()
    }

    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("ব্যয় হিসাব", "Expenses"), onBack = back) {
            IconButton(onClick = { shareExcel(context, "bay", Excel.expenses(list.reversed(), L.bn)) }) {
                Icon(Icons.Filled.TableView, contentDescription = L.t("Excel বের করুন", "Make Excel"), tint = C.green)
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                // the reminder: at the person's own time, every day
                Card(Modifier.fillMaxWidth(), color = C.card) {
                    val time = data.expenseReminder
                    Text(if (time == null) L.t("প্রতিদিন মনে করানো বন্ধ", "Daily reminder off")
                        else L.t("প্রতিদিন ", "Every day at ") + L.time(time) + L.t(" এ মনে করাবে", ""),
                        color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton(if (time == null) L.t("সময় দিন", "Set a time") else L.t("সময় বদলান", "Change time"), C.green) {
                            pickTime(time ?: LocalTime.of(21, 0))
                        }
                        if (time != null) SmallButton(L.t("বন্ধ করুন", "Turn off"), C.cardHigh) {
                            KajStore.setExpenseReminder(null)
                            ExpenseReminder.schedule(context)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    val month = YearMonth.from(today)
                    Row { Text(L.t("আজকের খরচ", "Spent today"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(tk(list.filter { it.date == today }.sumOf { it.amount }), color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
                    Row { Text(L.t("এই মাসের খরচ", "Spent this month"), color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(tk(list.filter { YearMonth.from(it.date) == month }.sumOf { it.amount }), color = C.text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("+ " + L.t("খরচ লিখুন", "Write a cost"), C.blue) { heard = ""; edit = Expense(0, today, "", 0) }
                    SmallButton("🎤 " + L.t("মুখে বলুন", "Say it"), C.green) { speak() }
                }
            }
            if (list.isEmpty()) item {
                Text(L.t("এখনো কোনো খরচ লেখা হয়নি।", "No expenses written yet."), color = C.muted, fontSize = 16.sp, modifier = Modifier.padding(8.dp))
            }
            // one heading per day with its total, then that day's costs
            list.groupBy { it.date }.forEach { (date, costs) ->
                item(key = "d$date") {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, start = 4.dp, end = 4.dp)) {
                        Text(if (date == today) L.t("আজ · ", "Today · ") + HazWords.day(date) else HazWords.day(date), color = C.text, fontSize = 16.sp,
                            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(tk(costs.sumOf { it.amount }), color = C.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
                items(costs, key = { it.id }) { e ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.card).clickable { heard = ""; edit = e }
                        .padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e.what.ifBlank { "–" }, color = C.text, fontSize = 16.sp, modifier = Modifier.weight(1f))
                        Text(Hazira.format(e.amount, L.bn), color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }
    edit?.let { e -> ExpenseDialog(e, heard) { edit = null } }
}

/** One expense: what, how many taka, which day; shows what was heard when it was said. */
@Composable
private fun ExpenseDialog(start: Expense, heard: String, close: () -> Unit) {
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
                    label = { Text(L.t("কী খরচ (যেমন: বাজার, রিকশা ভাড়া)", "What (e.g. groceries, rickshaw)")) })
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
                if (start.id > 0) TextButton(onClick = { KajStore.deleteExpense(start.id); close() }) { Text(L.t("এই খরচ মুছুন", "Delete this cost"), color = C.red) }
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = {
                KajStore.saveExpense(start.copy(what = what.trim(), amount = value ?: return@TextButton, date = date))
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}
