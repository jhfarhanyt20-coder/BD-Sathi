package com.bdcoder.sathi

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Photos
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Doses
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.reminder.Voice
import com.bdcoder.sathi.ui.C
import com.bdcoder.sathi.ui.SathiTheme
import java.time.LocalDate
import java.time.LocalTime

/** The alarm page: who, which medicine (with its photo) and three big buttons. Opens over the lock screen. */
class AlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Store.init(this)
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: LocalTime.now()
        val dateText = intent.getStringExtra(Alarms.EXTRA_DATE) ?: LocalDate.now().toString()
        val date = runCatching { LocalDate.parse(dateText) }.getOrDefault(LocalDate.now())
        val data = Store.current
        val med = data.medicine(medId)
        val person = med?.let { data.profile(it.profileId)?.name } ?: ""

        fun close() = finish()

        setContent {
            SathiTheme {
                val photo = remember { Photos.load(this, med?.photo, 1200) }
                Column(
                    Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding()
                        .verticalScroll(rememberScrollState()).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(C.green), contentAlignment = Alignment.Center) {
                            Text("B", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        }
                        Text("  BD সাথী", color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    if (med == null) {
                        Spacer(Modifier.height(40.dp))
                        Text(L.t("পরীক্ষা সফল! ঠিক সময়ে এভাবেই মনে করাবে।", "Test worked! Reminders will look like this."),
                            color = C.text, fontSize = 24.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        BigButton(L.t("ঠিক আছে", "OK"), C.green) { close() }
                        return@Column
                    }
                    Text(L.time(time), color = C.muted, fontSize = 22.sp)
                    if (person.isNotBlank() && person != "নিজে") {
                        Text(person, color = C.green, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(med.name, color = C.text, fontSize = 40.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    val detail = listOf(med.dose, L.food(med.food)).filter { it.isNotBlank() }.joinToString(" · ")
                    if (detail.isNotBlank()) Text(detail, color = C.text, fontSize = 24.sp, textAlign = TextAlign.Center)
                    if (photo != null) {
                        Image(photo.asImageBitmap(), contentDescription = med.name, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(20.dp)).background(C.card))
                    } else {
                        Box(Modifier.size(140.dp).clip(RoundedCornerShape(28.dp)).background(C.greenSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Medication, contentDescription = null, tint = C.green, modifier = Modifier.size(90.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    BigButton(L.t("খেয়েছি", "I took it"), C.green) {
                        Doses.mark(this@AlarmActivity, med.id, date, time, DoseStatus.TAKEN)
                        close()
                    }
                    BigButton(L.t("১০ মিনিট পরে মনে করাও", "Remind me in 10 minutes"), C.cardHigh) {
                        Notifier.clear(this@AlarmActivity, med.id, time)
                        Alarms.snooze(this@AlarmActivity, med.id, time, dateText)
                        close()
                    }
                    TextButton(onClick = {
                        Doses.mark(this@AlarmActivity, med.id, date, time, DoseStatus.SKIPPED)
                        close()
                    }) { Text(L.t("আজ বাদ দিন", "Skip this time"), color = C.muted, fontSize = 20.sp) }
                    TextButton(onClick = {
                        Voice.say(this@AlarmActivity, L.speech(person, med.name, med.dose, med.food, data.bangla), data.bangla, data.speechRate)
                    }) { Text(L.t("🔊 আবার শুনুন", "🔊 Say it again"), color = C.green, fontSize = 20.sp) }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun BigButton(text: String, color: Color, onClick: () -> Unit) {
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
            shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(72.dp)) {
            Text(text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}
