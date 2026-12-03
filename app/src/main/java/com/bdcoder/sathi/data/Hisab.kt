package com.bdcoder.sathi.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

/**
 * The "হিসাব" (accounts) part: plain money notebooks. Each person or project has its own
 * ledger (খাতা) with its own entries, totals and balance. Kept only on the phone.
 */
enum class Book {
    /** ঠিকাদার: per contractor or project. Work bills, money paid. */
    CONTRACTOR,
    /** হাজিরা: a worker's daily wage. Days worked add up, money taken comes off, the rest is owed. */
    HAJIRA,
    /** ব্যক্তিগত আয়-ব্যয়: income and spending, one ledger per person or purpose. */
    PERSONAL,
    /** দেনা-পাওনা: who owes whom, one ledger per person. */
    DUES,
    /** বাজার খরচ: shopping, one ledger per shop or list, with an optional monthly budget. */
    SHOPPING,
    /** সঞ্চয় / সমিতি: savings, DPS, samity: deposits and withdrawals, optional target. */
    SAVINGS,
}

/**
 * Which way the money went. What each one means depends on the book:
 * IN  = money came to me (income, received, deposit into savings, refund)
 * OUT = money went from me (expense, paid, lent, withdrawal from savings, bought)
 * BILL = contractor's work bill or a worker's হাজিরা: owed for work done (no money moved yet)
 */
enum class Kind { IN, OUT, BILL }

data class Ledger(
    val id: Long,
    val book: Book,
    val name: String,
    /** phone number, address, project details... */
    val note: String = "",
    /** shopping: monthly budget; savings: target (paisa); 0 = none */
    val limit: Long = 0,
    val createdAt: Long = 0,
    /** হাজিরা: wage for one day (paisa); 0 = none */
    val rate: Long = 0,
    /** the day the account was closed (settled); null = still running */
    val closedOn: LocalDate? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("book", book.name).put("name", name)
        .put("note", note).put("limit", limit).put("createdAt", createdAt).put("rate", rate)
        .put("closedOn", closedOn?.toString() ?: JSONObject.NULL)

    companion object {
        fun from(o: JSONObject) = Ledger(
            id = o.getLong("id"),
            book = Book.valueOf(o.getString("book")),
            name = o.optString("name"),
            note = o.optString("note"),
            limit = o.optLong("limit").coerceAtLeast(0),
            createdAt = o.optLong("createdAt"),
            rate = o.optLong("rate").coerceAtLeast(0),
            closedOn = if (o.isNull("closedOn")) null else runCatching { LocalDate.parse(o.optString("closedOn")) }.getOrNull(),
        )
    }
}

data class Entry(
    val id: Long,
    val ledgerId: Long,
    val date: LocalDate,
    /** always positive, in paisa (১ টাকা = ১০০) */
    val amount: Long,
    val kind: Kind,
    val note: String = "",
    val at: Long = 0,
    /** হাজিরা: days of work this entry is for (0.5 = half a day); 0 = not a day's wage */
    val days: Double = 0.0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("l", ledgerId).put("d", date.toString())
        .put("a", amount).put("k", kind.name).put("n", note).put("at", at).put("w", days)

    companion object {
        fun from(o: JSONObject) = Entry(
            id = o.getLong("id"),
            ledgerId = o.getLong("l"),
            date = LocalDate.parse(o.getString("d")),
            amount = o.getLong("a").also { require(it > 0) },
            kind = Kind.valueOf(o.getString("k")),
            note = o.optString("n"),
            at = o.optLong("at"),
            days = o.optDouble("w", 0.0).takeIf { !it.isNaN() && it > 0 } ?: 0.0,
        )
    }
}

data class HisabData(
    val ledgers: List<Ledger> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val nextId: Long = 1,
) {
    fun ledger(id: Long) = ledgers.firstOrNull { it.id == id }
    fun entriesOf(ledgerId: Long) = entries.filter { it.ledgerId == ledgerId }

    fun toJson(): JSONObject = JSONObject().put("version", 1)
        .put("ledgers", JSONArray(ledgers.map { it.toJson() }))
        .put("entries", JSONArray(entries.map { it.toJson() }))
        .put("nextId", nextId)

    companion object {
        fun from(o: JSONObject): HisabData {
            fun <T> list(key: String, f: (JSONObject) -> T): List<T> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { runCatching { f(a.getJSONObject(it)) }.getOrNull() }
            }
            val ledgers = list("ledgers", Ledger::from)
            val ids = ledgers.map { it.id }.toSet()
            val entries = list("entries", Entry::from).filter { it.ledgerId in ids }
            val maxId = (ledgers.map { it.id } + entries.map { it.id }).maxOrNull() ?: 0
            return HisabData(ledgers, entries, maxOf(o.optLong("nextId", 1), maxId + 1))
        }
    }
}

/** Ledger maths. No Android parts, so it is unit-tested. */
object Money {
    data class Totals(
        /** money in (income, received, deposits) */
        val inSum: Long,
        /** money out (spent, paid, lent, withdrawn) */
        val outSum: Long,
        /** contractor work bills */
        val billSum: Long,
        /**
         * The one number that matters for the book:
         * CONTRACTOR: still to pay the contractor (bills − paid); below 0 = paid in advance
         * HAJIRA:     still owed to the worker (wages − money taken); below 0 = took more
         * PERSONAL:   in hand (income − spending)
         * DUES:       below 0 = I must give; above 0 = they must give me (lent − got back)
         * SHOPPING:   spent (bought − returned)
         * SAVINGS:    saved (deposits − withdrawals)
         */
        val balance: Long,
    )

    fun totals(book: Book, entries: List<Entry>): Totals {
        val inSum = entries.filter { it.kind == Kind.IN }.sumOf { it.amount }
        val outSum = entries.filter { it.kind == Kind.OUT }.sumOf { it.amount }
        val billSum = entries.filter { it.kind == Kind.BILL }.sumOf { it.amount }
        val balance = when (book) {
            Book.CONTRACTOR, Book.HAJIRA -> billSum - (outSum - inSum)
            Book.PERSONAL, Book.SAVINGS -> inSum - outSum
            Book.DUES, Book.SHOPPING -> outSum - inSum
        }
        return Totals(inSum, outSum, billSum, balance)
    }

    fun totals(data: HisabData, ledger: Ledger) = totals(ledger.book, data.entriesOf(ledger.id))

    fun inMonth(entries: List<Entry>, month: YearMonth) = entries.filter { YearMonth.from(it.date) == month }
    fun onDay(entries: List<Entry>, day: LocalDate) = entries.filter { it.date == day }

    /** হাজিরা: days worked in all (half days count as 0.5) */
    fun daysWorked(entries: List<Entry>) = entries.filter { it.kind == Kind.BILL }.sumOf { it.days }

    /** wage for some days at a daily rate, to the paisa: 600 Tk x 1.5 days = 900 Tk */
    fun wage(rate: Long, days: Double): Long = Math.round(rate * days)

    /** "1.5" -> "1.5", "2.0" -> "2" (for showing days) */
    fun daysText(days: Double, bangla: Boolean): String {
        val t = if (days == Math.floor(days)) days.toLong().toString() else days.toString()
        return if (bangla) t.map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("") else t
    }

    /** Shopping: what is left of this month's budget (null = no budget). */
    fun budgetLeft(data: HisabData, ledger: Ledger, month: YearMonth): Long? {
        if (ledger.limit <= 0) return null
        return ledger.limit - totals(ledger.book, inMonth(data.entriesOf(ledger.id), month)).balance
    }

    /** Dues across all people: (I will get, I must give). */
    fun duesSplit(data: HisabData): Pair<Long, Long> {
        val balances = data.ledgers.filter { it.book == Book.DUES }.map { totals(data, it).balance }
        return balances.filter { it > 0 }.sum() to -balances.filter { it < 0 }.sum()
    }

    /** Entries newest first, each with the ledger balance right after it. */
    fun running(book: Book, entries: List<Entry>): List<Pair<Entry, Long>> {
        var sum = 0L
        val sorted = entries.sortedWith(compareBy({ it.date }, { it.id }))
        return sorted.map { e -> sum += totals(book, listOf(e)).balance; e to sum }.reversed()
    }

    private const val BN = "০১২৩৪৫৬৭৮৯"

    /**
     * What the user typed, in paisa: "1250", "১২৫০", "1,250.50", "৳ 500".
     * A little sum is allowed for the shopping list: "50+30+২০" = 100.
     * null when it is not a positive amount.
     */
    fun parse(text: String): Long? {
        val plain = text.map { c -> BN.indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")
            .replace("৳", "").replace("টাকা", "").replace(",", "").replace(" ", "").trim()
        if (plain.isEmpty()) return null
        var total = 0L
        for (part in plain.split('+')) {
            if (!Regex("^\\d{1,10}(\\.\\d{1,2})?$").matches(part)) return null
            val whole = part.substringBefore('.').toLong()
            val frac = part.substringAfter('.', "").padEnd(2, '0').toLong()
            total += whole * 100 + frac
        }
        return total.takeIf { it > 0 }
    }

    /** Paisa as text with Bangla (lakh) grouping: 125000000 -> "১২,৫০,০০০", 1050 -> "১০.৫০". */
    fun format(paisa: Long, bangla: Boolean): String {
        val neg = paisa < 0
        val abs = kotlin.math.abs(paisa)
        val whole = (abs / 100).toString()
        val grouped = if (whole.length <= 3) whole else {
            val head = whole.dropLast(3)
            head.reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
        }
        val frac = abs % 100
        val text = (if (neg) "-" else "") + grouped + if (frac != 0L) ".%02d".format(frac) else ""
        return if (bangla) text.map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("") else text
    }

    /** "৳ ১,২৫০" */
    fun taka(paisa: Long, bangla: Boolean) = "৳ " + format(paisa, bangla)
}

/** The accounts file: in normal (locked-phone-protected) storage, apart from the medicine file. */
object HisabStore {
    private const val FILE = "hisab.json"
    private val lock = Any()
    private var file: File? = null
    private val _data = MutableStateFlow(HisabData())
    val data: StateFlow<HisabData> get() = _data
    val current: HisabData get() = _data.value

    fun init(context: Context): Unit = synchronized(lock) {
        if (file != null) return
        val f = File(context.filesDir, FILE)
        file = f
        _data.value = read(f)
    }

    /** tests only */
    @androidx.annotation.VisibleForTesting
    internal fun resetForTest() = synchronized(lock) {
        file?.parentFile?.listFiles()?.forEach { if (it.name.startsWith(FILE)) it.delete() }
        file = null
        _data.value = HisabData()
    }

    /** tests only: like closing the app, the file stays */
    @androidx.annotation.VisibleForTesting
    internal fun resetForTestKeepFile() = synchronized(lock) {
        file = null
        _data.value = HisabData()
    }

    private fun parse(f: File): HisabData? =
        if (f.isFile) runCatching { HisabData.from(JSONObject(f.readText())) }.getOrNull() else null

    private fun read(f: File): HisabData {
        val tmp = File(f.parentFile, "$FILE.tmp")
        if (!f.isFile) return parse(tmp) ?: HisabData()
        parse(f)?.let { return it }
        runCatching { f.copyTo(File(f.parentFile, "$FILE.broken"), overwrite = true) }
        return parse(tmp) ?: HisabData()
    }

    fun update(change: (HisabData) -> HisabData): HisabData = synchronized(lock) {
        val next = change(_data.value)
        file?.let { f ->
            runCatching {
                val tmp = File(f.parentFile, "$FILE.tmp")
                java.io.FileOutputStream(tmp).use { out ->
                    out.write(next.toJson().toString().toByteArray())
                    out.fd.sync()
                }
                if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            }
        }
        _data.value = next
        next
    }

    fun addLedger(book: Book, name: String, note: String, limit: Long, rate: Long = 0): Long {
        var id = 0L
        update { d ->
            id = d.nextId
            d.copy(ledgers = d.ledgers + Ledger(id, book, name.trim(), note.trim(), limit, System.currentTimeMillis(), rate), nextId = id + 1)
        }
        return id
    }

    fun editLedger(ledger: Ledger) = update { d -> d.copy(ledgers = d.ledgers.map { if (it.id == ledger.id) ledger else it }) }

    /** removes the ledger and all its entries */
    fun deleteLedger(id: Long) = update { d -> d.copy(ledgers = d.ledgers.filterNot { it.id == id }, entries = d.entries.filterNot { it.ledgerId == id }) }

    fun saveEntry(entry: Entry) = update { d ->
        if (entry.id > 0 && d.entries.any { it.id == entry.id }) d.copy(entries = d.entries.map { if (it.id == entry.id) entry else it })
        else d.copy(entries = d.entries + entry.copy(id = d.nextId, at = System.currentTimeMillis()), nextId = d.nextId + 1)
    }

    /** settle the account on [day]; it moves to the closed list, entries stay */
    fun close(id: Long, day: LocalDate) = update { d -> d.copy(ledgers = d.ledgers.map { if (it.id == id) it.copy(closedOn = day) else it }) }
    fun reopen(id: Long) = update { d -> d.copy(ledgers = d.ledgers.map { if (it.id == id) it.copy(closedOn = null) else it }) }

    fun deleteEntry(id: Long) = update { d -> d.copy(entries = d.entries.filterNot { it.id == id }) }
}
