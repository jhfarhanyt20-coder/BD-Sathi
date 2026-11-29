package com.bdcoder.sathi.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StoreBackupTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val safeDir get() = context.createDeviceProtectedStorageContext().filesDir

    private fun sample() = SathiData(
        profiles = listOf(Profile(1, "আব্বু", "voice_1_5.m4a")),
        medicines = listOf(Medicine(id = 2, profileId = 1, name = "Napa", dose = "১টা", times = listOf(LocalTime.of(8, 0)),
            startDate = LocalDate.of(2026, 11, 1), photo = "med_2_9.jpg")),
        nextId = 3,
    )

    @Before fun clean() {
        Store.resetForTest()
        File(context.filesDir, "sathi.json").delete()
        File(safeDir, "sathi.json").delete()
    }

    @After fun after() = Store.resetForTest()

    @Test fun oldListIsMovedToRestartSafeStorage() {
        File(context.filesDir, "sathi.json").writeText(sample().toJson().toString())
        Store.init(context)
        assertEquals("Napa", Store.current.medicines.single().name)
        assertTrue(File(safeDir, "sathi.json").isFile)
        assertFalse(File(context.filesDir, "sathi.json").isFile)
    }

    @Test fun firstStartHasOnePerson() {
        Store.init(context)
        assertEquals(listOf("নিজে"), Store.current.profiles.map { it.name })
    }

    @Test fun backupAndRestoreBringEverythingBack() {
        Store.init(context)
        Store.update { sample() }
        Photos.file(context, "med_2_9.jpg").writeBytes(byteArrayOf(1, 2, 3))
        VoiceClips.file(context, "voice_1_5.m4a").writeBytes(byteArrayOf(4, 5))
        val zip = File(context.cacheDir, "backup.zip")
        assertEquals(2, Backup.export(context, Uri.fromFile(zip)))

        // a "new phone": nothing there
        Store.update { SathiData(profiles = listOf(Profile(9, "নিজে"))) }
        Photos.file(context, "med_2_9.jpg").delete()
        VoiceClips.file(context, "voice_1_5.m4a").delete()

        val c = Backup.read(context, Uri.fromFile(zip))
        assertNotNull(c)
        Backup.restore(context, c!!)
        assertEquals(sample(), Store.current)
        assertTrue(Photos.file(context, "med_2_9.jpg").readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        assertTrue(VoiceClips.file(context, "voice_1_5.m4a").readBytes().contentEquals(byteArrayOf(4, 5)))
    }

    @Test fun otherFilesAreRefused() {
        val notZip = File(context.cacheDir, "notes.zip").apply { writeText("hello") }
        assertNull(Backup.read(context, Uri.fromFile(notZip)))
        // a zip trying to write outside the app folders is ignored
        val evil = File(context.cacheDir, "evil.zip")
        ZipOutputStream(evil.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("sathi.json")); z.write(sample().toJson().toString().toByteArray()); z.closeEntry()
            z.putNextEntry(ZipEntry("photos/../../shared_prefs/x.xml")); z.write(byteArrayOf(1)); z.closeEntry()
        }
        val c = Backup.read(context, Uri.fromFile(evil))!!
        assertTrue(c.files.isEmpty())
    }
}
