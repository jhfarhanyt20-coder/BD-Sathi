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
        val DEFAULT_PARTS = listOf("সিলিং", "দেওয়াল", "গ্রিল")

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

/** How a size is counted: length x width in square feet, or length only in running feet. */
enum class SizeKind { AREA, RUNNING }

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
) {
    /** square feet (AREA) or running feet (RUNNING) */
    val total: Double get() = Kaj.total(kind, length, width)

    fun toJson(): JSONObject = JSONObject().put("id", id).put("j", jobId).put("part", part).put("room", room)
        .put("kind", kind.name).put("l", length).put("w", width)

    companion object {
        fun from(o: JSONObject): Size {
            val kind = SizeKind.valueOf(o.getString("kind"))
            val l = o.getDouble("l"); val w = o.optDouble("w", 0.0)
            require(l > 0 && !l.isNaN() && (kind == SizeKind.RUNNING || (w > 0 && !w.isNaN())))
            return Size(o.getLong("id"), o.getLong("j"), o.optString("part"), o.optString("room"), kind, l,
                if (kind == SizeKind.AREA) w else 0.0)
        }
    }
}

data class KajData(val jobs: List<Job> = emptyList(), val sizes: List<Size> = emptyList(), val nextId: Long = 1) {
    fun job(id: Long) = jobs.firstOrNull { it.id == id }
    fun sizesOf(jobId: Long, part: String) = sizes.filter { it.jobId == jobId && it.part == part }

    fun toJson(): JSONObject = JSONObject().put("version", 1)
        .put("jobs", JSONArray(jobs.map { it.toJson() })).put("sizes", JSONArray(sizes.map { it.toJson() })).put("nextId", nextId)

    companion object {
        fun from(o: JSONObject): KajData {
            fun <T> list(key: String, f: (JSONObject) -> T): List<T> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { runCatching { f(a.getJSONObject(it)) }.getOrNull() }
            }
            val jobs = list("jobs", Job::from)
            val ids = jobs.map { it.id }.toSet()
            val sizes = list("sizes", Size::from).filter { it.jobId in ids }
            val max = (jobs.map { it.id } + sizes.map { it.id }).maxOrNull() ?: 0
            return KajData(jobs, sizes, maxOf(o.optLong("nextId", 1), max + 1))
        }
    }
}

/** Feet-and-inch maths and reading sizes as people type or say them. No Android parts (unit-tested). */
object Kaj {
    private const val BN = "০১২৩৪৫৬৭৮৯"
    private fun ascii(t: String) = t.map { c -> BN.indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")

    /** square feet for length x width (inches), or running feet for a length */
    fun total(kind: SizeKind, length: Double, width: Double): Double =
        if (kind == SizeKind.AREA) length * width / 144.0 else length / 12.0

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

    /** "৮৫.৫৭ স্কয়ার ফিট" / "৩২ রানিং ফিট" */
    fun totalText(kind: SizeKind, v: Double, bangla: Boolean) = number(v, bangla) +
        if (kind == SizeKind.AREA) (if (bangla) " স্কয়ার ফিট" else " sq ft") else (if (bangla) " রানিং ফিট" else " running ft")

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

    /** What was said or typed for one room: name, length and (for an area) width. */
    data class Heard(val room: String, val length: Double?, val width: Double?)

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

    fun deleteJob(id: Long) = update { d -> d.copy(jobs = d.jobs.filterNot { it.id == id }, sizes = d.sizes.filterNot { it.jobId == id }) }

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

    fun deleteSize(id: Long) = update { d -> d.copy(sizes = d.sizes.filterNot { it.id == id }) }
}
