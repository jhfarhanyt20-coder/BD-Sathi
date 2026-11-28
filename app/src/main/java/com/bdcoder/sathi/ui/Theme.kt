package com.bdcoder.sathi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Solid colours only. */
object C {
    val bg = Color(0xFF0F1412)
    val card = Color(0xFF18201C)
    val cardHigh = Color(0xFF212B26)
    val line = Color(0xFF2C3832)
    val text = Color(0xFFF1F5F2)
    val muted = Color(0xFF9AA8A0)
    val green = Color(0xFF16A34A)
    val greenSoft = Color(0xFF1F3B2A)
    val red = Color(0xFFE04848)
    val redSoft = Color(0xFF3D2222)
    val amber = Color(0xFFE5A100)
    val amberSoft = Color(0xFF3B3218)
    val blue = Color(0xFF3B82F6)
}

@Composable
fun SathiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.green, onPrimary = Color.White, background = C.bg, surface = C.card,
            onBackground = C.text, onSurface = C.text, surfaceVariant = C.cardHigh,
            onSurfaceVariant = C.muted, error = C.red, outline = C.line,
        ),
        content = content,
    )
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = C.text) }
        } else {
            Box(Modifier.padding(start = 8.dp))
        }
        Text(title, color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f).padding(start = 4.dp))
        actions()
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, color: Color = C.card, onClick: (() -> Unit)? = null,
         content: @Composable () -> Unit) {
    val m = modifier.clip(RoundedCornerShape(18.dp)).background(color)
    Column((if (onClick != null) m.clickable(onClick = onClick) else m).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

@Composable
fun Pill(text: String, fg: Color, bg: Color) {
    Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 5.dp))
}

@Composable
fun SmallButton(text: String, color: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, colors = ButtonDefaults.textButtonColors(containerColor = color, contentColor = Color.White),
        shape = RoundedCornerShape(12.dp)) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun Dot(color: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
}
