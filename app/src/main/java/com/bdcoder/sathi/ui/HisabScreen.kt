package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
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
import com.bdcoder.sathi.data.Book
import com.bdcoder.sathi.data.Entry
import com.bdcoder.sathi.data.HisabData
import com.bdcoder.sathi.data.HisabStore
import com.bdcoder.sathi.data.Kind
import com.bdcoder.sathi.data.Ledger
import com.bdcoder.sathi.data.Money
import java.time.LocalDate
import java.time.YearMonth

/** Words of the accounts part, per book (Bangla or English). No Compose, so tests can use it. */
object HisabWords {
    fun book(b: Book, bn: Boolean = L.bn): String = when (b) {
        Book.CONTRACTOR -> if (bn) "ঠিকাদার" else "Contractors"
        Book.HAJIRA -> if (bn) "হাজিরা" else "Daily wages"
        Book.PERSONAL -> if (bn) "আয়-ব্যয়" else "Income & spending"
        Book.DUES -> if (bn) "দেনা-পাওনা" else "Owed & owing"
        Book.SHOPPING -> if (bn) "বাজার খরচ" else "Shopping"
        Book.SAVINGS -> if (bn) "সঞ্চয়-সমিতি" else "Savings"
    }

    /** a picture per book, for people who do not read well */
    fun icon(b: Book): androidx.compose.ui.graphics.vector.ImageVector = when (b) {
        Book.CONTRACTOR -> Icons.Filled.Engineering
        Book.HAJIRA -> Icons.Filled.Construction
        Book.PERSONAL -> Icons.Filled.Payments
        Book.DUES -> Icons.Filled.Handshake
        Book.SHOPPING -> Icons.Filled.ShoppingCart
        Book.SAVINGS -> Icons.Filled.Savings
    }

    /** one short line for the book's tile: its main number */
    fun summary(data: HisabData, b: Book, bn: Boolean = L.bn, today: LocalDate = LocalDate.now()): String {
        val ledgers = data.ledgers.filter { it.book == b }
        if (ledgers.isEmpty()) return if (bn) "এখনো খাতা নেই" else "No ledger yet"
        val all = ledgers.map { Money.totals(data, it) }
        fun tk(p: Long) = Money.taka(p, bn)
        return when (b) {
            Book.CONTRACTOR -> (if (bn) "দিতে হবে " else "To pay ") + tk(all.sumOf { it.balance.coerceAtLeast(0) })
            Book.HAJIRA -> (if (bn) "পাওনা " else "Owed ") + tk(all.sumOf { it.balance.coerceAtLeast(0) })
            Book.PERSONAL -> (if (bn) "আজ থাকল " else "Left today ") +
                tk(ledgers.sumOf { Money.totals(b, Money.onDay(data.entriesOf(it.id), today)).balance })
            Book.DUES -> Money.duesSplit(data).let { (get, give) ->
                (if (bn) "পাবেন " else "Get ") + tk(get) + "\n" + (if (bn) "দেবেন " else "Give ") + tk(give)
            }
            Book.SHOPPING -> (if (bn) "এই মাসে " else "This month ") +
                tk(ledgers.sumOf { Money.totals(b, Money.inMonth(data.entriesOf(it.id), YearMonth.from(today))).balance })
            Book.SAVINGS -> (if (bn) "জমা " else "Saved ") + tk(all.sumOf { it.balance })
        }
    }

    fun about(b: Book, bn: Boolean = L.bn): String = when (b) {
        Book.CONTRACTOR -> if (bn) "প্রতি ঠিকাদারের আলাদা খাতা: কোথায় কী কাজ, মালিক কে, আর তার নিচে মিস্ত্রি-শ্রমিকদের হাজিরা।" else "A ledger per contractor: where, what work, the owner, and the masons' and workers' wages under them."
        Book.HAJIRA -> if (bn) "মিস্ত্রি বা শ্রমিকের আলাদা খাতা: দিনের হাজিরা একবার বসান, প্রতিদিন হাজিরা দিন, যেদিন যত টাকা নিল লিখুন। কত পাওনা নিজে থেকে গোনা হবে, শেষ দিনে হিসাব ক্লোজ করুন।"
            else "A ledger per mason or worker: set the daily wage once, add each day worked and money taken. What is still owed is counted for you; close the account on the last day."
        Book.PERSONAL -> if (bn) "নিজের বা সংসারের আয় আর খরচ: আজ কত কামালেন, কত খরচ, কত থাকল; মাসের হিসাবও।" else "Your own or the household's income and spending: earned, spent and left today, and by month."
        Book.DUES -> if (bn) "কে কাকে কত দেবে, প্রতি মানুষের আলাদা খাতা।" else "Who owes whom, a ledger per person."
        Book.SHOPPING -> if (bn) "দোকান বা মাসের বাজারের খরচ, চাইলে মাসের বাজেট।" else "Shop or monthly shopping costs, with an optional budget."
        Book.SAVINGS -> if (bn) "সমিতি, DPS বা জমানো টাকা: কত জমা, কত তোলা।" else "Samity, DPS or savings: deposits and withdrawals."
    }

    fun newLedger(b: Book, bn: Boolean = L.bn): String = when (b) {
        Book.CONTRACTOR -> if (bn) "নতুন ঠিকাদার" else "New contractor"
        Book.HAJIRA -> if (bn) "নতুন মিস্ত্রি / শ্রমিক" else "New worker"
        Book.PERSONAL -> if (bn) "নতুন খাতা" else "New ledger"
        Book.DUES -> if (bn) "নতুন মানুষ" else "New person"
        Book.SHOPPING -> if (bn) "নতুন দোকান / তালিকা" else "New shop / list"
        Book.SAVINGS -> if (bn) "নতুন সঞ্চয়" else "New savings"
    }

    fun nameHint(b: Book, bn: Boolean = L.bn): String = when (b) {
        Book.CONTRACTOR -> if (bn) "ঠিকাদারের নাম" else "Contractor's name"
        Book.HAJIRA -> if (bn) "মিস্ত্রি / শ্রমিকের নাম" else "Mason's / worker's name"
        Book.PERSONAL -> if (bn) "নাম, যেমন: সংসার / নিজে" else "Name, e.g. Household / Me"
        Book.DUES -> if (bn) "মানুষের নাম" else "Person's name"
        Book.SHOPPING -> if (bn) "নাম, যেমন: মাসের বাজার / মুদি দোকান" else "Name, e.g. Monthly shopping / grocer"
        Book.SAVINGS -> if (bn) "নাম, যেমন: গ্রামের সমিতি / ব্যাংক DPS" else "Name, e.g. Village samity / bank DPS"
    }

    /** the money directions used in this book, in button order */
    fun kinds(b: Book): List<Kind> = when (b) {
        Book.CONTRACTOR -> listOf(Kind.BILL, Kind.OUT, Kind.IN)
        Book.HAJIRA -> listOf(Kind.BILL, Kind.OUT)
        Book.PERSONAL -> listOf(Kind.IN, Kind.OUT)
        Book.DUES -> listOf(Kind.OUT, Kind.IN)
        Book.SHOPPING -> listOf(Kind.OUT, Kind.IN)
        Book.SAVINGS -> listOf(Kind.IN, Kind.OUT)
    }

    fun kind(b: Book, k: Kind, bn: Boolean = L.bn): String = when (b) {
        Book.CONTRACTOR -> when (k) {
            Kind.BILL -> if (bn) "কাজের বিল" else "Work bill"
            Kind.OUT -> if (bn) "টাকা দিলাম" else "I paid"
            Kind.IN -> if (bn) "ফেরত পেলাম" else "Got back"
            Kind.ABSENT -> ""
        }
        Book.HAJIRA -> when (k) {
            Kind.BILL -> if (bn) "হাজিরা" else "Day's wage"
            Kind.OUT -> if (bn) "টাকা নেওয়া" else "Money taken"
            Kind.IN -> if (bn) "ফেরত দেওয়া" else "Paid back"
            Kind.ABSENT -> if (bn) "অনুপস্থিত" else "Absent"
        }
        Book.PERSONAL -> if (k == Kind.IN) (if (bn) "আয়" else "Income") else (if (bn) "খরচ" else "Spent")
        Book.DUES -> if (k == Kind.OUT) (if (bn) "আমি দিলাম" else "I gave") else (if (bn) "আমি পেলাম" else "I got")
        Book.SHOPPING -> if (k == Kind.OUT) (if (bn) "কিনলাম" else "Bought") else (if (bn) "ফেরত" else "Returned")
        Book.SAVINGS -> if (k == Kind.IN) (if (bn) "জমা দিলাম" else "Deposited") else (if (bn) "তুললাম" else "Withdrew")
    }

    /** the balance in words: "আরও দিতে হবে ৳ ৫,০০০" */
    fun balance(b: Book, paisa: Long, bn: Boolean = L.bn): String {
        val amount = Money.taka(kotlin.math.abs(paisa), bn)
        return when (b) {
            Book.CONTRACTOR -> when {
                paisa > 0 -> (if (bn) "আরও দিতে হবে " else "Still to pay ") + amount
                paisa < 0 -> (if (bn) "অগ্রিম দেওয়া " else "Paid in advance ") + amount
                else -> if (bn) "হিসাব মিটে গেছে" else "Settled"
            }
            Book.HAJIRA -> when {
                paisa > 0 -> (if (bn) "আরও পাওনা " else "Still owed ") + amount
                paisa < 0 -> (if (bn) "হাজিরার চেয়ে বেশি নেওয়া হয়েছে " else "Taken more than earned ") + amount
                else -> if (bn) "হিসাব মিটে গেছে" else "Settled"
            }
            Book.PERSONAL -> if (paisa >= 0) (if (bn) "হাতে আছে " else "In hand ") + amount
                else (if (bn) "আয়ের চেয়ে বেশি খরচ " else "Spent more than earned ") + amount
            Book.DUES -> when {
                paisa > 0 -> (if (bn) "আপনি পাবেন " else "You will get ") + amount
                paisa < 0 -> (if (bn) "আপনি দেবেন " else "You will give ") + amount
                else -> if (bn) "হিসাব মিটে গেছে" else "Settled"
            }
            Book.SHOPPING -> (if (bn) "মোট খরচ " else "Spent ") + amount
            Book.SAVINGS -> (if (bn) "জমা আছে " else "Saved ") + amount
        }
    }

    /** green when the balance is good for the user, red when they owe, else plain */
    fun good(b: Book, paisa: Long): Boolean? = when (b) {
        Book.CONTRACTOR -> if (paisa > 0) false else null
        Book.HAJIRA -> if (paisa < 0) false else null
        Book.PERSONAL -> paisa >= 0
        Book.DUES -> if (paisa == 0L) null else paisa > 0
        Book.SHOPPING -> null
        Book.SAVINGS -> true
    }

    fun limitLabel(b: Book, bn: Boolean = L.bn): String? = when (b) {
        Book.SHOPPING -> if (bn) "মাসের বাজেট (ঐচ্ছিক)" else "Monthly budget (optional)"
        Book.SAVINGS -> if (bn) "লক্ষ্য (ঐচ্ছিক)" else "Target (optional)"
        else -> null
    }

    /** "মোট ১২ দিন কাজ × ৳ ৮০০" */
    fun daysLine(ledger: Ledger, entries: List<Entry>, bn: Boolean = L.bn): String {
        val days = Money.daysText(Money.daysWorked(entries), bn)
        return (if (bn) "মোট $days দিন কাজ" else "$days days worked") +
            if (ledger.rate > 0) " × " + Money.taka(ledger.rate, bn) + (if (bn) " (দিনের হাজিরা)" else " (a day)") else ""
    }

    fun date(d: LocalDate, bn: Boolean = L.bn): String =
        L.digits("${d.dayOfMonth}", bn) + " " + d.month.getDisplayName(java.time.format.TextStyle.SHORT,
            if (bn) java.util.Locale.forLanguageTag("bn") else java.util.Locale.ENGLISH) + " " + L.digits("${d.year}", bn)

    /** The whole ledger as plain text, to send on WhatsApp or SMS. */
    fun statement(data: HisabData, ledger: Ledger, bn: Boolean = L.bn): String {
        val entries = data.entriesOf(ledger.id)
        val t = Money.totals(ledger.book, entries)
        val lines = mutableListOf<String>()
        lines += "${book(ledger.book, bn)}: ${ledger.name}"
        listOf(ledger.phone, ledger.note)
            .filter { it.isNotBlank() }.forEach { lines += it }
        lines += ""
        if (ledger.book == Book.HAJIRA) {
            Money.dayRows(entries).reversed().forEach { r ->
                val mark = when { r.absent -> "A"; r.days == 0.5 -> "½"; r.days > 0 -> "P"; else -> "-" }
                lines += "${date(r.date, bn)}  $mark" + (if (r.wage > 0) "  ${if (bn) "হাজিরা" else "wage"} ${Money.format(r.wage, bn)}" else "") +
                    (if (r.taken > 0) "  ${if (bn) "নিল" else "took"} ${Money.format(r.taken, bn)}" else "") +
                    "  ${if (bn) "পাওনা" else "owed"} ${Money.format(r.owedAfter, bn)}"
            }
            lines += ""
            lines += (if (bn) "অনুপস্থিত: " else "Absent: ") + L.digits(Money.daysAbsent(entries).toString(), bn) + (if (bn) " দিন" else " days")
        } else Money.running(ledger.book, entries).reversed().forEach { (e, _) ->
            lines += "${date(e.date, bn)}  ${kind(ledger.book, e.kind, bn)}  ${Money.taka(e.amount, bn)}" +
                if (e.note.isNotBlank()) "  (${e.note})" else ""
        }
        lines += ""
        for (k in kinds(ledger.book)) {
            val sum = when (k) { Kind.IN -> t.inSum; Kind.OUT -> t.outSum; Kind.BILL -> t.billSum; Kind.ABSENT -> 0L }
            lines += "${if (bn) "মোট" else "Total"} ${kind(ledger.book, k, bn)}: ${Money.taka(sum, bn)}"
        }
        if (ledger.book == Book.HAJIRA) lines += daysLine(ledger, entries, bn)
        lines += balance(ledger.book, t.balance, bn)
        ledger.closedOn?.let { lines += (if (bn) "হিসাব ক্লোজ: " else "Closed: ") + date(it, bn) }
        lines += ""
        lines += if (bn) "— BD সাথী অ্যাপের হিসাব" else "— from the BD Sathi app"
        return lines.joinToString("\n")
    }
}

internal fun moneyColor(good: Boolean?): Color = when (good) { true -> C.green; false -> C.red; null -> C.text }

/**
 * The accounts part. [tab] below 0: the menu, one big picture tile per book.
 * A book opens its own page with its ledgers. A new book is one more [Book] entry.
 */
@Composable
fun HisabScreen(data: HisabData, tab: Int, selectTab: (Int) -> Unit, back: () -> Unit, open: (Long) -> Unit) {
    if (tab !in Book.entries.indices) return HisabMenu(data, back, selectTab)
    val book = Book.entries[tab]
    val ledgers = data.ledgers.filter { it.book == book }
        .sortedWith(compareBy<Ledger> { it.closedOn != null }.thenByDescending { l -> data.entriesOf(l.id).maxOfOrNull { it.at } ?: l.createdAt })
    var adding by remember { mutableStateOf(false) }
    val month = YearMonth.now()

    Box(Modifier.fillMaxSize().background(C.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(HisabWords.book(book), onBack = { selectTab(-1) }) {
                Icon(HisabWords.icon(book), contentDescription = null, tint = C.blue, modifier = Modifier.padding(end = 12.dp))
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(HisabWords.about(book), color = C.muted, fontSize = 15.sp)
                if (ledgers.isNotEmpty()) BookSummary(data, book, ledgers, month)
                if (ledgers.isEmpty()) {
                    Card(Modifier.fillMaxWidth()) {
                        Text(L.t("এখনো কোনো খাতা নেই। নিচের বাটন দিয়ে খাতা খুলুন।", "No ledger yet. Start one with the button below."),
                            color = C.muted, fontSize = 17.sp)
                    }
                }
                ledgers.forEachIndexed { i, l ->
                    val entries = data.entriesOf(l.id)
                    val t = Money.totals(l.book, entries)
                    if (l.closedOn != null && (i == 0 || ledgers[i - 1].closedOn == null)) {
                        Text(L.t("ক্লোজ করা হিসাব", "Closed accounts"), color = C.muted, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Card(Modifier.fillMaxWidth(), color = if (l.closedOn != null) C.cardHigh else C.card, onClick = { open(l.id) }) {
                        Text(l.name, color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        l.closedOn?.let { Text(L.t("ক্লোজ হয়েছে ", "Closed on ") + HisabWords.date(it), color = C.muted, fontSize = 14.sp) }
                        if (book == Book.HAJIRA) {
                            data.ledger(l.parentId)?.let { Text(L.t("ঠিকাদার: ", "Contractor: ") + it.name, color = C.muted, fontSize = 15.sp) }
                            Text(HisabWords.daysLine(l, entries), color = C.muted, fontSize = 15.sp)
                        }
                        if (book == Book.CONTRACTOR) {
                            data.jobsOf(l.id).takeIf { it.isNotEmpty() }?.let { j ->
                                Text(L.t("${L.digits(j.size.toString())}টা বাড়ির কাজ", "${j.size} jobs"), color = C.muted, fontSize = 15.sp)
                            }
                            val w = data.workersOf(l.id)
                            if (w.isNotEmpty()) Text(L.t("${L.digits(w.size.toString())} জন মিস্ত্রি-শ্রমিক · পাওনা ", "${w.size} workers · owed ") +
                                Money.taka(w.sumOf { Money.totals(data, it).balance.coerceAtLeast(0) }, L.bn), color = C.text, fontSize = 15.sp)
                        }
                        if (l.note.isNotBlank()) Text(l.note, color = C.muted, fontSize = 14.sp, maxLines = 1)
                        Text(HisabWords.balance(l.book, t.balance), color = moneyColor(HisabWords.good(l.book, t.balance)),
                            fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        if (book == Book.SHOPPING) {
                            val thisMonth = Money.totals(book, Money.inMonth(entries, month)).balance
                            Text(L.t("এই মাসে ", "This month ") + Money.taka(thisMonth, L.bn) +
                                (Money.budgetLeft(data, l, month)?.let { left ->
                                    if (left >= 0) L.t(" · বাজেটের বাকি ", " · budget left ") + Money.taka(left, L.bn)
                                    else L.t(" · বাজেটের চেয়ে বেশি ", " · over budget ") + Money.taka(-left, L.bn)
                                } ?: ""), color = C.muted, fontSize = 15.sp)
                        }
                        if (book == Book.SAVINGS && l.limit > 0) {
                            Text(L.t("লক্ষ্য ", "Target ") + Money.taka(l.limit, L.bn) + " · " +
                                L.digits("${(t.balance.coerceAtLeast(0) * 100 / l.limit).coerceAtMost(999)}") + "%", color = C.muted, fontSize = 15.sp)
                        }
                        Text(L.t("${L.digits(entries.size.toString())}টা লেনদেন", "${entries.size} entries"), color = C.muted, fontSize = 13.sp)
                    }
                }
                Text(L.t("সব হিসাব শুধু এই ফোনেই থাকে। সেটিংস থেকে ব্যাকআপ রাখুন।",
                    "All accounts stay on this phone only. Keep a backup from Settings."), color = C.muted, fontSize = 13.sp)
                Spacer(Modifier.height(90.dp))
            }
        }
        ExtendedFloatingActionButton(
            onClick = { adding = true }, containerColor = C.blue, contentColor = Color.White,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(HisabWords.newLedger(book), fontSize = 18.sp) },
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
        )
    }
    if (adding) LedgerDialog(book, null, data, close = { adding = false }) { open(it) }
}

/** The accounts menu: a big tile per book, with its name and its main number. */
@Composable
private fun HisabMenu(data: HisabData, back: () -> Unit, select: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("হিসাব", "Accounts"), onBack = back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(L.t("কোন হিসাব রাখবেন? একটা বেছে নিন।", "Which account? Pick one."), color = C.muted, fontSize = 17.sp)
            Book.entries.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { b ->
                        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(C.card)
                            .clickable { select(b.ordinal) }
                            .semantics(mergeDescendants = true) {}
                            .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)).background(C.blue), contentAlignment = Alignment.Center) {
                                Icon(HisabWords.icon(b), contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                            }
                            Text(HisabWords.book(b), color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            Text(HisabWords.summary(data, b), color = C.muted, fontSize = 14.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                        }
                    }
                    repeat(2 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
            Text(L.t("সব হিসাব শুধু এই ফোনেই থাকে। সেটিংস থেকে ব্যাকআপ রাখুন।",
                "All accounts stay on this phone only. Keep a backup from Settings."), color = C.muted, fontSize = 13.sp)
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun BookSummary(data: HisabData, book: Book, ledgers: List<Ledger>, month: YearMonth) {
    val all = ledgers.map { Money.totals(data, it) }
    Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
        when (book) {
            Book.CONTRACTOR -> {
                SumLine(L.t("মোট বিল", "Total bills"), all.sumOf { it.billSum })
                SumLine(L.t("মোট দিয়েছেন", "Total paid"), all.sumOf { it.outSum - it.inSum })
                SumLine(L.t("সবাইকে আরও দিতে হবে", "Still to pay in all"), all.sumOf { it.balance.coerceAtLeast(0) }, C.red)
            }
            Book.HAJIRA -> {
                SumLine(L.t("মোট হাজিরা", "Wages in all"), all.sumOf { it.billSum })
                SumLine(L.t("মোট টাকা নেওয়া", "Taken in all"), all.sumOf { it.outSum - it.inSum })
                SumLine(L.t("সবার আরও পাওনা", "Still owed in all"), all.sumOf { it.balance.coerceAtLeast(0) }, C.amber)
            }
            Book.PERSONAL -> {
                val d = ledgers.map { Money.totals(book, Money.onDay(data.entriesOf(it.id), LocalDate.now())) }
                SumLine(L.t("আজ কামাই", "Earned today"), d.sumOf { it.inSum }, C.green)
                SumLine(L.t("আজ খরচ", "Spent today"), d.sumOf { it.outSum }, C.red)
                SumLine(L.t("আজ থাকল", "Left today"), d.sumOf { it.balance })
                androidx.compose.material3.HorizontalDivider(color = C.line)
                val m = ledgers.map { Money.totals(book, Money.inMonth(data.entriesOf(it.id), month)) }
                SumLine(L.t("এই মাসে আয়", "Income this month"), m.sumOf { it.inSum }, C.green)
                SumLine(L.t("এই মাসে খরচ", "Spent this month"), m.sumOf { it.outSum }, C.red)
                SumLine(L.t("মোট হাতে আছে", "In hand in all"), all.sumOf { it.balance })
            }
            Book.DUES -> {
                val (get, give) = Money.duesSplit(data)
                SumLine(L.t("আপনি পাবেন", "You will get"), get, C.green)
                SumLine(L.t("আপনি দেবেন", "You will give"), give, C.red)
            }
            Book.SHOPPING -> {
                SumLine(L.t("এই মাসের বাজার", "Shopping this month"),
                    ledgers.sumOf { Money.totals(book, Money.inMonth(data.entriesOf(it.id), month)).balance })
                SumLine(L.t("আগের মাসে", "Last month"),
                    ledgers.sumOf { Money.totals(book, Money.inMonth(data.entriesOf(it.id), month.minusMonths(1))).balance })
            }
            Book.SAVINGS -> SumLine(L.t("মোট জমা আছে", "Saved in all"), all.sumOf { it.balance }, C.green)
        }
    }
}

@Composable
private fun SumLine(label: String, paisa: Long, color: Color = C.text) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = C.muted, fontSize = 16.sp, modifier = Modifier.weight(1f))
        Text(Money.taka(paisa, L.bn), color = color, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/** One person's or project's own ledger: totals, add buttons, every entry with the balance after it. */
@Composable
fun LedgerScreen(data: HisabData, ledgerId: Long, back: () -> Unit, open: (Long) -> Unit = {},
                 ctab: Int = 0, selectCtab: (Int) -> Unit = {}, openJob: (Long) -> Unit = {}) {
    val ledger = data.ledger(ledgerId) ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { back() }; return }
    if (ledger.book == Book.HAJIRA) {
        var editWorker by remember { mutableStateOf(false) }
        WorkerScreen(data, ledger, back, edit = { editWorker = true })
        if (editWorker) LedgerDialog(Book.HAJIRA, ledger, data, close = { editWorker = false }) {}
        return
    }
    val context = LocalContext.current
    val book = ledger.book
    val entries = data.entriesOf(ledger.id)
    val t = Money.totals(book, entries)
    var newKind by remember { mutableStateOf<Kind?>(null) }
    var editing by remember { mutableStateOf<Entry?>(null) }
    var editLedger by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    var addWorker by remember { mutableStateOf(false) }
    var addJob by remember { mutableStateOf(false) }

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
            IconButton(onClick = { editLedger = true }) { Icon(Icons.Filled.Edit, contentDescription = L.t("বদলান", "Edit"), tint = C.muted) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // a contractor's money summary sits in its "টাকা" tab
            if (book != Book.CONTRACTOR) item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    Text(HisabWords.book(book) + if (ledger.note.isNotBlank()) " · ${ledger.note}" else "", color = C.muted, fontSize = 14.sp)
                    for (k in HisabWords.kinds(book)) {
                        val sum = when (k) { Kind.IN -> t.inSum; Kind.OUT -> t.outSum; Kind.BILL -> t.billSum; Kind.ABSENT -> 0L }
                        // money back from a contractor or a shop is rare: only shown once there is some
                        if ((book == Book.CONTRACTOR || book == Book.SHOPPING) && k == Kind.IN && sum == 0L) continue
                        SumLine(L.t("মোট ", "Total ") + HisabWords.kind(book, k), sum)
                    }
                    if (book == Book.HAJIRA) Text(HisabWords.daysLine(ledger, entries), color = C.text, fontSize = 16.sp)
                    Text(HisabWords.balance(book, t.balance), color = moneyColor(HisabWords.good(book, t.balance)),
                        fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    if (book == Book.PERSONAL) {
                        val d = Money.totals(book, Money.onDay(entries, LocalDate.now()))
                        Text(L.t("আজ: কামাই ", "Today: earned ") + Money.taka(d.inSum, L.bn) + L.t(" · খরচ ", " · spent ") + Money.taka(d.outSum, L.bn) +
                            L.t(" · থাকল ", " · left ") + Money.taka(d.balance, L.bn), color = C.muted, fontSize = 15.sp)
                    }
                    if (book == Book.SHOPPING) Money.budgetLeft(data, ledger, YearMonth.now())?.let { left ->
                        Text(if (left >= 0) L.t("এই মাসের বাজেটের বাকি ", "Left of this month's budget ") + Money.taka(left, L.bn)
                            else L.t("এই মাসে বাজেটের চেয়ে বেশি ", "Over this month's budget by ") + Money.taka(-left, L.bn),
                            color = if (left >= 0) C.green else C.red, fontSize = 16.sp)
                    }
                }
            }
            if (book == Book.CONTRACTOR) {
                val about = listOfNotNull(
                    ledger.phone.takeIf { it.isNotBlank() }?.let { L.t("মোবাইল: ", "Mobile: ") + L.digits(it) },
                    ledger.note.takeIf { it.isNotBlank() },
                )
                if (about.isNotEmpty()) item {
                    Card(Modifier.fillMaxWidth()) { about.forEach { Text(it, color = C.text, fontSize = 16.sp) } }
                }
                item {
                    Tabs(listOf(L.t("মিস্ত্রি", "Masons"), L.t("কাজ (বাড়ি)", "Jobs (houses)"), L.t("টাকা", "Money")),
                        listOf(Icons.Filled.Groups, Icons.Filled.Home, Icons.Filled.Payments), ctab.coerceIn(0, 2), C.blue,
                        columns = 3, select = selectCtab)
                }
                if (ctab == 0) {
                    val workers = data.workersOf(ledger.id).sortedBy { it.closedOn != null }
                    if (workers.isEmpty()) item {
                        Text(L.t("এই ঠিকাদারের কোনো মিস্ত্রি-শ্রমিক এখনো যোগ করা হয়নি।", "No mason or worker added for this contractor yet."),
                            color = C.muted, fontSize = 16.sp)
                    }
                    items(workers, key = { "w" + it.id }) { w -> WorkerCard(data, w, open = { open(w.id) }) }
                    item { SmallButton("+ " + L.t("মিস্ত্রি / শ্রমিক যোগ করুন", "Add a mason / worker"), C.blue) { addWorker = true } }
                }
                if (ctab == 1) {
                    val jobs = data.jobsOf(ledger.id).sortedWith(compareBy<com.bdcoder.sathi.data.Job> { it.closedOn != null }.thenByDescending { it.createdAt })
                    if (jobs.isEmpty()) item {
                        Text(L.t("কোন বাড়িতে কাজ নিলেন লিখুন: রোড, বাসা নম্বর, কার কাজ। ভেতরে দেওয়াল, সিলিং, গ্রিলের মাপ রাখা যাবে।",
                            "Write which house the job is: road, house number, whose work. Inside, keep wall, ceiling and grill sizes."),
                            color = C.muted, fontSize = 16.sp)
                    }
                    items(jobs, key = { "j" + it.id }) { j -> JobCard(data, j) { openJob(j.id) } }
                    item { SmallButton("+ " + L.t("নতুন বাড়ির কাজ", "New job"), C.blue) { addJob = true } }
                }
            }
            if (book != Book.CONTRACTOR || ctab == 2) {
            if (book == Book.CONTRACTOR) item {
                Card(Modifier.fillMaxWidth(), color = C.cardHigh) {
                    Text(L.t("ঠিকাদারের নিজের বিল আর দেওয়া টাকা", "The contractor's own bills and payments"), color = C.muted, fontSize = 14.sp)
                    SumLine(L.t("মোট কাজের বিল", "Total work bills"), t.billSum)
                    SumLine(L.t("মোট টাকা দিলাম", "Total paid"), t.outSum)
                    if (t.inSum > 0) SumLine(L.t("মোট ফেরত পেলাম", "Total got back"), t.inSum)
                    Text(HisabWords.balance(book, t.balance), color = moneyColor(HisabWords.good(book, t.balance)),
                        fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
            ledger.closedOn?.let { closed ->
                item {
                    Card(Modifier.fillMaxWidth(), color = C.greenSoft) {
                        Text(L.t("হিসাব ক্লোজ হয়েছে ", "Account closed on ") + HisabWords.date(closed), color = C.text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(L.t("শেষ হিসাব: ", "Final: ") + HisabWords.balance(book, t.balance), color = C.text, fontSize = 16.sp)
                        SmallButton(L.t("আবার খুলুন", "Open again"), C.cardHigh) { HisabStore.reopen(ledger.id) }
                    }
                }
            }
            if (ledger.closedOn == null) item {
                Row(Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HisabWords.kinds(book).forEach { k ->
                        Text("+ " + HisabWords.kind(book, k), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                                .background(when (k) { Kind.IN -> C.green; Kind.OUT -> if (book == Book.DUES || book == Book.CONTRACTOR || book == Book.HAJIRA) C.blue else C.red; Kind.BILL, Kind.ABSENT -> C.amber })
                                .clickable { newKind = k }.padding(horizontal = 8.dp, vertical = 14.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            if (entries.isEmpty()) item {
                Card(Modifier.fillMaxWidth()) {
                    Text(L.t("এখনো কোনো লেনদেন নেই। উপরের বাটন চাপুন।", "No entries yet. Tap a button above."), color = C.muted, fontSize = 17.sp)
                }
            }
            items(Money.running(book, entries), key = { it.first.id }) { (e, after) ->
                Card(Modifier.fillMaxWidth(), onClick = { editing = e }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(HisabWords.kind(book, e.kind) + if (e.days > 0) " · " + (if (e.days == 0.5) L.t("আধা", "half") else Money.daysText(e.days, L.bn)) + L.t(" দিন", " day(s)") else "",
                                color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text(HisabWords.date(e.date) + if (e.note.isNotBlank()) " · ${e.note}" else "", color = C.muted, fontSize = 14.sp)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(Money.taka(e.amount, L.bn), color = when (e.kind) { Kind.IN -> C.green; Kind.OUT -> C.text; Kind.BILL, Kind.ABSENT -> C.amber },
                                fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            if (book != Book.SHOPPING) Text(L.t("পরে: ", "After: ") + Money.format(after, L.bn), color = C.muted, fontSize = 13.sp)
                        }
                    }
                }
            }
            // income and spending runs on and on; every other account can be settled and closed
            if (ledger.closedOn == null && entries.isNotEmpty() && book != Book.PERSONAL) item {
                TextButton(onClick = { closing = true }) {
                    Text(L.t("✓ হিসাব ক্লোজ করুন (কাজ শেষ)", "✓ Close the account (work finished)"), color = C.green, fontSize = 17.sp)
                }
            }
            }
            item { Spacer(Modifier.height(30.dp)) }
        }
    }
    if (closing) {
        AlertDialog(onDismissRequest = { closing = false },
            title = { Text(L.t("হিসাব ক্লোজ করবেন?", "Close the account?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (book == Book.HAJIRA) Text(HisabWords.daysLine(ledger, entries))
                    Text(L.t("শেষ হিসাব: ", "Final: ") + HisabWords.balance(book, t.balance), fontWeight = FontWeight.Bold)
                    Text(L.t("সব লেনদেন থেকে যাবে। পরে চাইলে আবার খোলা যাবে।", "All entries stay. You can open it again later."), color = C.muted)
                }
            },
            confirmButton = { TextButton(onClick = { HisabStore.close(ledger.id, LocalDate.now()); closing = false }) { Text(L.t("ক্লোজ করুন", "Close it")) } },
            dismissButton = { TextButton(onClick = { closing = false }) { Text(L.t("না", "No")) } })
    }
    newKind?.let { k ->
        val hajira = book == Book.HAJIRA && k == Kind.BILL
        EntryDialog(ledger, Entry(0, ledger.id, LocalDate.now(), ledger.rate.coerceAtLeast(1), k, days = if (hajira) 1.0 else 0.0),
            isNew = true) { newKind = null }
    }
    editing?.let { e -> EntryDialog(ledger, e, isNew = false) { editing = null } }
    if (editLedger) LedgerDialog(book, ledger, data, close = { editLedger = false }) {}
    if (addWorker) LedgerDialog(Book.HAJIRA, null, data, parent = ledger.id, close = { addWorker = false }) { open(it) }
    if (addJob) JobDialog(com.bdcoder.sathi.data.Job(0, ledger.id), close = { addJob = false }) { openJob(it) }
}

/**
 * Start or change a ledger; delete it from here too. A contractor has a mobile number, where the
 * work is, what work and the owner; a worker has a mobile number, the daily wage and their contractor.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun LedgerDialog(book: Book, ledger: Ledger?, data: HisabData, parent: Long = 0, close: () -> Unit, created: (Long) -> Unit) {
    fun plain(p: Long?) = p?.takeIf { it > 0 }?.let { Money.format(it, false).replace(",", "") } ?: ""
    var name by remember { mutableStateOf(ledger?.name ?: "") }
    var note by remember { mutableStateOf(ledger?.note ?: "") }
    var phone by remember { mutableStateOf(ledger?.phone ?: "") }
    var parentId by remember { mutableStateOf(ledger?.parentId ?: parent) }
    var limit by remember { mutableStateOf(plain(ledger?.limit)) }
    var rate by remember { mutableStateOf(plain(ledger?.rate)) }
    val rateValue = if (book != Book.HAJIRA) 0L else Money.parse(rate)
    var confirmDelete by remember { mutableStateOf(false) }
    val limitLabel = HisabWords.limitLabel(book)
    val limitValue = if (limit.isBlank()) 0L else Money.parse(limit)

    if (confirmDelete && ledger != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false },
            title = { Text(L.t("\"${ledger.name}\" মুছবেন?", "Delete \"${ledger.name}\"?")) },
            text = { Text(L.t("এই খাতার সব লেনদেন মুছে যাবে, ফেরত আনা যাবে না।", "All entries of this ledger are deleted and cannot be brought back.")) },
            confirmButton = { TextButton(onClick = { HisabStore.deleteLedger(ledger.id); confirmDelete = false; close() }) { Text(L.t("মুছুন", "Delete"), color = C.red) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L.t("না", "No")) } })
        return
    }
    @Composable fun Field(value: String, set: (String) -> Unit, label: String, max: Int, type: KeyboardType = KeyboardType.Text, error: Boolean = false) =
        OutlinedTextField(value, { set(it.take(max)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = type), isError = error, label = { Text(label) })
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (ledger == null) HisabWords.newLedger(book) else L.t("বদলান", "Edit")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(name, { name = it }, HisabWords.nameHint(book), 40)
                when (book) {
                    Book.CONTRACTOR -> {
                        Field(phone, { phone = it }, L.t("ঠিকাদারের মোবাইল নম্বর", "Contractor's mobile number"), 20, KeyboardType.Phone)
                        Field(note, { note = it }, L.t("কী কাজ করেন (যেমন: রং, রাজমিস্ত্রি) (ঐচ্ছিক)", "What work they do (optional)"), 80)
                    }
                    Book.HAJIRA -> {
                        Field(phone, { phone = it }, L.t("মোবাইল নম্বর", "Mobile number"), 20, KeyboardType.Phone)
                        Field(rate, { rate = it }, L.t("দিনের হাজিরা কত টাকা", "Wage for one day (Tk)"), 10, KeyboardType.Decimal,
                            error = rate.isNotBlank() && rateValue == null)
                        val contractors = data.ledgers.filter { it.book == Book.CONTRACTOR }
                        if (contractors.isNotEmpty()) {
                            Text(L.t("কোন ঠিকাদারের কাজ করে?", "Works for which contractor?"), color = C.text, fontSize = 16.sp)
                            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Chip(L.t("কেউ না / নিজে", "None / myself"), parentId == 0L) { parentId = 0 }
                                contractors.forEach { c -> Chip(c.name, parentId == c.id) { parentId = c.id } }
                            }
                        }
                    }
                    else -> Field(note, { note = it }, L.t("মোবাইল নম্বর বা অন্য কথা (ঐচ্ছিক)", "Phone number or a note (optional)"), 80)
                }
                if (limitLabel != null) Field(limit, { limit = it }, limitLabel, 14, KeyboardType.Decimal, error = limitValue == null)
                if (ledger != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text(L.t("এই খাতা মুছে ফেলুন", "Delete this ledger"), color = C.red) }
                }
            }
        },
        confirmButton = {
            // a worker needs the daily wage, so the days can be counted in money
            val ok = name.isNotBlank() && limitValue != null && rateValue != null && (book != Book.HAJIRA || (rateValue ?: 0) > 0)
            TextButton(enabled = ok, onClick = {
                val base = (ledger ?: Ledger(0, book, "")).copy(name = name.trim(), note = note.trim(), phone = phone.trim(),
                    limit = limitValue ?: 0, rate = rateValue ?: 0,
                    parentId = if (book == Book.HAJIRA) parentId else 0)
                if (ledger == null) created(HisabStore.add(base)) else HisabStore.editLedger(base)
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

/** Add or change one entry: amount, what it was, which day. */
@Composable
private fun EntryDialog(ledger: Ledger, entry: Entry, isNew: Boolean, close: () -> Unit) {
    val context = LocalContext.current
    val book = ledger.book
    var days by remember { mutableStateOf(entry.days) }
    val wageDay = book == Book.HAJIRA && ledger.rate > 0
    var amount by remember { mutableStateOf(if (isNew && !(wageDay && entry.days > 0)) "" else Money.format(entry.amount, false).replace(",", "")) }
    var note by remember { mutableStateOf(entry.note) }
    var kind by remember { mutableStateOf(entry.kind) }
    var date by remember { mutableStateOf(entry.date) }
    val value = Money.parse(amount)
    val today = LocalDate.now()

    AlertDialog(
        onDismissRequest = close,
        title = { Text(HisabWords.kind(book, kind) + " · " + ledger.name) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HisabWords.kinds(book).forEach { k -> Chip(HisabWords.kind(book, k), k == kind) { kind = k } }
                }
                if (book == Book.HAJIRA && kind == Kind.BILL) {
                    Text(L.t("কত দিনের হাজিরা?", "How many days?"), color = C.text, fontSize = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5, 1.0, 2.0, 3.0, 7.0).forEach { n ->
                            Chip(if (n == 0.5) L.t("আধা", "Half") else Money.daysText(n, L.bn), days == n) {
                                days = n
                                // the amount follows the daily wage
                                if (ledger.rate > 0) amount = Money.format(Money.wage(ledger.rate, n), false).replace(",", "")
                            }
                        }
                    }
                }
                OutlinedTextField(amount, { amount = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    // the phone keypad has "+", so a few prices can be added up: 50+30+20
                    keyboardOptions = KeyboardOptions(keyboardType = if (book == Book.SHOPPING) KeyboardType.Phone else KeyboardType.Decimal),
                    isError = amount.isNotBlank() && value == null,
                    label = { Text(L.t("কত টাকা", "How much (Tk)")) },
                    supportingText = {
                        Text(when {
                            value != null && amount.contains('+') -> L.t("মোট ", "Total ") + Money.taka(value, L.bn)
                            book == Book.SHOPPING -> L.t("কয়েকটা দাম যোগ করতে: ৫০+৩০+২০", "To add prices: 50+30+20")
                            else -> ""
                        })
                    })
                OutlinedTextField(note, { note = it.take(80) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (book == Book.SHOPPING) L.t("কী কিনলেন (ঐচ্ছিক)", "What you bought (optional)")
                        else L.t("কী বাবদ (ঐচ্ছিক)", "What for (optional)")) })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Chip(L.t("আজ", "Today"), date == today) { date = today }
                    Chip(L.t("গতকাল", "Yesterday"), date == today.minusDays(1)) { date = today.minusDays(1) }
                    Chip(if (date != today && date != today.minusDays(1)) HisabWords.date(date) else L.t("অন্য দিন", "Other day"),
                        date != today && date != today.minusDays(1)) {
                        android.app.DatePickerDialog(context, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) },
                            date.year, date.monthValue - 1, date.dayOfMonth).show()
                    }
                }
                if (!isNew) {
                    TextButton(onClick = { HisabStore.deleteEntry(entry.id); close() }) { Text(L.t("এই লেনদেন মুছুন", "Delete this entry"), color = C.red) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = value != null, onClick = {
                HisabStore.saveEntry(entry.copy(amount = value ?: return@TextButton, note = note.trim(), kind = kind, date = date,
                    days = if (book == Book.HAJIRA && kind == Kind.BILL) days.takeIf { it > 0 } ?: 1.0 else 0.0))
                close()
            }) { Text(L.t("রাখুন", "Save")) }
        },
        dismissButton = { TextButton(onClick = close) { Text(L.t("বাতিল", "Cancel")) } },
    )
}

@Composable
private fun Chip(text: String, on: Boolean, onClick: () -> Unit) {
    Text(text, color = if (on) Color.White else C.text, fontSize = 15.sp,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.blue else C.cardHigh)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp))
}
