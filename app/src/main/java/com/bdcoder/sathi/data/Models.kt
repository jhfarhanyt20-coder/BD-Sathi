package com.bdcoder.sathi.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** Who takes the medicine: "আব্বা", "আম্মা", "নিজে"... */
data class Profile(val id: Long, val name: String) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name)

    companion object {
        fun from(o: JSONObject) = Profile(o.getLong("id"), o.optString("name"))
    }
}

enum class Food { BEFORE, AFTER, ANY }

data class Medicine(
    val id: Long,
    val profileId: Long,
    val name: String,
    /** what to take each time, as the user wrote it: "১টা", "১/২ চামচ" */
    val dose: String,
    /** reminder times of the day */
    val times: List<LocalTime>,
    val food: Food = Food.ANY,
    val startDate: LocalDate,
    /** 0 = no end (ongoing) */
    val days: Int = 0,
    /** tablets (or doses) left; null = not tracked */
    val stock: Int? = null,
    /** how many come off the stock each time it is taken */
    val perTake: Int = 1,
    val active: Boolean = true,
    /** the "buy soon" note was already shown for the current stock */
    val lowStockWarned: Boolean = false,
) {
    /** last day of the course, or null when it has no end */
    val endDate: LocalDate? get() = if (days > 0) startDate.plusDays(days - 1L) else null

    fun runsOn(date: LocalDate): Boolean =
        active && !date.isBefore(startDate) && (endDate == null || !date.isAfter(endDate))

    /** enough for about three more days or less */
    val lowStock: Boolean
        get() = stock != null && stock <= (times.size.coerceAtLeast(1) * perTake * 3)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("profileId", profileId).put("name", name).put("dose", dose)
        .put("times", JSONArray(times.map { it.toString() }))
        .put("food", food.name).put("startDate", startDate.toString()).put("days", days)
        .put("stock", stock ?: JSONObject.NULL).put("perTake", perTake).put("active", active)
        .put("lowStockWarned", lowStockWarned)

    companion object {
        fun from(o: JSONObject): Medicine {
            val times = o.optJSONArray("times") ?: JSONArray()
            return Medicine(
                id = o.getLong("id"),
                profileId = o.optLong("profileId"),
                name = o.optString("name"),
                dose = o.optString("dose"),
                times = (0 until times.length()).mapNotNull {
                    runCatching { LocalTime.parse(times.getString(it)) }.getOrNull()
                }.sorted(),
                food = runCatching { Food.valueOf(o.optString("food")) }.getOrDefault(Food.ANY),
                startDate = runCatching { LocalDate.parse(o.optString("startDate")) }.getOrDefault(LocalDate.now()),
                days = o.optInt("days"),
                stock = if (o.isNull("stock") || !o.has("stock")) null else o.optInt("stock"),
                perTake = o.optInt("perTake", 1).coerceAtLeast(1),
                active = o.optBoolean("active", true),
                lowStockWarned = o.optBoolean("lowStockWarned"),
            )
        }
    }
}

enum class DoseStatus { TAKEN, SKIPPED }

/** What happened to one reminder: medicine, day and time of the dose. */
data class DoseLog(
    val medicineId: Long,
    val date: LocalDate,
    val time: LocalTime,
    val status: DoseStatus,
    val at: Long,
) {
    fun toJson(): JSONObject = JSONObject().put("m", medicineId).put("d", date.toString())
        .put("t", time.toString()).put("s", status.name).put("at", at)

    companion object {
        fun from(o: JSONObject) = DoseLog(
            o.getLong("m"), LocalDate.parse(o.getString("d")), LocalTime.parse(o.getString("t")),
            runCatching { DoseStatus.valueOf(o.getString("s")) }.getOrDefault(DoseStatus.TAKEN),
            o.optLong("at"),
        )
    }
}
