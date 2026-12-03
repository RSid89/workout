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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workouttv.shared.AppState
import com.workouttv.shared.Block
import com.workouttv.shared.DayPlan
import com.workouttv.shared.Exercise
import com.workouttv.shared.Schedule
import com.workouttv.shared.SessionLog
import com.workouttv.shared.Stats
import com.workouttv.shared.Workout
import com.workouttv.tv.TvRepo
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayFmt = DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())

fun dayHeader(plan: DayPlan, cycleWeeks: Int): String =
    "${plan.date.format(dayFmt)} · Week ${plan.week} of $cycleWeeks · Cycle ${plan.cycle}"

@Composable
fun TodayScreen(state: AppState, today: LocalDate, lastSync: Long?, onStart: () -> Unit, onMenu: () -> Unit) {
    val program = TvRepo.program
    val plan = Schedule.planFor(program, Schedule.parseDate(state.startDate), today)
    val session = state.sessions[today.toString()]
    val (live, liveColor) = liveText(lastSync)

    Column(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 26.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Overline(dayHeader(plan, program.cycleWeeks))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(plan.title, color = C.Text, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    plan.workout?.let {
                        Text("  ·  ${it.subtitle}", color = C.Muted, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(live, liveColor)
                plan.workout?.let { w ->
                    val status = if (session?.finished == true) "Finished" else "${Stats.itemsDone(w, session)} of ${Stats.itemsTotal(w)} done"
                    Pill("$status · ~${w.minutes} min")
                }
            }
        }

        val w = plan.workout
        if (w != null) {
            WorkoutLineup(w, session, state, today, onStart, onMenu, Modifier.weight(1f))
        } else {
            RestDayView(plan, session, state, today, onMenu, Modifier.weight(1f))
        }

        if (plan.isWorkout) Hints("Up / Down" to "scroll", "OK" to "workout mode", "Back" to "menu: week, streaks, progress")
        else Hints("OK" to "menu", "Back" to "menu: week, streaks, progress")
    }
}

@Composable
private fun WorkoutLineup(
    w: Workout, session: SessionLog?, state: AppState, today: LocalDate,
    onStart: () -> Unit, onMenu: () -> Unit, modifier: Modifier,
) {
    val first = remember(w.id) { FocusRequester() }
    var selected by remember(w.id) { mutableStateOf(w.blocks.first().exercises.first().id) }
    RequestInitialFocus(first, w.id)

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        LazyColumn(
            Modifier.weight(1.65f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 6.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    FocusCard(onClick = onStart, color = C.Accent, focusedColor = C.Accent, padding = 0.dp) {
                        Text(if (session?.startedAt != null) "Resume workout mode" else "Start workout mode",
                            color = C.Bg, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
                    }
                    FocusCard(onClick = onMenu, padding = 0.dp) {
                        Text("Menu", color = C.Text, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
                    }
                }
            }
            for ((bi, block) in w.blocks.withIndex()) {
                item(key = "h_${block.id}") {
                    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = if (bi == 0) 0.dp else 8.dp)) {
                        Box(Modifier.weight(1f)) { Overline(block.title) }
                        Overline(block.meta)
                    }
                }
                items(block.exercises, key = { it.id }) { ex ->
                    val log = Stats.log(session, ex.id)
                    val done = Stats.isDone(ex, block, log)
                    val isFirst = bi == 0 && ex == block.exercises.first()
                    FocusCard(
                        modifier = Modifier.fillMaxWidth(),
                        focusRequester = if (isFirst) first else null,
                        onFocused = { selected = ex.id },
                        onClick = onStart,
                        color = if (done) C.DoneRow else C.Panel,
                        padding = 0.dp,
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatusDot(done)
                            Text(ex.name, color = if (done) C.Muted else C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(targetText(ex, block), color = C.Soft, fontSize = 14.sp)
                            Text(Stats.actualText(ex, block, log), color = if (done) C.Done else C.Faint, fontSize = 14.sp,
                                modifier = Modifier.width(130.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        }
                    }
                }
            }
        }

        val found = TvRepo.program.findExercise(selected)
        if (found != null) {
            DetailPanel(found.first, found.second, session, state, today, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

fun targetText(ex: Exercise, block: Block): String {
    val w = when {
        ex.fixedLb != null -> " · ${ex.fixedLb} lb"
        else -> ""
    }
    return ex.goalText(1) + w
}

@Composable
private fun DetailPanel(block: Block, ex: Exercise, session: SessionLog?, state: AppState, today: LocalDate, modifier: Modifier) {
    val log = Stats.log(session, ex.id)
    val sug = Stats.suggest(TvRepo.program, state, ex, block, today)
    val last = Stats.lastLog(state, ex.id, today)
    val shortDate = DateTimeFormatter.ofPattern("MMM d")

    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(C.Panel).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Overline("Selected · ${block.title}", C.Accent)
        Text(ex.name, color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("Goal", ex.goalText(block.rounds), Modifier.weight(1f))
            Tile(if (sug.weightLb != null || ex.adjustable) "Weight" else "Equipment", when {
                sug.weightLb != null && ex.fixedLb != null -> "${sug.weightLb} lb KB"
                sug.weightLb != null -> "${sug.weightLb} lb"
                ex.adjustable -> "Pick on phone"
                else -> ex.equipmentText()
            }, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tile("Rest", block.rest ?: "—", Modifier.weight(1f))
            Tile("Logged", when {
                ex.timed -> if (log?.done == true) "Done" else "Not yet"
                Stats.isDone(ex, block, log) -> Stats.actualText(ex, block, log)
                else -> Stats.roundsText(block, log)
            }, Modifier.weight(1f), valueColor = if (Stats.isDone(ex, block, log)) C.Done else C.Text)
        }
        if (ex.detail.isNotBlank()) Text(ex.detail, color = C.Soft, fontSize = 14.sp, lineHeight = 20.sp)
        if (sug.reason.isNotBlank()) Text(sug.reason, color = C.Soft, fontSize = 14.sp, lineHeight = 20.sp)
        log?.note?.takeIf { it.isNotBlank() }?.let { Text("Note: $it", color = C.Soft, fontSize = 14.sp) }
        Spacer(Modifier.weight(1f))
        Text(
            if (last != null) "Last time (${last.first.format(shortDate)}): ${Stats.actualText(ex, block, last.second)}" else "Last time: no history yet",
            color = C.Muted, fontSize = 13.sp,
        )
    }
}

@Composable
private fun RestDayView(plan: DayPlan, session: SessionLog?, state: AppState, today: LocalDate, onMenu: () -> Unit, modifier: Modifier) {
    val rest = plan.rest
    val program = TvRepo.program
    val start = Schedule.parseDate(state.startDate)
    val next = (1..7).map { Schedule.planFor(program, start, today.plusDays(it.toLong())) }.firstOrNull { it.isWorkout }
    val menuFocus = remember { FocusRequester() }
    RequestInitialFocus(menuFocus)

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        Column(
            Modifier.weight(1.65f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(C.Panel).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Overline("Recovery day", C.Accent)
            Text(rest?.detail ?: "Rest", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Suggested: ${rest?.minutes ?: 20} min · ${rest?.activities?.joinToString(", ") ?: "walk"}", color = C.Soft, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            if (session?.finished == true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusDot(true, 26.dp)
                    Text("Logged: ${session.minutes ?: rest?.minutes ?: 0} min ${session.activity ?: ""}", color = C.Done, fontSize = 20.sp)
                }
            } else {
                Text("Log it on your phone when you're done.", color = C.Muted, fontSize = 16.sp)
            }
            Spacer(Modifier.weight(1f))
            FocusCard(onClick = onMenu, focusRequester = menuFocus, padding = 0.dp) {
                Text("Menu", color = C.Text, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp))
            }
        }
        Column(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(C.Panel).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Overline("Next workout")
            if (next != null) {
                Text(next.date.format(DateTimeFormatter.ofPattern("EEEE, MMM d")), color = C.Soft, fontSize = 15.sp)
                Text(next.title, color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(next.workout?.subtitle ?: "", color = C.Soft, fontSize = 15.sp)
                Text(next.workout?.focus ?: "", color = C.Muted, fontSize = 14.sp)
            }
        }
    }
}
