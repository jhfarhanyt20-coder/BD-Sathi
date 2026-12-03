package com.bdcoder.sathi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.Photos
import com.bdcoder.sathi.data.Profile
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.data.VoiceClips
import kotlinx.coroutines.delay

/** Small medicine photo, or a pill icon when there is none. */
@Composable
fun Thumb(photo: String?, size: Int = 56) {
    val context = LocalContext.current
    val bmp by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, photo) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.load(context, photo, 240) }
    }
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(12.dp)).background(C.greenSoft), contentAlignment = Alignment.Center) {
        val shown = bmp
        if (shown != null) {
            Image(shown.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(size.dp))
        } else {
            Icon(Icons.Filled.Medication, contentDescription = null, tint = C.green, modifier = Modifier.size((size * 0.55).dp))
        }
    }
}

/**
 * Add or change a person: pick a relation with one tap (আব্বু, আম্মু, দাদা...) and,
 * if wanted, record a short message in your own voice that plays at every reminder.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDialog(profile: Profile?, close: () -> Unit, created: (Long) -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var name by remember { mutableStateOf(profile?.name ?: "") }
    var voice by remember { mutableStateOf(profile?.voiceFile) }
    var recording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var newFile by remember { mutableStateOf<String?>(null) }
    var seconds by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf("") }
    val player = remember { arrayOfNulls<MediaPlayer>(1) }

    fun stopRecording() {
        val r = recorder ?: return
        runCatching { r.stop() }
        runCatching { r.release() }
        recorder = null
        recording = false
        // a recording that failed to start leaves an empty file
        val f = newFile?.let { VoiceClips.file(context, it) }
        if (f != null && f.length() > 1000) voice = newFile else newFile?.let { VoiceClips.delete(context, it) }
    }

    fun startRecording() {
        val fileName = VoiceClips.newName(profile?.id ?: 0)
        try {
            val r = VoiceClips.recorder(context, VoiceClips.file(context, fileName))
            r.setOnInfoListener { _, what, _ -> if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) stopRecording() }
            r.prepare()
            r.start()
            recorder = r
            newFile = fileName
            seconds = 0
            recording = true
            message = ""
        } catch (_: Exception) {
            message = L.t("রেকর্ড শুরু করা গেল না", "Could not start recording")
        }
    }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startRecording() else message = L.t("মাইক্রোফোনের অনুমতি লাগবে", "Microphone permission is needed")
    }

    LaunchedEffect(recording) {
        while (recording) { delay(1000); seconds++ }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { recorder?.release() }
            runCatching { player[0]?.release() }
        }
    }

    fun play() {
        val f = voice?.let { VoiceClips.file(context, it) } ?: return
        runCatching { player[0]?.release() }
        player[0] = runCatching { MediaPlayer().apply { setDataSource(f.path); prepare(); start() } }.getOrNull()
    }

    fun save() {
        val n = name.trim()
        if (n.isEmpty()) { message = L.t("একটা নাম বেছে নিন বা লিখুন", "Pick or type a name"); return }
        if (recording) stopRecording()
        // an older recording that was replaced or removed
        if (profile?.voiceFile != null && profile.voiceFile != voice) VoiceClips.delete(context, profile.voiceFile)
        if (profile == null) {
            val id = Store.newId()
            Store.update { it.copy(profiles = it.profiles + Profile(id, n, voice)) }
            created(id)
        } else {
            Store.update { d -> d.copy(profiles = d.profiles.map { if (it.id == profile.id) it.copy(name = n, voiceFile = voice) else it }) }
        }
        close()
    }

    fun cancel() {
        if (recording) stopRecording()
        if (voice != profile?.voiceFile) VoiceClips.delete(context, voice)
        close()
    }

    AlertDialog(
        onDismissRequest = ::cancel,
        title = { Text(if (profile == null) L.t("কার ওষুধ?", "Whose medicine?") else L.t("বদলান", "Edit")) },
        text = {
            Column(Modifier.heightIn(max = dialogMax()).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf("নিজে") + Profile.RELATIONS).forEach { r ->
                        val on = name == r
                        Text(r, color = if (on) Color.White else C.text, fontSize = 16.sp,
                            modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) C.green else C.cardHigh)
                                .clickable { name = r }.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, singleLine = true,
                    label = { Text(L.t("অথবা নাম লিখুন", "Or type a name")) }, modifier = Modifier.fillMaxWidth())

                Text(L.t("নিজের কণ্ঠে মনে করান (ঐচ্ছিক)", "Remind in your own voice (optional)"),
                    color = C.text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(L.t("যেমন বলুন: \"আব্বু, ওষুধ খাওয়ার সময় হয়েছে, খেয়ে নিন।\" এরপর ফোন ওষুধের নাম বলবে।",
                    "Say for example: \"Dad, it's time for your medicine.\" Then the phone says the medicine name."),
                    color = C.muted, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (recording) {
                        SmallButton("⏹ " + L.t("থামান", "Stop") + " (${L.digits(seconds.toString())})", C.red) { stopRecording() }
                    } else {
                        SmallButton("🎤 " + if (voice == null) L.t("রেকর্ড", "Record") else L.t("আবার রেকর্ড", "Record again"), C.green) {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startRecording()
                            else askMic.launch(Manifest.permission.RECORD_AUDIO)
                        }
                        if (voice != null) {
                            SmallButton("▶ " + L.t("শুনুন", "Play"), C.cardHigh) { play() }
                            TextButton(onClick = {
                                // a new, unsaved recording is removed right away
                                if (voice != profile?.voiceFile) VoiceClips.delete(context, voice)
                                voice = null
                            }) { Text(L.t("মুছুন", "Delete"), color = C.muted) }
                        }
                    }
                }
                if (recording) Text(L.t("বলুন... (সর্বোচ্চ ৮ সেকেন্ড)", "Speak now... (up to 8 seconds)"), color = C.amber, fontSize = 15.sp)
                if (message.isNotEmpty()) Text(message, color = C.red, fontSize = 15.sp)
                if (profile != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text("🗑 " + L.t("${profile.name} কে মুছে ফেলুন", "Delete ${profile.name}"), color = C.red, fontSize = 16.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = ::save) { Text(L.t("সেভ করুন", "Save"), fontSize = 17.sp) } },
        dismissButton = { TextButton(onClick = ::cancel) { Text(L.t("বাতিল", "Cancel")) } },
    )

    if (confirmDelete && profile != null) {
        val count = Store.current.medicines.count { it.profileId == profile.id }
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(L.t("${profile.name} কে মুছবেন?", "Delete ${profile.name}?")) },
            text = {
                Text(if (count == 0) L.t("এর কোনো ওষুধ নেই।", "There are no medicines for this person.")
                else L.t("এর ${L.digits(count.toString())}টা ওষুধ আর সব মনে করানো মুছে যাবে। এটা ফেরত আনা যাবে না।",
                    "Their $count medicine(s) and all reminders will be deleted. This cannot be undone."))
            },
            confirmButton = {
                TextButton(onClick = {
                    if (recording) stopRecording()
                    if (voice != profile.voiceFile) VoiceClips.delete(context, voice)
                    com.bdcoder.sathi.reminder.Family.delete(context, profile.id)
                    confirmDelete = false
                    close()
                }) { Text(L.t("মুছুন", "Delete"), color = C.red) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(L.t("বাতিল", "Cancel")) } },
        )
    }
}
