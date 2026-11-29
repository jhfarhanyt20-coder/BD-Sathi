package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L
import com.bdcoder.sathi.data.SathiData
import com.bdcoder.sathi.reminder.Schedule
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale

/** The last 7 days: what was taken, skipped or missed. */
@Composable
fun HistoryScreen(data: SathiData, profileId: Long, back: () -> Unit) {
    val now = LocalDateTime.now()
    val person = data.profile(profileId)?.name ?: ""
    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("গত ৭ দিন", "Last 7 days") + if (person.isNotBlank()) " · $person" else "", onBack = back)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var shown = 0
            for (back in 0 until 7) {
                val date = now.toLocalDate().minusDays(back.toLong())
                val doses = Schedule.day(data, profileId, date, now).filter { it.state != Schedule.State.LATER }
                if (doses.isEmpty()) continue
                shown++
                val taken = doses.count { it.state == Schedule.State.DONE }
                val title = when (back) {
                    0 -> L.t("আজ", "Today")
                    1 -> L.t("গতকাল", "Yesterday")
                    else -> L.digits("${date.dayOfMonth}") + " " +
                        date.month.getDisplayName(TextStyle.SHORT, if (L.bn) Locale.forLanguageTag("bn") else Locale.ENGLISH)
                }
                Card(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, color = C.text, fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(L.t("${L.digits(taken.toString())}/${L.digits(doses.size.toString())} খাওয়া", "$taken/${doses.size} taken"),
                            color = if (taken == doses.size) C.green else C.muted, fontSize = 16.sp)
                    }
                    doses.forEach { d ->
                        val (label, color) = when (d.state) {
                            Schedule.State.DONE -> L.t("খেয়েছেন", "Taken") to C.green
                            Schedule.State.SKIPPED -> L.t("বাদ", "Skipped") to C.muted
                            Schedule.State.MISSED -> L.t("মিস", "Missed") to C.red
                            else -> L.t("বাকি", "Due") to C.amber
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Dot(color)
                            Text("${L.time(d.time)}  ${d.medicine.name}", color = C.text, fontSize = 16.sp,
                                modifier = Modifier.weight(1f).padding(start = 10.dp))
                            Text(label, color = color, fontSize = 15.sp)
                        }
                    }
                }
            }
            if (shown == 0) {
                Card(Modifier.fillMaxWidth()) {
                    Text(L.t("এখনো কোনো হিসাব নেই। ওষুধ খাওয়া শুরু হলে এখানে দেখাবে।",
                        "Nothing yet. Doses appear here once they start."), color = C.muted, fontSize = 17.sp)
                }
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}
