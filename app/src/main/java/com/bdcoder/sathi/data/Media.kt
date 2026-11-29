package com.bdcoder.sathi.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import java.io.File

/** Medicine photos: kept small, inside the app (nothing leaves the phone). */
object Photos {
    private fun dir(context: Context) = File(context.filesDir, "photos").apply { mkdirs() }

    fun file(context: Context, name: String) = File(dir(context), name)

    /** A temporary file the camera writes into. */
    fun cameraTarget(context: Context): File = File(dir(context), "camera.jpg")

    /**
     * Copies a picked or taken picture into the app, turned upright and at most about 1200 px.
     * Slow on big camera photos: always call it off the main thread. The file is read as a
     * stream (never whole into memory), so even a 50 MP photo works on a phone with little RAM.
     */
    fun save(context: Context, source: Uri, id: Long): String? = runCatching {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        // with inJustDecodeBounds the decoder returns null on purpose and only fills in the size
        val stream = cr.openInputStream(source) ?: return null
        stream.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1200) sample *= 2
        var bmp = cr.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = runCatching {
            val orientation = cr.openInputStream(source)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
            } ?: 1
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }.getOrDefault(0f)
        if (rotation != 0f) {
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
        }
        val name = "med_${id}_${System.currentTimeMillis()}.jpg"
        file(context, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        bmp.recycle()
        name
    }.onFailure { lastError = it }.getOrNull() // also catches running out of memory: the user simply picks again

    /** why the last [save] failed (shown in tests and crash reports) */
    @Volatile var lastError: Throwable? = null

    fun load(context: Context, name: String?, maxSide: Int = 600): Bitmap? {
        if (name.isNullOrBlank()) return null
        val f = file(context, name)
        if (!f.isFile) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    fun delete(context: Context, name: String?) {
        if (!name.isNullOrBlank()) runCatching { file(context, name).delete() }
    }

    /** Removes photos no medicine uses any more (older than a day, so an open form keeps its pick). */
    fun cleanup(context: Context, used: Set<String>) = removeUnused(dir(context), used)
}

internal fun removeUnused(dir: File, used: Set<String>) {
    val dayAgo = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
    dir.listFiles()?.forEach { f -> if (f.name !in used && f.lastModified() < dayAgo) runCatching { f.delete() } }
}

/** Short messages recorded in a family member's own voice. */
object VoiceClips {
    const val MAX_MS = 8_000

    private fun dir(context: Context) = File(context.filesDir, "voices").apply { mkdirs() }

    fun file(context: Context, name: String) = File(dir(context), name)

    fun newName(profileId: Long) = "voice_${profileId}_${System.currentTimeMillis()}.m4a"

    fun recorder(context: Context, target: File): MediaRecorder {
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioEncodingBitRate(96_000)
        r.setAudioSamplingRate(44_100)
        r.setMaxDuration(MAX_MS)
        r.setOutputFile(target.path)
        return r
    }

    fun delete(context: Context, name: String?) {
        if (!name.isNullOrBlank()) runCatching { file(context, name).delete() }
    }

    fun cleanup(context: Context, used: Set<String>) = removeUnused(dir(context), used)
}
