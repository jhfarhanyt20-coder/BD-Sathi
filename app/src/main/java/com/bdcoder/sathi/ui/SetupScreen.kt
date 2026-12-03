package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.data.Store

/** The first start: only the language. One tap and the app opens; nothing else is asked here. */
@Composable
fun SetupScreen(finish: () -> Unit) {
    fun pick(bangla: Boolean) {
        Store.update { it.copy(bangla = bangla, setupDone = true) }
        finish()
    }
    Column(Modifier.fillMaxSize().background(C.bg).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).background(C.green), contentAlignment = Alignment.Center) {
                Text("B", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
            }
            Text("  BD সাথী", color = C.text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        }
        Text("ভাষা বেছে নিন\nChoose a language", color = C.text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
            lineHeight = 34.sp, modifier = Modifier.semantics { heading() })
        Language("বাংলা") { pick(true) }
        Language("English") { pick(false) }
    }
}

@Composable
private fun Language(text: String, onClick: () -> Unit) {
    Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = C.green, contentColor = Color.White),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Text(text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 10.dp))
    }
}
