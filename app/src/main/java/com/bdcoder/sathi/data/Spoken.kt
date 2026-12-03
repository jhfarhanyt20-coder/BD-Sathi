package com.bdcoder.sathi.data

import java.time.LocalDate

/**
 * Understands a short spoken sentence for a worker's day, as the phone's own free speech
 * typing writes it: "আজ হাজির, পাঁচশো টাকা নিলাম", "গতকাল আসেনি", "আধা দিন, ১০০০ টাকা নিছে".
 * Plain text maths only (unit-tested); what it understood is always shown before saving.
 */
object Spoken {
    enum class Attendance { PRESENT, HALF, ABSENT }

    data class Day(val date: LocalDate, val attendance: Attendance?, val taken: Long?)

    private val UNITS = mapOf(
        "এক" to 1, "দুই" to 2, "দু" to 2, "তিন" to 3, "চার" to 4, "পাঁচ" to 5, "পাচ" to 5, "ছয়" to 6, "ছয়" to 6, "ছয়" to 6, "ছ" to 6,
        "সাত" to 7, "আট" to 8, "নয়" to 9, "নয়" to 9, "দশ" to 10, "এগারো" to 11, "বারো" to 12, "তেরো" to 13, "চৌদ্দ" to 14,
        "পনেরো" to 15, "ষোলো" to 16, "ষোল" to 16, "সতেরো" to 17, "আঠারো" to 18, "উনিশ" to 19, "বিশ" to 20, "কুড়ি" to 20,
        "পঁচিশ" to 25, "ত্রিশ" to 30, "তিরিশ" to 30, "চল্লিশ" to 40, "পঞ্চাশ" to 50, "ষাট" to 60, "সত্তর" to 70,
        "আশি" to 80, "নব্বই" to 90,
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5, "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9,
        "ten" to 10, "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
    )
    private val HALVES = mapOf("দেড়" to 1.5, "দেড়" to 1.5, "আড়াই" to 2.5, "আড়াই" to 2.5)
    private val HUNDRED = listOf("শো", "শ", "শত", "হান্ড্রেড", "hundred")
    private val THOUSAND = listOf("হাজার", "thousand")
    private val PLUS_HALF = listOf("সাড়ে", "সাড়ে")

    private const val BN = "০১২৩৪৫৬৭৮৯"
    private fun ascii(t: String) = t.map { c -> BN.indexOf(c).let { i -> if (i >= 0) '0' + i else c } }.joinToString("")

    /** words in the sentence, without punctuation and "টাকা" */
    private fun words(text: String) = ascii(text.lowercase()).replace(Regex("[,।.!?;:]"), " ")
        .replace("টাকা", " ").replace("taka", " ").replace("tk", " ").split(Regex("\\s+")).filter { it.isNotBlank() }

    /** The amount of money said, in paisa: "পাঁচশো" 50000, "দেড় হাজার" 150000, "৫০০" 50000. null when none. */
    fun money(text: String): Long? {
        var total = 0.0
        var current = 0.0
        var half = false
        var found = false
        for (w in words(text)) {
            val number = w.toDoubleOrNull()
            when {
                number != null -> { current += number; found = true }
                w in PLUS_HALF -> half = true
                w in HALVES -> { current += HALVES.getValue(w); found = true }
                w in UNITS -> { current += UNITS.getValue(w) + if (half) 0.5 else 0.0; half = false; found = true }
                w in HUNDRED -> { total += (if (current == 0.0) 1.0 else current) * 100; current = 0.0 }
                w in THOUSAND -> { total += (if (current == 0.0) 1.0 else current) * 1000; current = 0.0; found = true }
                else -> {
                    // "পাঁচশো", "দেড়শো", "সাড়েতিনশো": a number word with "শো" stuck on
                    val stem = HUNDRED.filter { w.endsWith(it) }.maxByOrNull { it.length }?.let { w.removeSuffix(it) }
                    val base = stem?.let { st -> UNITS[st]?.toDouble() ?: HALVES[st] ?: st.toDoubleOrNull() }
                    if (base != null) {
                        total += (base + if (half) 0.5 else 0.0) * 100; half = false; found = true
                    }
                }
            }
        }
        total += current
        return if (found && total > 0) Math.round(total * 100) else null
    }

    private val ABSENT = listOf("আসেনি", "আসে নাই", "আসে নি", "যায়নি", "যায়নি", "যাইনি", "যাই নাই", "যায় নাই", "যায় নাই", "যাই নি",
        "অনুপস্থিত", "ছুটি", "কামাই", "absent", "leave")
    private val HALF = listOf("আধা", "অর্ধেক", "হাফ", "half")
    private val PRESENT = listOf("হাজির", "হাজিরা", "উপস্থিত", "কাজে গেছি", "কাজে গেছে", "কাজে গিয়েছি", "কাজে গিয়েছি", "কাজ করেছি",
        "কাজ করছে", "কাজ করছি", "present", "পি")

    /** What was said about one day. [today] decides "আজ" and "গতকাল". */
    fun day(text: String, today: LocalDate): Day {
        val t = " " + ascii(text.lowercase()).replace(Regex("[,।.!?;:]"), " ") + " "
        val date = when {
            Regex("\\s(পরশু|পরশুদিন)\\s").containsMatchIn(t) -> today.minusDays(2)
            Regex("\\s(গতকাল|গতকালকে|কাল|কালকে|yesterday)\\s").containsMatchIn(t) -> today.minusDays(1)
            else -> today
        }
        val hasWord = { list: List<String> -> list.any { w -> t.contains(" $w ") || (w.length > 2 && t.contains(w)) } }
        val negated = Regex("(হাজির|উপস্থিত|কাজে)\\S*\\s+(না|নাই|নি|হয়নি|হয়নি)\\s").containsMatchIn(t)
        val attendance = when {
            negated || hasWord(ABSENT) || Regex("\\s(এ|a)\\s").containsMatchIn(t) -> Attendance.ABSENT
            hasWord(HALF) -> Attendance.HALF
            hasWord(PRESENT) || Regex("\\s(p)\\s").containsMatchIn(t) -> Attendance.PRESENT
            else -> null
        }
        // "আধা দিন" is not money; numbers are only money when not about days
        val forMoney = text.replace(Regex("(আধা|অর্ধেক|হাফ|half)\\s*(দিন|day)"), " ")
        return Day(date, attendance, money(forMoney))
    }
}
