package com.bdcoder.sathi.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * One backup file (.zip) with everything: the medicine list and history, the medicine photos
 * and the recorded voices. The user keeps it wherever they like (Drive, WhatsApp, a computer)
 * and restores it on a new phone. Nothing is uploaded by the app.
 */
object Backup {
    private const val DATA = "sathi.json"
    /** the accounts (হিসাব); older backups do not have it */
    private const val HISAB = "hisab.json"
    private const val MAX_FILE = 30L * 1024 * 1024
    private val SAFE_NAME = Regex("^[A-Za-z0-9_.-]{1,120}$")

    fun suggestedName(): String = "BD-Sathi-backup-${java.time.LocalDate.now()}.zip"

    /** Writes the backup into [target]. Returns how many photos and voices went in, or null on failure. */
    fun export(context: Context, target: Uri): Int? = runCatching {
        val data = Store.current
        var files = 0
        context.contentResolver.openOutputStream(target, "w")?.use { raw ->
            ZipOutputStream(raw.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(DATA))
                zip.write(data.toJson().toString(2).toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(HISAB))
                zip.write(HisabStore.current.toJson().toString(2).toByteArray())
                zip.closeEntry()
                val photos = data.medicines.mapNotNull { it.photo }.toSet()
                val voices = data.profiles.mapNotNull { it.voiceFile }.toSet()
                for ((folder, names, fileOf) in listOf(
                    Triple("photos", photos) { n: String -> Photos.file(context, n) },
                    Triple("voices", voices) { n: String -> VoiceClips.file(context, n) },
                )) {
                    for (n in names) {
                        val f = fileOf(n)
                        if (!f.isFile) continue
                        zip.putNextEntry(ZipEntry("$folder/$n"))
                        f.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                        files++
                    }
                }
            }
        } ?: return null
        files
    }.getOrNull()

    /** What a backup file holds, read without changing anything. */
    data class Contents(val data: SathiData, val files: Map<String, ByteArray>, val hisab: HisabData? = null)

    fun read(context: Context, source: Uri): Contents? = runCatching {
        var data: SathiData? = null
        var hisab: HisabData? = null
        val files = mutableMapOf<String, ByteArray>()
        context.contentResolver.openInputStream(source)?.use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.isDirectory) continue
                    val bytes = readLimited(zip) ?: return null
                    when {
                        e.name == DATA -> data = SathiData.from(JSONObject(String(bytes)))
                        e.name == HISAB -> hisab = HisabData.from(JSONObject(String(bytes)))
                        // only plain file names inside photos/ and voices/ (never a path outside the app)
                        (e.name.startsWith("photos/") || e.name.startsWith("voices/")) &&
                            SAFE_NAME.matches(e.name.substringAfter('/')) -> files[e.name] = bytes
                    }
                }
            }
        }
        data?.let { Contents(it, files, hisab) }
    }.getOrNull()

    private fun readLimited(zip: ZipInputStream): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            total += n
            if (total > MAX_FILE) return null
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** Replaces everything on this phone with the backup. */
    fun restore(context: Context, contents: Contents) {
        for ((path, bytes) in contents.files) {
            val name = path.substringAfter('/')
            val f: File = if (path.startsWith("photos/")) Photos.file(context, name) else VoiceClips.file(context, name)
            runCatching { f.writeBytes(bytes) }
        }
        Store.update { contents.data }
        // an old backup without accounts leaves this phone's accounts as they are
        contents.hisab?.let { h -> HisabStore.update { h } }
    }
}
