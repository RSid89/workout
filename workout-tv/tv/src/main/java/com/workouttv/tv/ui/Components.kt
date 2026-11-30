package com.workouttv.tv.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate

object C {
    val Bg = Color(0xFF0E1116)
    val Panel = Color(0xFF161B22)
    val Panel2 = Color(0xFF1F2630)
    val Chip = Color(0xFF1A2029)
    val DoneRow = Color(0xFF141920)
    val DoneBg = Color(0xFF14261F)
    val Text = Color(0xFFF2F4F7)
    val Soft = Color(0xFFC4CBD5)
    val Muted = Color(0xFF9AA4B2)
    val Faint = Color(0xFF6B7482)
    val Line = Color(0xFF4A5361)
    val Done = Color(0xFF7FD1AE)
    val Accent = Color(0xFFC6F432)
}

@Composable
fun TvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(background = C.Bg, surface = C.Panel, primary = C.Accent, onBackground = C.Text, onSurface = C.Text),
        content = content,
    )
}

/** A card that shows a lime outline and grows slightly when the remote's focus is on it. */
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onFocused: () -> Unit = {},
    focusRequester: FocusRequester? = null,
    color: Color = C.Panel,
    focusedColor: Color = C.Panel2,
    shape: Shape = RoundedCornerShape(10.dp),
    padding: Dp = 10.dp,
    focusScale: Float = 1.02f,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) focusScale else 1f, label = "focusScale")
    var m = modifier.scale(scale)
    if (focusRequester != null) m = m.focusRequester(focusRequester)
    Box(
        m.onFocusChanged { if (it.isFocused) onFocused() }
            .clip(shape)
            .background(if (focused) focusedColor else color)
            .then(if (focused) Modifier.border(BorderStroke(2.dp, C.Accent), shape) else Modifier)
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(padding),
    ) { content(focused) }
}

@Composable
fun StatusDot(done: Boolean, size: Dp = 20.dp) {
    if (done) {
        Canvas(Modifier.size(size).clip(CircleShape).background(C.Done)) {
            val p = Path().apply {
                moveTo(this@Canvas.size.width * 0.27f, this@Canvas.size.height * 0.52f)
                lineTo(this@Canvas.size.width * 0.43f, this@Canvas.size.height * 0.68f)
                lineTo(this@Canvas.size.width * 0.74f, this@Canvas.size.height * 0.34f)
            }
            drawPath(p, C.Bg, style = Stroke(width = this.size.width * 0.12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    } else {
        Box(Modifier.size(size).border(2.dp, C.Line, CircleShape))
    }
}

@Composable
fun Pill(text: String, dot: Color? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(C.Chip).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Text(text, color = C.Text, fontSize = 13.sp)
    }
}

@Composable
fun Overline(text: String, color: Color = C.Muted) {
    Text(text.uppercase(), color = color, fontSize = 11.sp, letterSpacing = 1.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun Hints(vararg pairs: Pair<String, String>) {
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        for ((k, v) in pairs) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(k, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(v, color = C.Muted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun Tile(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = C.Text, big: Boolean = false) {
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(C.Panel2).padding(12.dp)) {
        Text(label, color = C.Muted, fontSize = 11.sp)
        Text(value, color = valueColor, fontSize = if (big) 30.sp else 17.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** "Live from phone" chip text, refreshed every 15 s. */
@Composable
fun liveText(lastSync: Long?): Pair<String, Color> {
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(15_000); value = System.currentTimeMillis() }
    }
    if (lastSync == null) return "Waiting for phone" to C.Line
    val mins = (now - lastSync) / 60_000
    return when {
        mins < 2 -> "Live from phone" to C.Accent
        mins < 60 -> "Phone synced $mins min ago" to C.Done
        else -> "Phone synced ${mins / 60} h ago" to C.Line
    }
}

/** Today's date; rolls over at midnight. */
@Composable
fun rememberToday(): LocalDate {
    val d by produceState(LocalDate.now()) {
        while (true) { delay(30_000); value = LocalDate.now() }
    }
    return d
}

/** Ask for focus once the item is on screen. */
@Composable
fun RequestInitialFocus(requester: FocusRequester, key: Any? = Unit) {
    val asked = remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        repeat(10) {
            delay(80)
            if (!asked.value && runCatching { requester.requestFocus() }.isSuccess) { asked.value = true; return@LaunchedEffect }
        }
    }
}
