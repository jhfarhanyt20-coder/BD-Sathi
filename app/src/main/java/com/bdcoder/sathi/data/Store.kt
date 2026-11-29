package com.bdcoder.sathi.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

/** Everything the app knows, kept in one JSON file on the phone (nothing goes online). */
data class SathiData(
    val profiles: List<Profile> = emptyList(),
    val medicines: List<Medicine> = emptyList(),
    val logs: List<DoseLog> = emptyList(),
    val voiceOn: Boolean = true,
    val bangla: Boolean = true,
    val nextId: Long = 1,
    /** text-to-speech speed: 0.6 (slow) .. 1.2 */
    val speechRate: Float = 0.85f,
) {
    fun profile(id: Long) = profiles.firstOrNull { it.id == id }
    fun medicine(id: Long) = medicines.firstOrNull { it.id == id }
    fun log(medicineId: Long, date: LocalDate, time: LocalTime) =
        logs.lastOrNull { it.medicineId == medicineId && it.date == date && it.time == time }

    fun toJson(): JSONObject = JSONObject()
        .put("version", 1)
        .put("profiles", JSONArray(profiles.map { it.toJson() }))
        .put("medicines", JSONArray(medicines.map { it.toJson() }))
        .put("logs", JSONArray(logs.map { it.toJson() }))
        .put("voiceOn", voiceOn).put("bangla", bangla).put("nextId", nextId)
        .put("speechRate", speechRate.toDouble())

    companion object {
        fun from(o: JSONObject): SathiData {
            fun <T> list(key: String, f: (JSONObject) -> T): List<T> {
                val a = o.optJSONArray(key) ?: return emptyList()
                return (0 until a.length()).mapNotNull { runCatching { f(a.getJSONObject(it)) }.getOrNull() }
            }
            return SathiData(
                profiles = list("profiles", Profile::from),
                medicines = list("medicines", Medicine::from),
                logs = list("logs", DoseLog::from),
                voiceOn = o.optBoolean("voiceOn", true),
                bangla = o.optBoolean("bangla", true),
                nextId = o.optLong("nextId", 1),
                speechRate = o.optDouble("speechRate", 0.85).toFloat().coerceIn(0.5f, 1.3f),
            )
        }
    }
}

object Store {
    private const val FILE = "sathi.json"
    /** history older than this is dropped so the file stays small */
    private const val KEEP_DAYS = 120L

    private val lock = Any()
    private lateinit var file: File
    private val _data = MutableStateFlow(SathiData())
    val data: StateFlow<SathiData> get() = _data

    fun init(context: Context): Unit = synchronized(lock) {
        if (::file.isInitialized) return
        file = File(context.filesDir, FILE)
        _data.value = read()
        if (_data.value.profiles.isEmpty()) {
            // first start: one profile for the phone's owner
            update { it.copy(profiles = listOf(Profile(it.nextId, "নিজে")), nextId = it.nextId + 1) }
        }
    }

    val current: SathiData get() = _data.value

    private fun parse(f: File): SathiData? =
        if (f.isFile) runCatching { SathiData.from(JSONObject(f.readText())) }.getOrNull() else null

    private fun read(): SathiData {
        if (!file.isFile) return parse(File(file.parentFile, "$FILE.tmp")) ?: SathiData()
        parse(file)?.let { return it }
        // broken main file: keep a copy, then use the last good write if there is one
        runCatching { file.copyTo(File(file.parentFile, "$FILE.broken"), overwrite = true) }
        return parse(File(file.parentFile, "$FILE.tmp")) ?: SathiData()
    }

    /** Changes the data and saves it right away (written to a temp file, then swapped in). */
    fun update(change: (SathiData) -> SathiData): SathiData = synchronized(lock) {
        val cutoff = LocalDate.now().minusDays(KEEP_DAYS)
        val next = change(_data.value).let { d -> d.copy(logs = d.logs.filter { it.date.isAfter(cutoff) }) }
        // the app keeps working even if the phone storage is full; it saves again next time
        runCatching {
            val tmp = File(file.parentFile, "$FILE.tmp")
            java.io.FileOutputStream(tmp).use { out ->
                out.write(next.toJson().toString().toByteArray())
                out.fd.sync()
            }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
        _data.value = next
        next
    }

    fun newId(): Long = synchronized(lock) {
        val id = _data.value.nextId
        update { it.copy(nextId = id + 1) }
        id
    }
}
