package com.workouttv.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workouttv.shared.AppState
import com.workouttv.shared.Block
import com.workouttv.shared.Schedule
import com.workouttv.shared.SessionLog
import com.workouttv.shared.Stats
import com.workouttv.tv.TvRepo
import kotlinx.coroutines.delay
import java.time.LocalDate

private fun blockDone(block: Block, session: SessionLog?) =
    block.exercises.all { Stats.isDone(it, block, Stats.log(session, it.id)) }

private fun roundsDone(block: Block, session: SessionLog?): Int =
    block.exercises.minOf { ex ->
        val l = Stats.log(session, ex.id)
        if (ex.timed) (if (l?.done == true) 1 else 0) else (l?.sets?.size ?: 0)
    }.coerceAtMost(block.rounds)

@Composable
fun WorkoutScreen(state: AppState, today: LocalDate, lastSync: Long?, compact: Boolean = false, onShrink: () -> Unit = {}) {
    val program = TvRepo.program
    val plan = Schedule.planFor(program, Schedule.parseDate(state.startDate), today)
    val w = plan.workout
    val session = state.sessions[today.toString()]
    val focus = remember { FocusRequester() }
    RequestInitialFocus(focus)

    if (w == null) {
        Box(Modifier.fillMaxSize().focusRequester(focus).focusable(), contentAlignment = Alignment.Center) {
            Text(if (compact) plan.title else "No workout today: ${plan.title}. Press Back.", color = C.Soft, fontSize = if (compact) 14.sp else 22.sp)
        }
        return
    }

    val firstOpen = w.blocks.indexOfFirst { !blockDone(it, session) }.let { if (it < 0) w.blocks.lastIndex else it }
    var follow by remember { mutableStateOf(true) }
    var manualIdx by remember { mutableIntStateOf(firstOpen) }
    val idx = if (follow) firstOpen else manualIdx
    val block = w.blocks[idx]

    var restEnd by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(restEnd) {
        while (restEnd > System.currentTimeMillis()) { now = System.currentTimeMillis(); delay(250) }
        now = System.currentTimeMillis()
    }
    // Start the rest timer automatically when the phone logs a round of this block.
    val rounds = roundsDone(block, session)
    LaunchedEffect(block.id, rounds) {
        if (rounds in 1 until block.rounds && block.exercises.none { it.timed }) restEnd = System.currentTimeMillis() + block.restSeconds * 1000L
    }

    val clock by produceState(System.currentTimeMillis()) {
        while (true) { delay(20_000); value = System.currentTimeMillis() }
    }
    val (live, liveColor) = liveText(lastSync)

    if (compact) {
        CompactWorkout(block, session, rounds, ((restEnd - now) / 1000).coerceAtLeast(0), liveColor)
        return
    }

    Column(
        Modifier.fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionUp -> { follow = false; manualIdx = (idx - 1).coerceAtLeast(0); true }
                    Key.DirectionDown -> { follow = false; manualIdx = (idx + 1).coerceAtMost(w.blocks.lastIndex); true }
                    Key.DirectionRight -> { onShrink(); true }
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                        restEnd = if (restEnd > System.currentTimeMillis()) 0L else System.currentTimeMillis() + block.restSeconds * 1000L
                        true
                    }
                    else -> false
                }
            }
            .padding(horizontal = 48.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val mins = session?.startedAt?.let { ((maxOf(clock, now) - it) / 60_000).coerceAtLeast(0) }
            Box(Modifier.weight(1f)) {
                Overline("${today.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} · ${w.name}" +
                        (mins?.let { " · $it min elapsed" } ?: ""))
            }
            Pill(live, liveColor)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((i, b) in w.blocks.withIndex()) {
                val done = blockDone(b, session)
                val cur = i == idx
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (cur) C.Accent else if (done) C.DoneBg else C.Panel)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                ) {
                    val fg = if (cur) C.Bg else if (done) C.Done else C.Muted
                    Text(if (cur) "NOW" else if (done) "DONE" else "LATER", color = fg, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text(b.title, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }

        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(
                Modifier.weight(2f).fillMaxHeight().clip(RoundedCornerShape(18.dp)).background(C.Panel)
                    .border(2.dp, C.Accent, RoundedCornerShape(18.dp)).padding(horizontal = 22.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(block.title, color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (block.rounds > 1) {
                        Text("Round ${(rounds + 1).coerceAtMost(block.rounds)} of ${block.rounds}  ", color = C.Soft, fontSize = 15.sp)
                        for (r in 0 until block.rounds) {
                            Box(Modifier.padding(start = 6.dp).size(11.dp).clip(CircleShape)
                                .background(if (r < rounds) C.Accent else C.Panel2))
                        }
                    }
                }
                for ((i, ex) in block.exercises.withIndex()) {
                    val log = Stats.log(session, ex.id)
                    val sug = Stats.suggest(program, state, ex, block, today)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (i == 0) C.Panel2 else C.Chip)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(ex.name, color = C.Text, fontSize = 21.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val sub = listOfNotNull(
                                sug.weightLb?.let { "$it lb" } ?: ex.equipmentText().takeIf { !ex.adjustable },
                                ex.detail.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            val logged = if (log != null && (log.sets.isNotEmpty() || log.done)) "Logged ${Stats.actualText(ex, block, log)}" else null
                            Row {
                                Text(sub, color = C.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                if (logged != null) Text("  ·  $logged", color = C.Done, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                        Text(if (ex.timed) "${ex.minutes} min" else ex.repsText(), color = C.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 12.dp))
                    }
                }
                Spacer(Modifier.weight(1f))
                val left = ((restEnd - now) / 1000).coerceAtLeast(0)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (left > 0) {
                        Text("Rest", color = C.Muted, fontSize = 15.sp)
                        Text("%d:%02d".format(left / 60, left % 60), color = C.Accent, fontSize = 40.sp, lineHeight = 42.sp, fontWeight = FontWeight.Bold)
                        Text("of ${block.rest ?: "60 s"}", color = C.Muted, fontSize = 15.sp)
                    } else if (block.rest != null) {
                        Text("Rest ${block.rest} between rounds · OK starts the timer", color = C.Muted, fontSize = 14.sp)
                    }
                }
            }

            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Overline("Up next")
                val upcoming = w.blocks.drop(idx + 1).flatMap { b -> b.exercises.map { b to it } }.take(3)
                if (upcoming.isEmpty()) Text("Last block. Nearly there.", color = C.Soft, fontSize = 15.sp)
                for ((b, ex) in upcoming) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(C.Panel).padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text("${b.title} · ${b.meta}", color = C.Muted, fontSize = 12.sp)
                        Text(ex.name, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(ex.goalText(b.rounds), color = C.Soft, fontSize = 13.sp)
                    }
                }
            }
        }

        if (TvRepo.pipSupported) Hints("Up / Down" to "blocks", "OK" to "rest timer", "Right" to "shrink to corner", "Back" to "full lineup")
        else Hints("Up / Down" to "previous / next block", "OK" to "rest timer", "Back" to "full lineup")
    }
}

/**
 * Picture-in-picture view: a small corner window over another app (about 240×135 dp on a 1080p TV).
 * Sizes scale with the window, so it stays readable if the system makes it bigger.
 */
@Composable
private fun CompactWorkout(block: Block, session: SessionLog?, rounds: Int, restLeft: Long, liveColor: androidx.compose.ui.graphics.Color) {
    BoxWithConstraints(Modifier.fillMaxSize().background(C.Bg)) {
        val k = (maxWidth.value / 240f).coerceIn(1f, 3f)
        Column(
            Modifier.fillMaxSize().padding(horizontal = (10 * k).dp, vertical = (8 * k).dp),
            verticalArrangement = Arrangement.spacedBy((4 * k).dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size((6 * k).dp).clip(CircleShape).background(liveColor))
                val roundText = if (block.rounds > 1) " · Round ${(rounds + 1).coerceAtMost(block.rounds)} of ${block.rounds}" else ""
                Text("  ${block.title.uppercase()}$roundText", color = C.Muted, fontSize = (9 * k).sp, letterSpacing = 0.5.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            for (ex in block.exercises) {
                val log = Stats.log(session, ex.id)
                val done = Stats.isDone(ex, block, log)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ex.name, color = if (done) C.Done else C.Text, fontSize = (12 * k).sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        (if (ex.timed) "${ex.minutes} min" else ex.repsText()) + (ex.fixedLb?.let { " · ${it} lb" } ?: ""),
                        color = if (done) C.Done else C.Text, fontSize = (12 * k).sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = (6 * k).dp), maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            if (restLeft > 0) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Rest ", color = C.Muted, fontSize = (10 * k).sp)
                    Text("%d:%02d".format(restLeft / 60, restLeft % 60), color = C.Accent, fontSize = (26 * k).sp,
                        lineHeight = (26 * k).sp, fontWeight = FontWeight.Bold)
                }
            } else if (block.rounds > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy((5 * k).dp)) {
                    for (r in 0 until block.rounds) {
                        Box(Modifier.size((9 * k).dp).clip(CircleShape).background(if (r < rounds) C.Accent else C.Panel2))
                    }
                }
            }
        }
    }
}
