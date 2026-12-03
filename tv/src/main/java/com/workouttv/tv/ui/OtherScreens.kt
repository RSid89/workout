package com.workouttv.tv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workouttv.shared.AppState
import com.workouttv.shared.Schedule
import com.workouttv.shared.Stats
import com.workouttv.shared.Sync
import com.workouttv.tv.TvRepo
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/* ---------------- This week ---------------- */

@Composable
fun WeekScreen(state: AppState, today: LocalDate) {
    val program = TvRepo.program
    val start = Schedule.parseDate(state.startDate)
    val week = Schedule.weekOf(program, start, today)
    var picked by remember { mutableStateOf(today) }
    val todayFocus = remember { FocusRequester() }
    RequestInitialFocus(todayFocus)

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Overline("This week · Week ${week.first().week} of ${program.cycleWeeks} · Cycle ${week.first().cycle}")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (d in week) {
                val s = state.sessions[d.date.toString()]
                val isToday = d.date == today
                val done = s?.finished == true
                FocusCard(
                    modifier = Modifier.weight(1f),
                    focusRequester = if (isToday) todayFocus else null,
                    onFocused = { picked = d.date },
                    color = if (isToday) C.Accent else if (done) C.DoneBg else C.Panel,
                    focusedColor = if (isToday) C.Accent else C.Panel2,
                ) {
                    val fg = if (isToday) C.Bg else if (done) C.Done else C.Muted
                    Column {
                        Text(d.date.format(DateTimeFormatter.ofPattern("EEE d")).uppercase(), color = fg, fontSize = 11.sp, letterSpacing = 1.sp)
                        Text(d.workout?.name ?: "Rest", color = if (isToday) C.Bg else C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(when {
                            done -> "Done"
                            isToday -> "Today"
                            d.date < today && d.isWorkout -> "Missed"
                            d.isWorkout -> "Planned"
                            else -> d.rest?.label ?: "Recovery"
                        }, color = fg, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        val plan = week.firstOrNull { it.date == picked } ?: week.first()
        val session = state.sessions[plan.date.toString()]
        Text("${plan.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))} · ${plan.title}" + (plan.workout?.let { " · ${it.subtitle}" } ?: ""),
            color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        val w = plan.workout
        if (w != null) {
            val rows = w.blocks.chunked(3)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                for (row in rows) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        for (b in row) {
                            val allDone = b.exercises.all { Stats.isDone(it, b, Stats.log(session, it.id)) }
                            Column(
                                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                                    .background(if (allDone) C.DoneRow else C.Panel).padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row { Box(Modifier.weight(1f)) { Overline(b.title) }; Overline(b.meta) }
                                for (ex in b.exercises) {
                                    val l = Stats.log(session, ex.id)
                                    val done = Stats.isDone(ex, b, l)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(ex.name, color = C.Text, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(if (l != null && (l.sets.isNotEmpty() || l.done)) Stats.actualText(ex, b, l) else ex.goalText(b.rounds),
                                            color = if (done) C.Done else C.Soft, fontSize = 14.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        } else {
            Column(Modifier.weight(1f)) {
                Text(plan.rest?.detail ?: "Rest", color = C.Soft, fontSize = 17.sp)
                if (session?.finished == true) Text("Logged: ${session.minutes ?: 0} min ${session.activity ?: ""}", color = C.Done, fontSize = 17.sp)
            }
        }
        Hints("Left / Right" to "pick a day", "Back" to "today")
    }
}

/* ---------------- Streaks & progress ---------------- */

@Composable
fun ProgressScreen(state: AppState, today: LocalDate) {
    val program = TvRepo.program
    val streak = Stats.streak(program, state, today)
    val (cDone, cTotal) = Stats.cycleProgress(program, state, today)
    val hit = Stats.goalHitRate(program, state)
    val tracked = program.workouts.flatMap { w -> w.exercises.filter { it.adjustable } }
    var pickedId by remember { mutableStateOf(tracked.firstOrNull()?.id) }
    val firstChip = remember { FocusRequester() }
    RequestInitialFocus(firstChip)

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Streaks & progress", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Current streak", if (streak == 1) "1 workout" else "$streak workouts", Modifier.weight(1f), C.Accent, big = true)
            Tile("This cycle", "$cDone of $cTotal", Modifier.weight(1f), big = true)
            Tile("Goal hit rate", hit?.let { "$it%" } ?: "—", Modifier.weight(1f), big = true)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(4.dp)) {
            itemsIndexed(tracked, key = { _, e -> e.id }) { i, ex ->
                FocusCard(
                    focusRequester = if (i == 0) firstChip else null,
                    onFocused = { pickedId = ex.id },
                    color = if (ex.id == pickedId) C.Panel2 else C.Panel,
                    padding = 0.dp,
                ) {
                    Text(ex.name, color = C.Text, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }
        val ex = tracked.firstOrNull { it.id == pickedId }
        val points = ex?.let { Stats.weightHistory(state, it.id).takeLast(10) }.orEmpty()
        Column(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Panel).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("${ex?.name ?: ""} · weight per dumbbell", color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (points.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("No weights logged yet. They'll appear here after your first session.", color = C.Muted, fontSize = 15.sp)
                }
            } else {
                val max = (program.dumbbellStepsLb.maxOrNull() ?: 50).toFloat()
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Bottom) {
                    for ((i, p) in points.withIndex()) {
                        Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text("${p.weightLb} lb", color = C.Soft, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            Box(Modifier.width(40.dp).fillMaxHeight(fraction = (p.weightLb / max).coerceIn(0.05f, 1f) * 0.85f)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (i == points.lastIndex) C.Accent else C.Line))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    for (p in points) Text(p.date.format(DateTimeFormatter.ofPattern("MMM d")), color = C.Muted, fontSize = 11.sp,
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                }
            }
        }
        Hints("Left / Right" to "change exercise", "Back" to "today")
    }
}

/* ---------------- Settings & pairing ---------------- */

@Composable
fun SettingsScreen(state: AppState, lastSync: Long?) {
    val program = TvRepo.program
    val ctx = LocalContext.current
    val version = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "?" }
    val (live, liveColor) = liveText(lastSync)
    val focus = remember { FocusRequester() }
    RequestInitialFocus(focus)

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Settings & pairing", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Pairing code (enter on phone)", TvRepo.pairCode.chunked(3).joinToString(" "), Modifier.weight(1f), C.Accent, big = true)
            Tile("TV address", "${TvRepo.ipAddress()}:${Sync.PORT}", Modifier.weight(1f), big = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Tile("Phone", live, Modifier.weight(1f), liveColor)
            Tile("Program start", state.startDate + " (change on phone)", Modifier.weight(1f))
            Tile("Corner window", if (TvRepo.pipSupported) "Supported: press Right in workout mode" else "Not supported on this TV", Modifier.weight(1f))
            Tile("App version", version, Modifier.weight(1f))
        }
        FocusCard(Modifier.fillMaxWidth().weight(1f), focusRequester = focus, focusScale = 1f, padding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Overline(program.name)
                for (n in program.notes) Text("• $n", color = C.Soft, fontSize = 13.sp, lineHeight = 18.sp)
                Text("The phone finds this TV automatically on the same Wi-Fi. Keep this app open while you train so logs show up live; if it's closed, the phone keeps them and syncs next time.",
                    color = C.Muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Hints("Back" to "today")
    }
}

/* ---------------- Menu ---------------- */

@Composable
fun MenuScreen(current: Screen, state: AppState, today: LocalDate, onPick: (Screen) -> Unit, onExit: () -> Unit) {
    val program = TvRepo.program
    val first = remember { FocusRequester() }
    RequestInitialFocus(first)
    val streak = Stats.streak(program, state, today)
    val (cDone, cTotal) = Stats.cycleProgress(program, state, today)
    val plan = Schedule.planFor(program, Schedule.parseDate(state.startDate), today)

    Row(Modifier.fillMaxSize()) {
        Column(
            Modifier.width(240.dp).fillMaxHeight().background(C.Panel).padding(horizontal = 18.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("Menu", color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, bottom = 14.dp))
            for ((i, s) in Screen.entries.withIndex()) {
                FocusCard(
                    Modifier.fillMaxWidth(),
                    onClick = { onPick(s) },
                    focusRequester = if (i == 0) first else null,
                    color = if (s == current) C.Panel2 else C.Panel,
                    focusedColor = C.Accent,
                    padding = 0.dp,
                ) { focused ->
                    Text(s.label, color = if (focused) C.Bg else C.Soft, fontSize = 15.sp,
                        fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
                }
            }
            Spacer(Modifier.weight(1f))
            FocusCard(Modifier.fillMaxWidth(), onClick = onExit, focusedColor = C.Panel2, padding = 0.dp) {
                Text("Exit app", color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp))
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 44.dp, vertical = 30.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Overline(dayHeader(plan, program.cycleWeeks))
            Text(plan.title, color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile("Current streak", "$streak", Modifier.weight(1f), C.Accent, big = true)
                Tile("This cycle", "$cDone of $cTotal", Modifier.weight(1f), big = true)
            }
            Hints("Up / Down" to "choose", "OK" to "open", "Back" to "close menu")
        }
    }
}
