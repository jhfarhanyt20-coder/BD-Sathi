package com.bdcoder.sathi

import com.bdcoder.sathi.data.Food
import com.bdcoder.sathi.data.Store
import java.time.LocalTime

/** Bangla first, English on request (Settings). */
object L {
    val bn: Boolean get() = Store.current.bangla

    fun t(bangla: String, english: String) = if (bn) bangla else english

    private const val BN_DIGITS = "০১২৩৪৫৬৭৮৯"

    fun digits(text: String, bangla: Boolean = bn): String =
        if (!bangla) text else text.map { c -> if (c in '0'..'9') BN_DIGITS[c - '0'] else c }.joinToString("")

    /** 08:00 -> "সকাল ৮:০০", 21:30 -> "রাত ৯:৩০" */
    fun time(time: LocalTime, bangla: Boolean = bn): String {
        val h12 = (time.hour % 12).let { if (it == 0) 12 else it }
        val clock = "%d:%02d".format(h12, time.minute)
        if (!bangla) return clock + if (time.hour < 12) " AM" else " PM"
        val part = when (time.hour) {
            in 4..11 -> "সকাল"
            in 12..15 -> "দুপুর"
            in 16..17 -> "বিকাল"
            in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        return "$part ${digits(clock, true)}"
    }

    fun food(food: Food, bangla: Boolean = bn): String = when (food) {
        Food.BEFORE -> if (bangla) "খাওয়ার আগে" else "Before food"
        Food.AFTER -> if (bangla) "খাওয়ার পরে" else "After food"
        Food.ANY -> ""
    }

    /** What the phone says at the reminder. The owner's own profile is "নিজে". */
    fun speech(person: String, medicine: String, dose: String, food: Food, bangla: Boolean): String {
        val self = person.isBlank() || person == "নিজে" || person.equals("me", true)
        val parts = mutableListOf<String>()
        if (bangla) {
            parts += (if (self) "" else "$person, ") + "এখন $medicine খাওয়ার সময়।"
            if (dose.isNotBlank()) parts += "$dose।"
            food(food, true).takeIf { it.isNotBlank() }?.let { parts += "$it।" }
        } else {
            parts += (if (self) "" else "$person, ") + "it is time for $medicine."
            if (dose.isNotBlank()) parts += "$dose."
            food(food, false).takeIf { it.isNotBlank() }?.let { parts += "$it." }
        }
        return parts.joinToString(" ")
    }
}
