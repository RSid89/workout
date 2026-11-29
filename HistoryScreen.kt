package com.workouttv.phone.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workouttv.phone.PhoneRepo
import com.workouttv.shared.Stats
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HistoryScreen(onOpen: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val state by PhoneRepo.state.collectAsState()
    val program = PhoneRepo.program
    val today = LocalDate.now()
    val streak = Stats.streak(program, state, today)
    val (cDone, cTotal) = Stats.cycleProgress(program, state, today)
    val hit = Stats.goalHitRate(program, state)
    val sessions = state.sessions.values.sortedByDescending { it.date }
    val fmt = DateTimeFormatter.ofPattern("EEE, MMM d")

    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("History", color = P.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Streak", "$streak", Modifier.weight(1f))
                StatCard("This cycle", "$cDone/$cTotal", Modifier.weight(1f))
                StatCard("Goals hit", hit?.let { "$it%" } ?: "—", Modifier.weight(1f))
            }
        }
        if (sessions.isEmpty()) item { Text("Nothing logged yet.", color = P.Muted, fontSize = 15.sp) }
        items(sessions, key = { it.date }) { s ->
            val date = LocalDate.parse(s.date)
            val w = program.workout(s.planId)
            val summary = if (w != null) {
                var hitN = 0; var total = 0
                for (b in w.blocks) for (e in b.exercises) if (!e.timed) {
                    total++; if (Stats.hitGoal(e, b, s.exercises[e.id])) hitN++
                }
                "Goals hit $hitN of $total · ${Stats.itemsDone(w, s)} of ${Stats.itemsTotal(w)} done"
            } else {
                "${s.minutes ?: 0} min ${s.activity ?: ""}"
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = P.Card),
                modifier = Modifier.fillMaxWidth().clickable { onOpen(date) },
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row {
                        Text(date.format(fmt), color = P.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(if (s.finished) "Finished" else "In progress", color = if (s.finished) P.Done else P.Warn, fontSize = 13.sp)
                    }
                    Text(program.planName(s.planId), color = P.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(summary, color = P.Soft, fontSize = 14.sp)
                    if (s.note.isNotBlank()) Text(s.note, color = P.Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = P.Card), modifier = modifier) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = P.Muted, fontSize = 12.sp)
            Text(value, color = P.Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}
