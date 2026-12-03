package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bdcoder.sathi.L

/** The accounts part: one tile for now (contractor); more are added step by step. */
@Composable
fun HisabScreen(back: () -> Unit, contractor: () -> Unit) {
    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("হিসাব", "Accounts"), onBack = back)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(Modifier.fillMaxWidth(), onClick = contractor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(80.dp).clip(RoundedCornerShape(20.dp)).background(C.blue), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Engineering, contentDescription = null, tint = Color.White, modifier = Modifier.size(46.dp))
                    }
                    Text(L.t("ঠিকাদার", "Contractor"), color = C.text, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
    }
}

/** The contractor page. Empty for now: what goes inside is decided step by step. */
@Composable
fun ContractorScreen(back: () -> Unit) {
    Column(Modifier.fillMaxSize().background(C.bg)) {
        TopBar(L.t("ঠিকাদার", "Contractor"), onBack = back)
    }
}
