package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L

/** Big number pad for the PIN. [check] returns true when the PIN is right. */
@Composable
fun PinPad(title: String, subtitle: String, check: (String) -> Boolean, extra: @Composable () -> Unit = {}) {
    var entered by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(C.green), contentAlignment = Alignment.Center) {
            Text("B", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
        }
        Text(title, color = C.text, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(if (wrong) L.t("ভুল হয়েছে, আবার দিন", "Wrong, try again") else subtitle,
            color = if (wrong) C.red else C.muted, fontSize = 17.sp, textAlign = TextAlign.Center)
        Text(if (entered.isEmpty()) " " else "●".repeat(entered.length), color = C.text, fontSize = 34.sp,
            modifier = Modifier.semantics { contentDescription = L.t("${entered.length}টা সংখ্যা দেওয়া হয়েছে", "${entered.length} digits entered") })
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("⌫", "0", "✓"))
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                row.forEach { k ->
                    val label = if (k.first().isDigit()) L.digits(k) else k
                    Box(Modifier.size(78.dp).clip(RoundedCornerShape(50)).background(if (k == "✓") C.green else C.card)
                        .clickable {
                            wrong = false
                            when (k) {
                                "⌫" -> entered = entered.dropLast(1)
                                "✓" -> if (entered.length >= 4) {
                                    if (!check(entered)) { wrong = true; entered = "" }
                                }
                                else -> if (entered.length < 8) entered += k
                            }
                        }
                        .semantics { contentDescription = when (k) { "⌫" -> L.t("মুছুন", "Delete"); "✓" -> L.t("ঠিক আছে", "OK"); else -> k } },
                        contentAlignment = Alignment.Center) {
                        Text(label, color = if (k == "✓") Color.White else C.text, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        extra()
    }
}
