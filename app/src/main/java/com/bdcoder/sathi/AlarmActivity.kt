package com.bdcoder.sathi

import android.content.Intent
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.data.DoseStatus
import com.bdcoder.sathi.data.Medicine
import com.bdcoder.sathi.data.Photos
import com.bdcoder.sathi.data.Store
import com.bdcoder.sathi.reminder.Alarms
import com.bdcoder.sathi.reminder.Doses
import com.bdcoder.sathi.reminder.Notifier
import com.bdcoder.sathi.reminder.Schedule
import com.bdcoder.sathi.reminder.Voice
import com.bdcoder.sathi.ui.C
import com.bdcoder.sathi.ui.SathiTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * The alarm page, opened over the lock screen: every medicine that is due now (several
 * can ring at the same minute), each with its photo and three big buttons. It closes when
 * all of them are answered.
 */
class AlarmActivity : ComponentActivity() {
    companion object {
        const val EXTRA_TEST = "test"
    }

    private data class Due(val med: Medicine, val date: LocalDate, val time: LocalTime)

    private var refresh by mutableIntStateOf(0)
    /** doses this page was opened for (kept even if they are a little early or late) */
    private val asked = mutableListOf<Triple<Long, LocalDate, LocalTime>>()
    private var test = false
    /** snoozed doses are not shown again on this page */
    private val skipLater = mutableSetOf<Pair<Long, LocalTime>>()

    private fun take(intent: Intent) {
        if (intent.getBooleanExtra(EXTRA_TEST, false)) test = true
        val medId = intent.getLongExtra(Alarms.EXTRA_MED, -1)
        val time = runCatching { LocalTime.parse(intent.getStringExtra(Alarms.EXTRA_TIME)) }.getOrNull() ?: return
        val date = runCatching { LocalDate.parse(intent.getStringExtra(Alarms.EXTRA_DATE)) }.getOrDefault(LocalDate.now())
        if (medId > 0) asked += Triple(medId, date, time)
        refresh++
    }

    /** What still needs an answer: the doses asked for, plus anything else due right now. */
    private fun pending(): List<Due> {
        val data = Store.current
        val now = LocalDateTime.now()
        val out = linkedMapOf<Triple<Long, LocalDate, LocalTime>, Due>()
        for ((id, date, time) in asked) {
            val med = data.medicine(id) ?: continue
            if (time in med.times && data.log(id, date, time) == null) out[Triple(id, date, time)] = Due(med, date, time)
        }
        for (p in data.profiles) {
            for (d in Schedule.day(data, p.id, now.toLocalDate(), now)) {
                if (d.state == Schedule.State.DUE) out.getOrPut(Triple(d.medicine.id, now.toLocalDate(), d.time)) {
                    Due(d.medicine, now.toLocalDate(), d.time)
                }
            }
        }
        return out.values.filter { (it.med.id to it.time) !in skipLater }.sortedBy { it.time }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        take(intent)
    }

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
        take(intent)

        setContent {
            SathiTheme {
                refresh // read: the list is built again after every answer or new alarm
                val list = pending()
                if (list.isEmpty() && !test) { finish(); return@SathiTheme }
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
                    if (list.isEmpty()) {
                        Spacer(Modifier.height(40.dp))
                        Text(L.t("পরীক্ষা সফল! ঠিক সময়ে এভাবেই মনে করাবে।", "Test worked! Reminders will look like this."),
                            color = C.text, fontSize = 24.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        BigButton(L.t("ঠিক আছে, থামাও", "OK, stop"), C.green) {
                            com.bdcoder.sathi.reminder.ReminderService.stopTest()
                            Notifier.clear(this@AlarmActivity, 0, LocalTime.now())
                            finish()
                        }
                        return@Column
                    }
                    if (list.size > 1) {
                        Text(L.t("এখন ${L.digits(list.size.toString())}টা ওষুধ খাওয়ার সময়", "${list.size} medicines are due now"),
                            color = C.amber, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                    list.forEach { due -> DoseCard(due) }
                }
            }
        }
    }

    @Composable
    private fun DoseCard(due: Due) {
        val context = LocalContext.current
        val data = Store.current
        val med = due.med
        val person = data.profile(med.profileId)?.name ?: ""
        val photo by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(null, med.photo) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Photos.load(context, med.photo, 1200) }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(C.card).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(L.time(due.time), color = C.muted, fontSize = 20.sp)
            if (person.isNotBlank() && person != "নিজে") Text(person, color = C.green, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(med.name, color = C.text, fontSize = 36.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
            val detail = listOf(med.doseFor(due.time), L.food(med.food)).filter { it.isNotBlank() }.joinToString(" · ")
            if (detail.isNotBlank()) Text(detail, color = C.text, fontSize = 22.sp, textAlign = TextAlign.Center)
            val shown = photo
            if (shown != null) {
                Image(shown.asImageBitmap(), contentDescription = med.name, contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(18.dp)).background(C.bg))
            } else {
                Box(Modifier.size(120.dp).clip(RoundedCornerShape(26.dp)).background(C.greenSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Medication, contentDescription = null, tint = C.green, modifier = Modifier.size(76.dp))
                }
            }
            BigButton(L.t("খেয়েছি", "I took it"), C.green) {
                Doses.mark(this@AlarmActivity, med.id, due.date, due.time, DoseStatus.TAKEN)
                refresh++
            }
            BigButton(L.t("১০ মিনিট পরে মনে করাও", "Remind me in 10 minutes"), C.cardHigh) {
                com.bdcoder.sathi.reminder.ReminderService.answered(med.id, due.time)
                Notifier.clear(this@AlarmActivity, med.id, due.time)
                Alarms.stopRepeats(this@AlarmActivity, med.id, due.time)
                Alarms.snooze(this@AlarmActivity, med.id, due.time, due.date.toString())
                asked.removeAll { it.first == med.id && it.third == due.time }
                skipLater += med.id to due.time
                refresh++
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    Doses.mark(this@AlarmActivity, med.id, due.date, due.time, DoseStatus.SKIPPED)
                    refresh++
                }) { Text(L.t("আজ বাদ দিন", "Skip this time"), color = C.muted, fontSize = 19.sp) }
                TextButton(onClick = {
                    Voice.say(this@AlarmActivity, L.speech(person, med.name, med.doseFor(due.time), med.food, data.bangla), data.bangla, data.speechRate)
                }) { Text(L.t("🔊 আবার শুনুন", "🔊 Say it again"), color = C.green, fontSize = 19.sp) }
            }
        }
    }

    @Composable
    private fun BigButton(text: String, color: Color, onClick: () -> Unit) {
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color.White),
            shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().height(68.dp)) {
            Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
