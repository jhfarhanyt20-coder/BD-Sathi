package com.bdcoder.sathi.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Real JPEG files through the real photo code (Robolectric's native graphics). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PhotosTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun jpeg(w: Int, h: Int): Uri {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
        val f = File(context.cacheDir, "in_${w}x$h.jpg")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return Uri.fromFile(f)
    }

    @Test fun bigCameraPhotoIsSavedSmaller() {
        val name = Photos.save(context, jpeg(4000, 3000), 7)
        assertNotNull("a normal photo must be accepted: " + Photos.lastError?.let { it.toString() + " " + it.stackTrace.take(4).joinToString() }, name)
        val saved = Photos.file(context, name!!)
        assertTrue(saved.isFile && saved.length() > 0)
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(saved.path, b)
        assertTrue("shrunk, got ${b.outWidth}x${b.outHeight}", maxOf(b.outWidth, b.outHeight) in 1000..2400)
        assertNotNull(Photos.load(context, name))
    }

    @Test fun smallGalleryPictureIsKept() {
        val name = Photos.save(context, jpeg(800, 600), 8)
        assertNotNull(name)
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(Photos.file(context, name!!).path, b)
        assertEquals(800, b.outWidth)
    }

    @Test fun notAPictureIsRefused() {
        val f = File(context.cacheDir, "notes.txt").apply { writeText("hello") }
        assertNull(Photos.save(context, Uri.fromFile(f), 9))
    }
}
