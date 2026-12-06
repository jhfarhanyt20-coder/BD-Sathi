package com.bdcoder.sathi.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The contractor's work book (কাজের হিসাব): one job per house, each with its own parts
 * (সিলিং, দেওয়াল, গ্রিল... the contractor can add, rename or remove them) and the room-by-room
 * sizes inside each part. Kept only on the phone.
 */
data class Job(
    val id: Long,
    val ownerName: String = "",
    val ownerPhone: String = "",
    /** area, e.g. "মিরপুর ১০" */
    val area: String = "",
    val road: String = "",
    /** house / holding number */
    val holding: String = "",
    val buildingName: String = "",
    val buildingNo: String = "",
    val flat: String = "",
    /** the sub-tabs of this job, in order */
    val parts: List<String> = DEFAULT_PARTS,
    val createdAt: Long = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("ownerName", ownerName).put("ownerPhone", ownerPhone)
        .put("area", area).put("road", road).put("holding", holding).put("buildingName", buildingName)
        .put("buildingNo", buildingNo).put("flat", flat).put("parts", JSONArray(parts)).put("createdAt", createdAt)

    companion object {
        /** a new job has no parts: each person adds the parts of their own trade */
        val DEFAULT_PARTS = emptyList<String>()

        fun from(o: JSONObject) = Job(
            id = o.getLong("id"),
            ownerName = o.optString("ownerName"), ownerPhone = o.optString("ownerPhone"),
            area = o.optString("area"), road = o.optString("road"), holding = o.optString("holding"),
            buildingName = o.optString("buildingName"), buildingNo = o.optString("buildingNo"), flat = o.optString("flat"),
            parts = o.optJSONArray("parts")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }
                ?: DEFAULT_PARTS,
            createdAt = o.optLong("createdAt"),
        )
    }
}

/**
 * How a size is counted: length x width in square feet, length only in running feet, or any
 * other amount in the person's own unit (12 টা, 5 কেজি, 30 মিটার, 8 ঘণ্টা...), for any trade.
 */
enum class SizeKind { AREA, RUNNING, OTHER }

/** One measured room in one part of a job: "মাস্টার বেড, 10 ft 2 in x 8 ft 5 in". Lengths in inches. */
data class Size(
    val id: Long,
    val jobId: Long,
    val part: String,
    val room: String,
    val kind: SizeKind,
    /** length in inches */
    val length: Double,
    /** width in inches (AREA only) */
    val width: Double = 0.0,
    /** OTHER: the person's own unit ("টা", "কেজি"...); the amount is in [length] */
    val unit: String = "",
    /** taka for one unit (one sq ft, one running ft, one piece...); 0 = not given */
    val rate: Double = 0.0,
) {
    /** square feet (AREA), running feet (RUNNING) or the amount (OTHER) */
    val total: Double get() = Kaj.total(kind, length, width)
    /** what it comes to in taka (0 when no rate) */
    val taka: Double get() = total * rate

    fun toJson(): JSONObject = JSONObject().put("id", id).put("j", jobId).put("part", part).put("room", room)
        .put("kind", kind.name).put("l", length).put("w", width).put("u", unit).put("r", rate)

    companion object {
        fun from(o: JSONObject): Size {
            val kind = SizeKind.valueOf(o.getString("kind"))
            val l = o.getDouble("l"); val w = o.optDouble("w", 0.0)
            require(l > 0 && !l.isNaN() && (kind != SizeKind.AREA || (w > 0 && !w.isNaN())))
            return Size(o.getLong("id"), o.getLong("j"), o.optString("part"), o.optString("room"), kind, l,
                if (kind == SizeKind.AREA) w else 0.0, if (kind == SizeKind.OTHER) o.optString("u") else "",
                o.optDouble("r", 0.0).takeIf { !it.isNaN() && it > 0 } ?: 0.0)
        }
    }
}

/** A mason (মিস্ত্রি): name, number and the wage for one day (হাজিরা, in taka). */
data class Mistri(
    val id: Long,
    val name: String,
    val phone: String = "",
    /** taka for one day of work */
    val rate: Long,
    val createdAt: Long = 0,
    /** the day the account was closed; null = still working */
    val closedOn: java.time.LocalDate? = null,
    /** the first day of the sheet; null = the day the mason was added */
    val startDate: java.time.LocalDate? = null,
    /** wage raises (or cuts): from that day on, this many taka a day; before the first one, [rate] */
    val rateFrom: Map<java.time.LocalDate, Long> = emptyMap(),
) {
    /** the wage for one day of work on [date]: the latest change on or before it, else the first wage */
    fun rateOn(date: java.time.LocalDate): Long =
        rateFrom.filterKeys { !it.isAfter(date) }.maxByOrNull { it.key }?.value ?: rate

    /** the first row of the sheet */
    val start: java.time.LocalDate get() = startDate
        ?: java.time.Instant.ofEpochMilli(createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("phone", phone).put("rate", rate)
        .put("createdAt", createdAt).put("closedOn", closedOn?.toString() ?: JSONObject.NULL)
        .put("startDate", startDate?.toString() ?: JSONObject.NULL)
        .put("rateFrom", JSONObject(rateFrom.map { (d, r) -> d.toString() to r }.toMap() as Map<*, *>))

    companion object {
        fun from(o: JSONObject) = Mistri(o.getLong("id"), o.optString("name"), o.optString("phone"),
            o.getLong("rate").also { require(it > 0) }, o.optLong("createdAt"),
            if (o.isNull("closedOn")) null else runCatching { java.time.LocalDate.parse(o.optString("closedOn")) }.getOrNull(),
            if (o.isNull("startDate")) null else runCatching { java.time.LocalDate.parse(o.optString("startDate")) }.getOrNull(),
            o.optJSONObject("rateFrom")?.let { j ->
                j.keys().asSequence().mapNotNull { k ->
                    runCatching { java.time.LocalDate.parse(k) to j.getLong(k) }.getOrNull()?.takeIf { it.second > 0 }
                }.toMap()
            } ?: emptyMap())
    }
}

/** One day of a mason: present (P), absent (A) or not marked (null), and the taka given that day. */
data class MistriDay(
    val id: Long,
    val mistriId: Long,
    val date: java.time.LocalDate,
    val present: Boolean?,
    /** taka given that day (0 = none) */
    val given: Long = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("m", mistriId).put("d", date.toString())
        .put("p", present ?: JSONObject.NULL).put("g", given)

    companion object {
        fun from(o: JSONObject) = MistriDay(o.getLong("id"), o.getLong("m"), java.time.LocalDate.parse(o.getString("d")),
            if (o.isNull("p")) null else o.getBoolean("p"), o.optLong("g").also { require(it >= 0) })
    }
}

/**
 * A site for spending (সাইট খরচ): either one of the jobs in the work book ([jobId]), whose name and
 * address are used, or written on its own ([name], [address]).
 */
data class Site(
    val id: Long,
    /** the job in the work book; 0 = written on its own */
    val jobId: Long = 0,
    val name: String = "",
    val address: String = "",
    val createdAt: Long = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("jobId", jobId).put("name", name).put("address", address).put("createdAt", createdAt)

    companion object {
        fun from(o: JSONObject) = Site(o.getLong("id"), o.optLong("jobId"), o.optString("name"), o.optString("address"), o.optLong("createdAt"))
    }
}

/** One cost at a site: what (details) and how many taka, on a day. */
data class Cost(
    val id: Long,
    val siteId: Long,
    val date: java.time.LocalDate,
    val what: String,
    /** taka */
    val amount: Long,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("s", siteId).put("d", date.toString()).put("what", what).put("a", amount)

    companion object {
        fun from(o: JSONObject) = Cost(o.getLong("id"), o.getLong("s"), java.time.LocalDate.parse(o.getString("d")), o.optString("what"),
            o.getLong("a").also { require(it > 0) })
    }
}

/** One of the person's own daily expenses (ব্যয় হিসাব). */
data class Expense(val id: Long, val date: java.time.LocalDate, val what: String, val amount: Long) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("d", date.toString()).put("what", what).put("a", amount)

    companion object {
        fun from(o: JSONObject) = Expense(o.getLong("id"), java.time.LocalDate.parse(o.getString("d")), o.optString("what"),
            o.getLong("a").also { require(it > 0) })
    }
}

data class KajData(
    val jobs: List<Job> = emptyList(),
    val sizes: List<Size> = emptyList(),
    val nextId: Long = 1,
    val mistris: List<Mistri> = emptyList(),
    val days: List<MistriDay> = emptyList(),
    val sites: List<Site> = emptyList(),
    val costs: List<Cost> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    /** the daily "write today's expenses" reminder; null = off */
    val expenseReminder: java.time.LocalTime? = null,
    /** the daily "write today's hazira" reminder for the masons; null = off */
    val haziraReminder: java.time.LocalTime? = null,
) {
    /** expenses newest first */
    val expensesNewest: List<Expense> get() = expenses.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })
    fun site(id: Long) = sites.firstOrNull { it.id == id }
    /** a site's costs, newest first */
    fun costsOf(siteId: Long) = costs.filter { it.siteId == siteId }.sortedWith(compareByDescending<Cost> { it.date }.thenByDescending { it.id })
    fun job(id: Long) = jobs.firstOrNull { it.id == id }
    fun sizesOf(jobId: Long, part: String) = sizes.filter { it.jobId == jobId && it.part == part }
    fun mistri(id: Long) = mistris.firstOrNull { it.id == id }
    /** a mason's days, oldest first */
    fun daysOf(mistriId: Long) = days.filter { it.mistriId == mistriId }.sortedBy { it.date }

    fun toJson(): JSONObject = JSONObject().put("version", 1)
        .put("jobs", JSONArray(jobs.map { it.toJson() })).put("sizes", JSONArray(sizes.map { it.toJson() })).put("nextId", nextId)
        .put("mistris", JSONArray(mistris.map { it.toJson() })).put("days", JSONArray(days.map { it.toJson() }))
        .put("sites", JSONArray(sites.map { it.toJson() })).put("costs", JSONArray(costs.map { it.toJson() }))
        .put("expenses", JSONArray(expenses.map { it.toJson() })).put("expenseReminder", expenseReminder?.toString() ?: JSONObject.NULL)
        .put("haziraReminder", haziraReminder?.toString() ?: JSONObject.NULL)

    companion object {
        fun from(o: JSONObject): KajData {
            fun <T> list(key: String, f: (JSONObject) -> T): List<T> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { runCatching { f(a.getJSONObject(it)) }.getOrNull() }
            }
            val jobs = list("jobs", Job::from)
            val ids = jobs.map { it.id }.toSet()
            val sizes = list("sizes", Size::from).filter { it.jobId in ids }
            val mistris = list("mistris", Mistri::from)
            val mids = mistris.map { it.id }.toSet()
            // one row per mason and day
            val days = list("days", MistriDay::from).filter { it.mistriId in mids }.distinctBy { it.mistriId to it.date }
            // a site whose job was deleted keeps standing on its own
            val sites = list("sites", Site::from).map { if (it.jobId != 0L && it.jobId !in ids) it.copy(jobId = 0) else it }
            val sids = sites.map { it.id }.toSet()
            val costs = list("costs", Cost::from).filter { it.siteId in sids }
            val expenses = list("expenses", Expense::from)
            val reminder = if (o.isNull("expenseReminder")) null else runCatching { java.time.LocalTime.parse(o.optString("expenseReminder")) }.getOrNull()
            val max = (jobs.map { it.id } + sizes.map { it.id } + mistris.map { it.id } + days.map { it.id } +
                sites.map { it.id } + costs.map { it.id } + expenses.map { it.id }).maxOrNull() ?: 0
            return KajData(jobs, sizes, maxOf(o.optLong("nextId", 1), max + 1), mistris, days, sites, costs, expenses, reminder,
                if (o.isNull("haziraReminder")) null else runCatching { java.time.LocalTime.parse(o.optString("haziraReminder")) }.getOrNull())
        }
    }
}

/** A mason's account: every day with the wage, the taka given and what is still owed after it. */
object Hazira {
    data class Row(val day: MistriDay, val wage: Long, val owedAfter: Long)
    /** one line of the sheet: a date, its day if anything was written, and what is owed after it */
    data class Line(val date: java.time.LocalDate, val day: MistriDay?, val wage: Long, val owedAfter: Long)

    /** every date from the sheet's first day to [today] (or the last written day), blank days included */
    fun sheet(m: Mistri, days: List<MistriDay>, today: java.time.LocalDate): List<Line> {
        val byDate = days.associateBy { it.date }
        val first = (listOf(m.start) + days.map { it.date }).min()
        val last = (listOf(m.closedOn ?: today) + days.map { it.date }).max()
        var owed = 0L
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(3700).map { d ->
            val day = byDate[d]
            val wage = if (day?.present == true) m.rateOn(d) else 0L
            owed += wage - (day?.given ?: 0)
            Line(d, day, wage, owed)
        }.toList()
    }
    data class Sum(val present: Int, val absent: Int, val wages: Long, val given: Long) {
        /** still to pay the mason; below 0 = paid more than earned */
        val owed: Long get() = wages - given
    }

    /** rows oldest first, the owed amount running on */
    fun rows(m: Mistri, days: List<MistriDay>): List<Row> {
        var owed = 0L
        return days.sortedBy { it.date }.map { d ->
            val wage = if (d.present == true) m.rateOn(d.date) else 0L
            owed += wage - d.given
            Row(d, wage, owed)
        }
    }

    fun sum(m: Mistri, days: List<MistriDay>) = Sum(days.count { it.present == true }, days.count { it.present == false },
        days.filter { it.present == true }.sumOf { m.rateOn(it.date) }, days.sumOf { it.given })

    private const val BN = "০১২৩৪৫৬৭৮৯"

    /** whole taka as typed: "850", "৮৫০", "1,000"; empty = 0; null when not a number */
    fun taka(text: String): Long? {
        val t = text.map { c -> BN.indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")
            .replace(",", "").replace("৳", "").replace("টাকা", "").trim()
        if (t.isEmpty()) return 0
        return t.toLongOrNull()?.takeIf { it in 0..99_999_999 }
    }

    private val UNIT = mapOf("এক" to 1, "দুই" to 2, "দু" to 2, "তিন" to 3, "চার" to 4, "পাঁচ" to 5, "ছয়" to 6, "ছয়" to 6, "সাত" to 7,
        "আট" to 8, "নয়" to 9, "নয়" to 9, "দশ" to 10, "এগারো" to 11, "বারো" to 12, "তেরো" to 13, "চৌদ্দ" to 14, "পনেরো" to 15,
        "ষোলো" to 16, "সতেরো" to 17, "আঠারো" to 18, "উনিশ" to 19, "বিশ" to 20, "পঁচিশ" to 25, "ত্রিশ" to 30, "চল্লিশ" to 40,
        "পঞ্চাশ" to 50, "ষাট" to 60, "সত্তর" to 70, "আশি" to 80, "নব্বই" to 90,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10)
    private val HALF = mapOf("দেড়" to 1.5, "দেড়" to 1.5, "আড়াই" to 2.5, "আড়াই" to 2.5)
    private val MULT = mapOf("শো" to 100, "শ" to 100, "শত" to 100, "hundred" to 100, "হাজার" to 1000, "thousand" to 1000, "লাখ" to 100000, "লক্ষ" to 100000)
    private val TAKA = setOf("টাকা", "টাকার", "taka", "tk", "৳")

    private fun numberWord(w: String): Boolean = w.toDoubleOrNull() != null || w in UNIT || w in HALF || w in MULT ||
        w == "সাড়ে" || w == "সাড়ে" || MULT.keys.any { m -> w.endsWith(m) && w.length > m.length && numberWord(w.removeSuffix(m)) }

    /** the value of number words: "পাঁচ হাজার" 5000, "দেড়শো" 150, "সাড়ে তিন হাজার" 3500, "2500" */
    fun words(ws: List<String>): Long? {
        var total = 0.0; var current = 0.0; var half = false; var any = false
        fun add(n: Double) { current += n + if (half) 0.5 else 0.0; half = false; any = true }
        for (w in ws) {
            val n = w.toDoubleOrNull()
            when {
                n != null -> add(n)
                w in UNIT -> add(UNIT.getValue(w).toDouble())
                w in HALF -> add(HALF.getValue(w))
                w == "সাড়ে" || w == "সাড়ে" -> half = true
                w in MULT -> { val m = MULT.getValue(w); if (m >= 1000) { total += (if (current == 0.0) 1.0 else current) * m; current = 0.0 } else current = (if (current == 0.0) 1.0 else current) * m; any = true }
                else -> MULT.keys.filter { w.endsWith(it) && w.length > it.length }.maxByOrNull { it.length }?.let { m ->
                    words(listOf(w.removeSuffix(m)))?.let { base -> add(0.0); current = (current + base) * MULT.getValue(m) }
                }
            }
        }
        total += current
        return if (any && total > 0) Math.round(total) else null
    }

    /** What was said for one cost: "সিমেন্ট দশ বস্তা পাঁচ হাজার টাকা" -> ("সিমেন্ট দশ বস্তা", 5000) */
    fun cost(text: String): Pair<String, Long?> {
        val ws = text.map { c -> BN.indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")
            .replace(Regex("[,।]"), " ").replace(Regex("(\\d)(টাকা|tk)"), "$1 $2").split(Regex("\\s+")).filter { it.isNotBlank() }
        val takaAt = ws.indexOfLast { it.lowercase() in TAKA }
        // the amount is the number right before "টাকা"; without "টাকা", the number at the end
        val end = if (takaAt >= 0) takaAt else ws.size
        var start = end
        while (start > 0 && numberWord(ws[start - 1].lowercase())) start--
        val amount = if (start < end) words(ws.subList(start, end).map { it.lowercase() }) else null
        val what = (ws.subList(0, if (amount != null) start else end) + if (takaAt >= 0) ws.subList(takaAt + 1, ws.size) else emptyList())
            .filterNot { it.lowercase() in TAKA }.joinToString(" ")
        return what to amount
    }

    /** 125000 -> "১,২৫,০০০" (Bangla lakh grouping) */
    fun format(taka: Long, bangla: Boolean): String {
        val neg = taka < 0
        val whole = kotlin.math.abs(taka).toString()
        val grouped = if (whole.length <= 3) whole else whole.dropLast(3).reversed().chunked(2).joinToString(",").reversed() + "," + whole.takeLast(3)
        val text = (if (neg) "-" else "") + grouped
        return if (bangla) text.map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("") else text
    }
}

/** Feet-and-inch maths and reading sizes as people type or say them. No Android parts (unit-tested). */
object Kaj {
    private const val BN = "০১২৩৪৫৬৭৮৯"
    private fun ascii(t: String) = t.map { c -> BN.indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")

    /** square feet for length x width (inches), or running feet for a length */
    fun total(kind: SizeKind, length: Double, width: Double): Double = when (kind) {
        SizeKind.AREA -> length * width / 144.0
        SizeKind.RUNNING -> length / 12.0
        SizeKind.OTHER -> length
    }

    /** feet and inches as typed in two boxes: ("10", "2") = 122 inches; null when not a size */
    fun inches(feet: String, inch: String): Double? {
        val f = ascii(feet).trim().ifEmpty { "0" }.toDoubleOrNull() ?: return null
        val i = ascii(inch).trim().ifEmpty { "0" }.toDoubleOrNull() ?: return null
        if (f < 0 || i < 0 || f > 9999 || i > 9999) return null
        return (f * 12 + i).takeIf { it > 0 }
    }

    /** 122 inches -> "10 ft 2 in" / "১০ ফুট ২ ইঞ্চি"; whole feet without the inches */
    fun length(inches: Double, bangla: Boolean): String {
        val total = Math.round(inches * 10) / 10.0
        val ft = (total / 12).toInt()
        val inch = Math.round((total - ft * 12) * 10) / 10.0
        val inchText = if (inch == Math.floor(inch)) inch.toLong().toString() else inch.toString()
        val text = when {
            ft == 0 -> "$inchText${if (bangla) " ইঞ্চি" else " in"}"
            inch == 0.0 -> "$ft${if (bangla) " ফুট" else " ft"}"
            else -> "$ft${if (bangla) " ফুট " else " ft "}$inchText${if (bangla) " ইঞ্চি" else " in"}"
        }
        return if (bangla) text.map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("") else text
    }

    /** 85.57 -> "৮৫.৫৭" (two decimals at most, no trailing zeros) */
    fun number(v: Double, bangla: Boolean): String {
        val r = Math.round(v * 100) / 100.0
        val t = if (r == Math.floor(r)) r.toLong().toString() else "%.2f".format(java.util.Locale.ROOT, r).trimEnd('0').trimEnd('.')
        return if (bangla) t.map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("") else t
    }

    /** taka with lakh grouping and up to two decimals: 3000 -> "৩,০০০", 1711.39 -> "১,৭১১.৩৯" */
    fun money(v: Double, bangla: Boolean): String {
        val r = Math.round(v * 100) / 100.0
        val whole = kotlin.math.floor(kotlin.math.abs(r)).toLong()
        val frac = Math.round((kotlin.math.abs(r) - whole) * 100)
        val text = (if (r < 0) "-" else "") + Hazira.format(whole, false) + if (frac > 0) ".%02d".format(frac).trimEnd('0') else ""
        return if (bangla) text.map { c -> if (c in '0'..'9') BN[c - '0'] else c }.joinToString("") else text
    }

    /** "৮৫.৫৭ স্কয়ার ফিট" / "৩২ রানিং ফিট" / "১২ টা" */
    fun totalText(kind: SizeKind, v: Double, bangla: Boolean, unit: String = "") = number(v, bangla) + when (kind) {
        SizeKind.AREA -> if (bangla) " স্কয়ার ফিট" else " sq ft"
        SizeKind.RUNNING -> if (bangla) " রানিং ফিট" else " running ft"
        SizeKind.OTHER -> if (unit.isBlank()) "" else " $unit"
    }

    /** a plain amount as typed: "12", "১২", "2.5"; null when not a positive number */
    fun amount(text: String): Double? = ascii(text).replace(",", "").trim().toDoubleOrNull()?.takeIf { it > 0 && !it.isNaN() && it < 1e9 }

    /** the totals of some sizes, one line per kind (and per unit for OTHER) */
    fun totals(sizes: List<Size>, bangla: Boolean): List<String> =
        sizes.groupBy { it.kind to if (it.kind == SizeKind.OTHER) it.unit.trim() else "" }.entries
            .sortedBy { it.key.first.ordinal }
            .map { (k, list) -> totalText(k.first, list.sumOf { it.total }, bangla, k.second) }

    private val WORDS: Map<String, Int> = listOf(
        "এক", "দুই", "তিন", "চার", "পাঁচ", "ছয়", "সাত", "আট", "নয়", "দশ",
        "এগারো", "বারো", "তেরো", "চৌদ্দ", "পনেরো", "ষোলো", "সতেরো", "আঠারো", "উনিশ", "বিশ",
        "একুশ", "বাইশ", "তেইশ", "চব্বিশ", "পঁচিশ", "ছাব্বিশ", "সাতাশ", "আঠাশ", "উনত্রিশ", "ত্রিশ",
        "একত্রিশ", "বত্রিশ", "তেত্রিশ", "চৌত্রিশ", "পঁয়ত্রিশ", "ছত্রিশ", "সাঁইত্রিশ", "আটত্রিশ", "উনচল্লিশ", "চল্লিশ",
        "একচল্লিশ", "বিয়াল্লিশ", "তেতাল্লিশ", "চুয়াল্লিশ", "পঁয়তাল্লিশ", "ছেচল্লিশ", "সাতচল্লিশ", "আটচল্লিশ", "উনপঞ্চাশ", "পঞ্চাশ",
        "একান্ন", "বাহান্ন", "তিপ্পান্ন", "চুয়ান্ন", "পঞ্চান্ন", "ছাপ্পান্ন", "সাতান্ন", "আটান্ন", "উনষাট", "ষাট",
    ).withIndex().associate { (i, w) -> w to i + 1 } + mapOf(
        "দু" to 2, "ছ" to 6, "ছয়" to 6, "নয়" to 9, "ষোল" to 16, "কুড়ি" to 20, "তিরিশ" to 30,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8,
        "nine" to 9, "ten" to 10, "eleven" to 11, "twelve" to 12,
    )
    private val FEET = Regex("^(ফুট|ফিট|ফুটের|feet|foot|ft|')$")
    private val INCH = Regex("^(ইঞ্চি|ইঞ্চ|ইন্চি|inch|inches|in|\")$")
    private val BY = Regex("\\s+(বাই|by|x|×|গুণ|গুন|ইনটু|into)\\s+|\\s*[x×*]\\s*", RegexOption.IGNORE_CASE)

    /** one side said or typed: "10 ফুট 2 ইঞ্চি", "দশ ফুট দুই ইঞ্চি", "সাড়ে দশ ফুট", "10' 2\"", "10ft 2in" -> inches */
    fun side(text: String): Double? {
        val t = ascii(text.lowercase()).replace("'", " ' ").replace("\"", " \" ")
            .replace(Regex("(\\d)(ft|ফুট|ফিট|in|ইঞ্চি)"), "$1 $2")
        var inches = 0.0
        var pending: Double? = null
        var half = false
        var found = false
        for (w in t.split(Regex("\\s+")).filter { it.isNotBlank() }) {
            val n = w.toDoubleOrNull() ?: WORDS[w]?.toDouble()
            when {
                n != null -> pending = (pending ?: 0.0) + n + if (half) 0.5 else 0.0
                w == "সাড়ে" || w == "সাড়ে" -> half = true
                w == "আধা" || w == "half" -> pending = (pending ?: 0.0) + 0.5
                FEET.matches(w) -> { inches += (pending ?: 0.0) * 12; pending = null; half = false; found = true }
                INCH.matches(w) -> { inches += pending ?: 0.0; pending = null; half = false; found = true }
            }
        }
        // a bare number is feet: "10 বাই 8"
        pending?.let { inches += it * 12; found = true }
        return inches.takeIf { found && it > 0 }
    }

    /** What was said or typed for one item: name, length and (for an area) width; or an amount and unit. */
    data class Heard(val room: String, val length: Double?, val width: Double?, val amount: Double? = null, val unit: String = "")

    /** "মাস্টার বেড দশ ফুট দুই ইঞ্চি বাই আট ফুট পাঁচ ইঞ্চি" -> room "মাস্টার বেড", 122 in, 101 in */
    fun heard(text: String): Heard {
        val plain = ascii(text).replace(Regex("[,।]"), " ").trim()
        val sides = plain.split(BY, limit = 2)
        // the room name is everything before the first number or number word
        val words = sides[0].split(Regex("\\s+")).filter { it.isNotBlank() }
        val firstNumber = words.indexOfFirst { w ->
            w.toDoubleOrNull() != null || WORDS.containsKey(w.lowercase()) || w == "সাড়ে" || w == "সাড়ে" || w.first().isDigit()
        }
        val room = (if (firstNumber < 0) words else words.take(firstNumber)).joinToString(" ")
        val lengthText = if (firstNumber < 0) "" else words.drop(firstNumber).joinToString(" ")
        // no feet or inches said and no "by": an amount in the person's own unit ("১২ টা", "৫ কেজি")
        val measured = Regex("(ফুট|ফিট|feet|foot|ft|ইঞ্চি|ইঞ্চ|inch|in\\b|'|\")").containsMatchIn(lengthText.lowercase())
        if (!measured && sides.size == 1 && firstNumber >= 0) {
            val rest = words.drop(firstNumber)
            var n = 0
            while (n < rest.size && (rest[n].toDoubleOrNull() != null || WORDS.containsKey(rest[n].lowercase()))) n++
            val value = rest.take(n).sumOf { it.toDoubleOrNull() ?: WORDS.getValue(it.lowercase()).toDouble() }
            if (value > 0) return Heard(room, null, null, value, rest.drop(n).joinToString(" "))
        }
        return Heard(room, side(lengthText), sides.getOrNull(1)?.let { side(it) })
    }
}

/** The work book file, in normal (locked-phone-protected) storage. */
object KajStore {
    private const val FILE = "kaj.json"
    private val lock = Any()
    private var file: File? = null
    private val _data = MutableStateFlow(KajData())
    val data: StateFlow<KajData> get() = _data
    val current: KajData get() = _data.value

    fun init(context: Context): Unit = synchronized(lock) {
        if (file != null) return
        // right after a restart, before the first unlock, the file cannot be read: never start empty then
        if (context.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked == false) return
        val f = File(context.filesDir, FILE)
        file = f
        _data.value = read(f)
    }

    /** tests only: forget the loaded file; [deleteFile] also removes it */
    @androidx.annotation.VisibleForTesting
    internal fun resetForTest(deleteFile: Boolean = true) = synchronized(lock) {
        if (deleteFile) file?.parentFile?.listFiles()?.forEach { if (it.name.startsWith(FILE)) it.delete() }
        file = null
        _data.value = KajData()
    }

    private fun parse(f: File): KajData? = if (f.isFile) runCatching { KajData.from(JSONObject(f.readText())) }.getOrNull() else null

    private fun read(f: File): KajData {
        val tmp = File(f.parentFile, "$FILE.tmp")
        if (!f.isFile) return parse(tmp) ?: KajData()
        parse(f)?.let { return it }
        runCatching { f.copyTo(File(f.parentFile, "$FILE.broken"), overwrite = true) }
        return parse(tmp) ?: KajData()
    }

    fun update(change: (KajData) -> KajData): KajData = synchronized(lock) {
        val next = change(_data.value)
        file?.let { f ->
            runCatching {
                val tmp = File(f.parentFile, "$FILE.tmp")
                java.io.FileOutputStream(tmp).use { out -> out.write(next.toJson().toString().toByteArray()); out.fd.sync() }
                if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
            }
        }
        _data.value = next
        next
    }

    /** a new job (id 0) or a changed one; returns its id */
    fun saveJob(job: Job): Long {
        var id = job.id
        update { d ->
            if (id > 0 && d.jobs.any { it.id == id }) d.copy(jobs = d.jobs.map { if (it.id == id) job else it })
            else { id = d.nextId; d.copy(jobs = d.jobs + job.copy(id = id, createdAt = System.currentTimeMillis()), nextId = id + 1) }
        }
        return id
    }

    fun deleteJob(id: Long) = update { d ->
        // a site linked to this job keeps its costs and stands on its own, with the job's address written in
        val job = d.job(id)
        d.copy(jobs = d.jobs.filterNot { it.id == id }, sizes = d.sizes.filterNot { it.jobId == id },
            sites = d.sites.map { if (it.jobId == id) it.copy(jobId = 0, name = it.name.ifBlank { job?.let { j -> siteName(j) } ?: "" }) else it })
    }

    /** a short name for a job: "মিরপুর ১০, রোড ১০, বাসা ১২" */
    fun siteName(j: Job) = listOfNotNull(j.area.takeIf { it.isNotBlank() }, j.road.takeIf { it.isNotBlank() }?.let { "রোড $it" },
        j.holding.takeIf { it.isNotBlank() }?.let { "বাসা $it" }, j.buildingName.takeIf { it.isNotBlank() }).joinToString(", ")

    /** adds a sub-tab to a job (ignored when the name is empty or already there) */
    fun addPart(jobId: Long, name: String) = update { d ->
        val n = name.trim()
        d.copy(jobs = d.jobs.map { if (it.id == jobId && n.isNotEmpty() && n !in it.parts) it.copy(parts = it.parts + n) else it })
    }

    /** renames a sub-tab; its sizes move with it */
    fun renamePart(jobId: Long, old: String, new: String) = update { d ->
        val n = new.trim()
        val job = d.job(jobId)
        if (n.isEmpty() || job == null || n == old || n in job.parts) d
        else d.copy(jobs = d.jobs.map { if (it.id == jobId) it.copy(parts = it.parts.map { p -> if (p == old) n else p }) else it },
            sizes = d.sizes.map { if (it.jobId == jobId && it.part == old) it.copy(part = n) else it })
    }

    /** removes a sub-tab and its sizes */
    fun deletePart(jobId: Long, name: String) = update { d ->
        d.copy(jobs = d.jobs.map { if (it.id == jobId) it.copy(parts = it.parts - name) else it },
            sizes = d.sizes.filterNot { it.jobId == jobId && it.part == name })
    }

    fun saveSize(s: Size) = update { d ->
        if (s.id > 0 && d.sizes.any { it.id == s.id }) d.copy(sizes = d.sizes.map { if (it.id == s.id) s else it })
        else d.copy(sizes = d.sizes + s.copy(id = d.nextId), nextId = d.nextId + 1)
    }

    /** a new mason (id 0) or a changed one; returns its id */
    fun saveMistri(m: Mistri): Long {
        var id = m.id
        update { d ->
            if (id > 0 && d.mistris.any { it.id == id }) d.copy(mistris = d.mistris.map { if (it.id == id) m else it })
            else { id = d.nextId; d.copy(mistris = d.mistris + m.copy(id = id, createdAt = System.currentTimeMillis()), nextId = id + 1) }
        }
        return id
    }

    fun deleteMistri(id: Long) = update { d -> d.copy(mistris = d.mistris.filterNot { it.id == id }, days = d.days.filterNot { it.mistriId == id }) }

    /**
     * The wage changes from [from] on (earlier days keep theirs). Setting it back to what it already was
     * removes the change.
     */
    fun setRateFrom(mistriId: Long, from: java.time.LocalDate, rate: Long) = update { d ->
        d.copy(mistris = d.mistris.map { m ->
            if (m.id != mistriId) m else {
                val without = m.copy(rateFrom = m.rateFrom - from)
                if (without.rateOn(from) == rate) without else without.copy(rateFrom = without.rateFrom + (from to rate))
            }
        })
    }

    fun closeMistri(id: Long, day: java.time.LocalDate?) = update { d -> d.copy(mistris = d.mistris.map { if (it.id == id) it.copy(closedOn = day) else it }) }

    /** one cell of the sheet changed: the day is written, or removed when it holds nothing */
    fun setCell(mistriId: Long, date: java.time.LocalDate, present: Boolean?, given: Long) = update { d ->
        val old = d.days.firstOrNull { it.mistriId == mistriId && it.date == date }
        val rest = d.days.filterNot { it.mistriId == mistriId && it.date == date }
        if (present == null && given == 0L) d.copy(days = rest)
        else d.copy(days = rest + MistriDay(old?.id ?: d.nextId, mistriId, date, present, given), nextId = if (old == null) d.nextId + 1 else d.nextId)
    }

    /** writes one day of a mason; the same date written again replaces it */
    fun saveDay(day: MistriDay) = update { d ->
        val rest = d.days.filterNot { it.id == day.id || (it.mistriId == day.mistriId && it.date == day.date) }
        val id = if (day.id > 0) day.id else d.nextId
        d.copy(days = rest + day.copy(id = id), nextId = if (day.id > 0) d.nextId else d.nextId + 1)
    }

    fun deleteDay(id: Long) = update { d -> d.copy(days = d.days.filterNot { it.id == id }) }

    /** a new site (id 0) or a changed one; returns its id */
    fun saveSite(site: Site): Long {
        var id = site.id
        update { d ->
            if (id > 0 && d.sites.any { it.id == id }) d.copy(sites = d.sites.map { if (it.id == id) site else it })
            else { id = d.nextId; d.copy(sites = d.sites + site.copy(id = id, createdAt = System.currentTimeMillis()), nextId = id + 1) }
        }
        return id
    }

    fun deleteSite(id: Long) = update { d -> d.copy(sites = d.sites.filterNot { it.id == id }, costs = d.costs.filterNot { it.siteId == id }) }

    fun saveCost(c: Cost) = update { d ->
        if (c.id > 0 && d.costs.any { it.id == c.id }) d.copy(costs = d.costs.map { if (it.id == c.id) c else it })
        else d.copy(costs = d.costs + c.copy(id = d.nextId), nextId = d.nextId + 1)
    }

    fun deleteCost(id: Long) = update { d -> d.copy(costs = d.costs.filterNot { it.id == id }) }

    fun saveExpense(e: Expense) = update { d ->
        if (e.id > 0 && d.expenses.any { it.id == e.id }) d.copy(expenses = d.expenses.map { if (it.id == e.id) e else it })
        else d.copy(expenses = d.expenses + e.copy(id = d.nextId), nextId = d.nextId + 1)
    }

    fun deleteExpense(id: Long) = update { d -> d.copy(expenses = d.expenses.filterNot { it.id == id }) }

    fun setExpenseReminder(time: java.time.LocalTime?) = update { d -> d.copy(expenseReminder = time) }

    fun setHaziraReminder(time: java.time.LocalTime?) = update { d -> d.copy(haziraReminder = time) }

    fun deleteSize(id: Long) = update { d -> d.copy(sizes = d.sizes.filterNot { it.id == id }) }
}
