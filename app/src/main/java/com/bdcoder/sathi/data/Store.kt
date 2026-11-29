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
    /** the first-run guide was finished or skipped */
    val setupDone: Boolean = false,
    /** light colours instead of the dark default */
    val lightTheme: Boolean = false,
    /** all text a size bigger, for weak eyes */
    val bigText: Boolean = false,
    /** optional app lock: salted SHA-256 of the PIN, "" = no lock */
    val pinHash: String = "",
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
        .put("setupDone", setupDone).put("lightTheme", lightTheme).put("bigText", bigText).put("pinHash", pinHash)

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
                setupDone = o.optBoolean("setupDone"),
                lightTheme = o.optBoolean("lightTheme"),
                bigText = o.optBoolean("bigText"),
                pinHash = o.optString("pinHash"),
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
        // device-protected storage: readable right after a restart, before the phone is unlocked,
        // so the morning reminder still rings when the phone restarted at night
        val safe = context.createDeviceProtectedStorageContext()
        file = File(safe.filesDir, FILE)
        moveFromOldPlace(context, safe)
        _data.value = read()
        // locked right after a restart and the old file not moved yet: wait, never write over it
        if (!unlocked(context) && !file.isFile) return
        if (_data.value.profiles.isEmpty()) {
            // first start: one profile for the phone's owner
            update { it.copy(profiles = listOf(Profile(it.nextId, "নিজে")), nextId = it.nextId + 1) }
        }
    }

    val current: SathiData get() = _data.value

    /** tests only: forget the loaded file so the next init starts fresh */
    @androidx.annotation.VisibleForTesting
    internal fun resetForTest() = synchronized(lock) {
        if (::file.isInitialized) file.parentFile?.listFiles()?.forEach { if (it.name.startsWith(FILE)) it.delete() }
        _data.value = SathiData()
        fileReset()
    }

    private fun fileReset() {
        val f = Store::class.java.getDeclaredField("file")
        f.isAccessible = true
        f.set(this, null)
    }

    /** Versions up to 0.1.5 kept the file in normal storage: move it once (needs the phone unlocked). */
    private fun unlocked(context: Context) =
        context.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked != false

    /** After the first unlock: move the old file if it is still there and load it. */
    fun afterUnlock(context: Context): Unit = synchronized(lock) {
        if (!::file.isInitialized) return init(context)
        val old = File(context.filesDir, FILE)
        if (!old.isFile) return
        if (!file.isFile || current.medicines.isEmpty()) {
            runCatching { old.copyTo(file, overwrite = true); old.delete() }
            _data.value = read()
            if (_data.value.profiles.isEmpty()) {
                update { it.copy(profiles = listOf(Profile(it.nextId, "নিজে")), nextId = it.nextId + 1) }
            }
        }
    }

    private fun moveFromOldPlace(context: Context, safe: Context) {
        if (!unlocked(context) || file.isFile) return
        for (name in listOf(FILE, "$FILE.tmp")) {
            val old = File(context.filesDir, name)
            if (old.isFile) runCatching {
                old.copyTo(File(safe.filesDir, name), overwrite = true)
                old.delete()
            }
        }
    }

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
