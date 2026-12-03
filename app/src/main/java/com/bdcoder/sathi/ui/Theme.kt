package com.bdcoder.sathi.ui

import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One set of solid colours. */
data class Palette(
    val bg: Color, val card: Color, val cardHigh: Color, val line: Color, val text: Color, val muted: Color,
    val green: Color, val greenSoft: Color, val red: Color, val redSoft: Color, val amber: Color, val amberSoft: Color,
    val blue: Color, val dark: Boolean,
)

val DarkPalette = Palette(
    bg = Color(0xFF0F1412), card = Color(0xFF18201C), cardHigh = Color(0xFF212B26), line = Color(0xFF2C3832),
    text = Color(0xFFF1F5F2), muted = Color(0xFF9AA8A0), green = Color(0xFF16A34A), greenSoft = Color(0xFF1F3B2A),
    red = Color(0xFFE04848), redSoft = Color(0xFF3D2222), amber = Color(0xFFE5A100), amberSoft = Color(0xFF3B3218),
    blue = Color(0xFF3B82F6), dark = true,
)

/** Light colours with strong contrast (dark text on white), easier for some older eyes. */
val LightPalette = Palette(
    bg = Color(0xFFF4F6F4), card = Color(0xFFFFFFFF), cardHigh = Color(0xFFE6ECE8), line = Color(0xFFCBD5CE),
    text = Color(0xFF111814), muted = Color(0xFF4B5852), green = Color(0xFF15803D), greenSoft = Color(0xFFDCF3E3),
    red = Color(0xFFC62828), redSoft = Color(0xFFFBE0E0), amber = Color(0xFF9A6700), amberSoft = Color(0xFFFFF1CC),
    blue = Color(0xFF1D4ED8), dark = false,
)

/** The colours in use (switched by Settings > light theme). Solid colours only. */
object C {
    var p: Palette by androidx.compose.runtime.mutableStateOf(DarkPalette)
    val bg get() = p.bg
    val card get() = p.card
    val cardHigh get() = p.cardHigh
    val line get() = p.line
    val text get() = p.text
    val muted get() = p.muted
    val green get() = p.green
    val greenSoft get() = p.greenSoft
    val red get() = p.red
    val redSoft get() = p.redSoft
    val amber get() = p.amber
    val amberSoft get() = p.amberSoft
    val blue get() = p.blue
}

@Composable
fun SathiTheme(content: @Composable () -> Unit) {
    val data by com.bdcoder.sathi.data.Store.data.collectAsState()
    C.p = if (data.lightTheme) LightPalette else DarkPalette
    val scheme = if (data.lightTheme) {
        androidx.compose.material3.lightColorScheme(
            primary = C.green, onPrimary = Color.White, background = C.bg, surface = C.card,
            onBackground = C.text, onSurface = C.text, surfaceVariant = C.cardHigh,
            onSurfaceVariant = C.muted, error = C.red, outline = C.line,
        )
    } else {
        darkColorScheme(
            primary = C.green, onPrimary = Color.White, background = C.bg, surface = C.card,
            onBackground = C.text, onSurface = C.text, surfaceVariant = C.cardHigh,
            onSurfaceVariant = C.muted, error = C.red, outline = C.line,
        )
    }
    // "bigger text": every size grows by a quarter, on top of the phone's own font size
    val density = androidx.compose.ui.platform.LocalDensity.current
    val scaled = androidx.compose.ui.unit.Density(density.density, density.fontScale * if (data.bigText) 1.25f else 1f)
    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides scaled) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

@Composable
fun TopBar(title: String, onBack: (() -> Unit)?, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = com.bdcoder.sathi.L.t("পিছনে", "Back"), tint = C.text)
            }
        } else {
            Box(Modifier.padding(start = 8.dp))
        }
        Text(title, color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
            // page titles are headings, so TalkBack users can jump between them
            modifier = Modifier.weight(1f).padding(start = 4.dp).semantics { heading() })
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

/**
 * Tabs as equal tiles, each with a big picture over its name, so they are clear even
 * for someone who cannot read well. [columns] tiles per row; more rows when needed.
 */
@Composable
fun Tabs(labels: List<String>, icons: List<androidx.compose.ui.graphics.vector.ImageVector>, selected: Int,
         color: Color = C.green, columns: Int = labels.size, select: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.indices.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    val on = i == selected
                    Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                        .background(if (on) color else C.card)
                        .clickable { select(i) }
                        .semantics(mergeDescendants = true) { this.selected = on; role = androidx.compose.ui.semantics.Role.Tab }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(icons[i], contentDescription = null, tint = if (on) Color.White else color, modifier = Modifier.size(30.dp))
                        Text(labels[i], color = if (on) Color.White else C.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center, lineHeight = 17.sp, maxLines = 2)
                    }
                }
                // keep the last row's tiles the same size as the others
                repeat(columns - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * The most a dialog's scrolling content may take: it shrinks while the keyboard is open,
 * so the Save and Cancel buttons stay above the keyboard instead of hiding under it.
 */
@Composable
fun dialogMax(): androidx.compose.ui.unit.Dp {
    // a dialog's window only slides up for the keyboard; make it shrink instead, so the size below follows
    val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
    androidx.compose.runtime.SideEffect {
        @Suppress("DEPRECATION")
        dialogWindow?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screen = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp
    val ime = with(density) { androidx.compose.foundation.layout.WindowInsets.ime.getBottom(this).toDp() }
    // the dialog's own window gets smaller when the keyboard opens (the keyboard height is not told to dialogs)
    val window = with(density) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp() }
    val room = minOf(screen - ime, if (window > 0.dp) window else screen)
    return (room - 300.dp).coerceIn(140.dp, 520.dp)
}

@Composable
fun Dot(color: Color) {
    Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(color))
}
