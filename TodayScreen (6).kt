package com.workouttv.phone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workouttv.phone.LinkPhase
import com.workouttv.phone.LinkStatus
import com.workouttv.phone.PhoneRepo
import com.workouttv.shared.Block
import com.workouttv.shared.DayPlan
import com.workouttv.shared.Exercise
import com.workouttv.shared.ExerciseLog
import com.workouttv.shared.Schedule
import com.workouttv.shared.SessionLog
import com.workouttv.shared.SetLog
import com.workouttv.shared.Stats
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val dayFmt = DateTimeFormatter.ofPattern("EEEE, MMM d")

@Composable
fun TodayScreen(
    date: LocalDate,
    onDay: (LocalDate) -> Unit,
    onFinish: (LocalDate) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by PhoneRepo.state.collectAsState()
    val status by PhoneRepo.status.collectAsState()
    val program = PhoneRepo.program
    val plan = Schedule.planFor(program, Schedule.parseDate(state.startDate), date)
    val session = state.sessions[date.toString()]

    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { DayHeader(date, plan, program.cycleWeeks, onDay) }
        item { LinkBanner(status, onOpenSettings) }

        val w = plan.workout
        if (w != null) {
            item {
                Text("${Stats.itemsDone(w, session)} of ${Stats.itemsTotal(w)} done · ${w.focus}", color = P.Muted, fontSize = 13.sp)
            }
            for (block in w.blocks) {
                item(key = "h_${block.id}") {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        Text(block.title.uppercase(), color = P.Muted, fontSize = 12.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                        Text(block.meta.uppercase(), color = P.Muted, fontSize = 12.sp, letterSpacing = 1.sp)
                    }
                }
                items(block.exercises, key = { it.id }) { ex ->
                    ExerciseCard(ex, block, session, date) { change ->
                        PhoneRepo.updateSession(date, plan.planId) { s ->
                            val cur = s.exercises[ex.id] ?: ExerciseLog()
                            s.copy(exercises = s.exercises + (ex.id to change(cur)))
                        }
                    }
                }
            }
            item { FinishCard(date, plan, session, onFinish) }
        } else {
            item { RestCard(date, plan, session, onFinish) }
        }
    }
}

@Composable
private fun DayHeader(date: LocalDate, plan: DayPlan, cycleWeeks: Int, onDay: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onDay(date.minusDays(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous day", tint = P.Soft) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (date == today) "Today" else date.format(dayFmt), color = P.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text("Week ${plan.week} of $cycleWeeks · Cycle ${plan.cycle}", color = P.Muted, fontSize = 12.sp)
            }
            IconButton(onClick = { onDay(date.plusDays(1)) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next day", tint = P.Soft) }
        }
        if (date != today) {
            TextButton(onClick = { onDay(today) }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Back to today") }
        }
        Text(plan.title, color = P.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        plan.workout?.let { Text(it.subtitle, color = P.Soft, fontSize = 15.sp) }
    }
}

@Composable
private fun LinkBanner(status: LinkStatus, onOpenSettings: () -> Unit) {
    val (text, color) = when (status.phase) {
        LinkPhase.CONNECTED -> "Connected to TV" to P.Accent
        LinkPhase.SEARCHING -> "Looking for the TV on Wi-Fi…" to P.Muted
        LinkPhase.OFFLINE -> "TV not reachable. Logs are saved and will sync when it's on." to P.Warn
        LinkPhase.WRONG_CODE -> "Wrong pairing code. Tap to fix." to P.Warn
        LinkPhase.NOT_PAIRED -> "Not paired with the TV yet. Tap to pair." to P.Warn
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(P.Card)
            .clickable(onClick = onOpenSettings).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(text, color = P.Soft, fontSize = 13.sp)
    }
}

@Composable
private fun ExerciseCard(ex: Exercise, block: Block, session: SessionLog?, date: LocalDate, onChange: ((ExerciseLog) -> ExerciseLog) -> Unit) {
    val state by PhoneRepo.state.collectAsState()
    val program = PhoneRepo.program
    val log = Stats.log(session, ex.id)
    val done = Stats.isDone(ex, block, log)
    val hit = Stats.hitGoal(ex, block, log)
    val sug = Stats.suggest(program, state, ex, block, date)
    val last = Stats.lastLog(state, ex.id, date)
    var showNote by remember(ex.id) { mutableStateOf(!log?.note.isNullOrBlank()) }

    Card(colors = CardDefaults.cardColors(containerColor = if (done) Color(0xFF141E1A) else P.Card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(ex.name, color = P.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (done) {
                    Text(if (hit) "Goal hit" else "Below goal", color = if (hit) P.Done else P.Warn, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
            val equip = if (ex.adjustable) "" else " · ${ex.equipmentText()}"
            Text("Goal ${ex.goalText(block.rounds)}$equip", color = P.Soft, fontSize = 14.sp)
            if (ex.detail.isNotBlank()) Text(ex.detail, color = P.Muted, fontSize = 13.sp)
            if (sug.reason.isNotBlank() && !done) Text(sug.reason, color = P.Accent, fontSize = 13.sp)
            if (last != null && !ex.timed) {
                Text("Last time: ${Stats.actualText(ex, block, last.second)}", color = P.Muted, fontSize = 12.sp)
            }

            if (ex.timed) {
                TimedRow(ex, log, onChange)
            } else {
                var weight by remember(ex.id, log?.sets?.size, sug.weightLb) {
                    mutableStateOf(log?.sets?.lastOrNull()?.weightLb ?: sug.weightLb)
                }
                if (ex.adjustable && (log?.sets?.size ?: 0) < block.rounds) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (lb in program.dumbbellStepsLb) {
                            FilterChip(
                                selected = weight == lb, onClick = { weight = lb },
                                label = { Text("$lb") },
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = P.Accent, selectedLabelColor = P.Bg),
                            )
                        }
                        Text("lb", color = P.Muted, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterVertically))
                    }
                }
                val sets = log?.sets.orEmpty()
                for (i in 0 until block.rounds) {
                    val set = sets.getOrNull(i)
                    when {
                        set != null -> LoggedRound(i, set, ex, isLast = i == sets.lastIndex) {
                            onChange { l -> l.copy(sets = l.sets.dropLast(1), done = false) }
                        }
                        i == sets.size -> RoundEntry(i, ex, defaultReps = sets.lastOrNull()?.reps ?: ex.repsMax ?: ex.repsMin ?: 10) { reps ->
                            val w = if (ex.adjustable) weight else ex.fixedLb
                            onChange { l ->
                                val newSets = l.sets + SetLog(reps = reps, weightLb = w)
                                l.copy(sets = newSets, done = newSets.size >= block.rounds)
                            }
                        }
                        else -> Text("Round ${i + 1}", color = P.Line, fontSize = 14.sp, modifier = Modifier.padding(vertical = 6.dp))
                    }
                }
            }

            if (showNote) {
                OutlinedTextField(
                    value = log?.note.orEmpty(),
                    onValueChange = { v -> onChange { it.copy(note = v) } },
                    label = { Text("Note") },
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                TextButton(onClick = { showNote = true }, contentPadding = PaddingValues(0.dp)) { Text("Add note", fontSize = 13.sp) }
            }
        }
    }
}

@Composable
private fun TimedRow(ex: Exercise, log: ExerciseLog?, onChange: ((ExerciseLog) -> ExerciseLog) -> Unit) {
    val minutes = log?.minutes ?: ex.minutes ?: 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = log?.done == true,
            onCheckedChange = { c -> onChange { it.copy(done = c, minutes = it.minutes ?: ex.minutes) } },
            colors = CheckboxDefaults.colors(checkedColor = P.Accent, checkmarkColor = P.Bg),
        )
        Text("Done", color = P.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Stepper(minutes, step = 1, suffix = " min") { v -> onChange { it.copy(minutes = v.coerceAtLeast(0)) } }
    }
}

@Composable
private fun LoggedRound(i: Int, set: SetLog, ex: Exercise, isLast: Boolean, onUndo: () -> Unit) {
    val ok = (set.reps ?: 0) >= (ex.repsMin ?: 0)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(P.Card2).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Check, null, tint = if (ok) P.Done else P.Warn, modifier = Modifier.size(18.dp))
        Text("  Round ${i + 1}", color = P.Soft, fontSize = 14.sp, modifier = Modifier.width(90.dp))
        Text(
            "${set.reps ?: "?"} reps" + (set.weightLb?.let { " @ $it lb" } ?: ""),
            color = P.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f),
        )
        if (isLast) TextButton(onClick = onUndo) { Text("Undo", fontSize = 13.sp) }
    }
}

@Composable
private fun RoundEntry(i: Int, ex: Exercise, defaultReps: Int, onLog: (Int) -> Unit) {
    var reps by remember(i, defaultReps) { mutableIntStateOf(defaultReps) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Round ${i + 1}", color = P.Text, fontSize = 14.sp, modifier = Modifier.width(76.dp))
        Stepper(reps, step = 1, suffix = if (ex.perSide) " /side" else "") { reps = it.coerceAtLeast(0) }
        Box(Modifier.weight(1f))
        Button(onClick = { onLog(reps) }) { Text("Log") }
    }
}

@Composable
fun Stepper(value: Int, step: Int, suffix: String = "", onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { onChange(value - step) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("−", fontSize = 18.sp) }
        Text("$value$suffix", color = P.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp))
        OutlinedButton(onClick = { onChange(value + step) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(40.dp)) { Text("+", fontSize = 18.sp) }
    }
}

@Composable
private fun FinishCard(date: LocalDate, plan: DayPlan, session: SessionLog?, onFinish: (LocalDate) -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = P.Card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = session?.note.orEmpty(),
                onValueChange = { v -> PhoneRepo.updateSession(date, plan.planId) { it.copy(note = v) } },
                label = { Text("Workout notes") },
                modifier = Modifier.fillMaxWidth(),
            )
            if (session?.finished == true) {
                Text(
                    "Finished" + if (session.healthSaved) " · in Google Health" else "",
                    color = P.Done, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!session.healthSaved) OutlinedButton(onClick = { onFinish(date) }) { Text("Save to Google Health") }
                    TextButton(onClick = { PhoneRepo.updateSession(date, plan.planId) { it.copy(finishedAt = null) } }) { Text("Reopen") }
                }
            } else {
                Button(onClick = { onFinish(date) }, modifier = Modifier.fillMaxWidth()) { Text("Finish workout") }
            }
        }
    }
}

private val activityLabels = mapOf("walk" to "Walk", "mobility" to "Mobility", "bike" to "Easy bike")

@Composable
private fun RestCard(date: LocalDate, plan: DayPlan, session: SessionLog?, onFinish: (LocalDate) -> Unit) {
    val rest = plan.rest
    val activity = session?.activity ?: rest?.activities?.firstOrNull() ?: "walk"
    val minutes = session?.minutes ?: rest?.minutes ?: 20
    val update: ((SessionLog) -> SessionLog) -> Unit = { f -> PhoneRepo.updateSession(date, plan.planId, f) }

    Card(colors = CardDefaults.cardColors(containerColor = P.Card)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(rest?.detail ?: "Rest day", color = P.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(if (rest?.optional != false) "Optional: skipping it won't break your streak." else "", color = P.Muted, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (a in rest?.activities ?: listOf("walk")) {
                    FilterChip(
                        selected = activity == a,
                        onClick = { update { it.copy(activity = a, minutes = it.minutes ?: minutes) } },
                        label = { Text(activityLabels[a] ?: a) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = P.Accent, selectedLabelColor = P.Bg),
                    )
                }
            }
            Stepper(minutes, step = 5, suffix = " min") { v -> update { it.copy(minutes = v.coerceAtLeast(0), activity = it.activity ?: activity) } }
            OutlinedTextField(
                value = session?.note.orEmpty(),
                onValueChange = { v -> update { it.copy(note = v) } },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth(),
            )
            if (session?.finished == true) {
                Text("Logged" + if (session.healthSaved) " · in Google Health" else "", color = P.Done, fontSize = 15.sp)
                TextButton(onClick = { update { it.copy(finishedAt = null) } }) { Text("Undo") }
            } else {
                Button(onClick = {
                    update { it.copy(activity = it.activity ?: activity, minutes = it.minutes ?: minutes) }
                    onFinish(date)
                }, modifier = Modifier.fillMaxWidth()) { Text("Mark done") }
            }
        }
    }
}
