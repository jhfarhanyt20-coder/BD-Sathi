package com.bdcoder.sathi.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime

/** Who takes the medicine: "আব্বা", "আম্মা", "নিজে"... */
data class Profile(
    val id: Long,
    val name: String,
    /** a message recorded in a family member's own voice, played at the reminder */
    val voiceFile: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("name", name)
        .put("voiceFile", voiceFile ?: JSONObject.NULL)

    companion object {
        fun from(o: JSONObject) = Profile(o.getLong("id"), o.optString("name"),
            o.optString("voiceFile").takeIf { it.isNotBlank() && !o.isNull("voiceFile") })

        /** ready-made names, so nobody has to type */
        val RELATIONS = listOf("আব্বু", "আম্মু", "দাদা", "দাদি", "নানা", "নানি", "চাচা", "চাচি",
            "মামা", "মামি", "ফুফু", "খালা", "ভাই", "বোন", "ভাইয়া", "আপু")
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
    /** photo of the medicine strip or box (file name in the app's photos folder) */
    val photo: String? = null,
    /** when it was added (epoch ms); doses before that are not "missed" */
    val createdAt: Long = 0,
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
        .put("photo", photo ?: JSONObject.NULL).put("createdAt", createdAt)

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
                photo = o.optString("photo").takeIf { it.isNotBlank() && !o.isNull("photo") },
                createdAt = o.optLong("createdAt"),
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
    /** tablets taken off the stock by this dose (given back exactly on undo) */
    val used: Int = 0,
) {
    fun toJson(): JSONObject = JSONObject().put("m", medicineId).put("d", date.toString())
        .put("t", time.toString()).put("s", status.name).put("at", at).put("u", used)

    companion object {
        fun from(o: JSONObject) = DoseLog(
            o.getLong("m"), LocalDate.parse(o.getString("d")), LocalTime.parse(o.getString("t")),
            runCatching { DoseStatus.valueOf(o.getString("s")) }.getOrDefault(DoseStatus.TAKEN),
            o.optLong("at"),
            o.optInt("u"),
        )
    }
}
