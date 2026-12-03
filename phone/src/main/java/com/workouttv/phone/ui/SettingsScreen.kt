package com.workouttv.phone.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.workouttv.phone.Health
import com.workouttv.phone.LinkPhase
import com.workouttv.phone.PhoneRepo
import java.text.DateFormat
import java.time.LocalDate
import java.util.Date

@Composable
fun SettingsScreen(healthTick: Int, onRequestHealth: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val state by PhoneRepo.state.collectAsState()
    val status by PhoneRepo.status.collectAsState()
    var code by remember { mutableStateOf(PhoneRepo.pairCode.orEmpty()) }
    var host by remember { mutableStateOf(PhoneRepo.host.orEmpty()) }
    var start by remember(state.startDate) { mutableStateOf(state.startDate) }
    var startError by remember { mutableStateOf(false) }
    var healthState by remember { mutableStateOf("Checking…") }
    LaunchedEffect(healthTick) {
        healthState = when {
            !Health.available(context) -> "Health Connect isn't available on this phone."
            Health.hasPermissions(context) -> "Ready. Finished workouts are saved to Google Health."
            else -> "Access needed."
        }
    }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?" }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", color = P.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)

        Section("TV connection") {
            val text = when (status.phase) {
                LinkPhase.CONNECTED -> "Connected to ${status.host}" + (status.lastSync?.let { " · synced " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(it)) } ?: "")
                LinkPhase.SEARCHING -> "Looking for the TV on your Wi-Fi…"
                LinkPhase.OFFLINE -> "Found the TV at ${status.host} but can't reach it. Is the Workout TV app open?"
                LinkPhase.WRONG_CODE -> "The TV rejected the code. Check Settings & pairing on the TV."
                LinkPhase.NOT_PAIRED -> "Open Workout TV › Menu › Settings & pairing and enter the 6-digit code here."
            }
            Text(text, color = P.Soft, fontSize = 14.sp)
            OutlinedTextField(
                value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) },
                label = { Text("Pairing code") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { PhoneRepo.setPairCode(code) }, enabled = code.length == 6) { Text("Save code") }
                OutlinedButton(onClick = { PhoneRepo.searchAgain() }) { Text("Search again") }
            }
            OutlinedTextField(
                value = host, onValueChange = { host = it.trim() },
                label = { Text("TV address (only if it isn't found)") }, singleLine = true,
                placeholder = { Text("e.g. 192.168.1.40") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { PhoneRepo.setManualHost(host) }, enabled = host.isNotBlank()) { Text("Use this address") }
        }

        Section("Program") {
            Text(PhoneRepo.program.name, color = P.Soft, fontSize = 14.sp)
            Text("The week containing the start date is Week 1. Changing it updates the TV too.", color = P.Muted, fontSize = 13.sp)
            OutlinedTextField(
                value = start, onValueChange = { start = it; startError = false },
                label = { Text("Start date (yyyy-mm-dd)") }, singleLine = true, isError = startError,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = {
                val d = runCatching { LocalDate.parse(start.trim()) }.getOrNull()
                if (d == null) startError = true else PhoneRepo.setStartDate(d)
            }, enabled = start != state.startDate) { Text("Save start date") }
        }

        Section("Google Health") {
            Text(healthState, color = P.Soft, fontSize = 14.sp)
            Text("When you finish a workout, the app first checks whether your Fitbit already recorded one at that time, so you won't get duplicates.",
                color = P.Muted, fontSize = 13.sp)
            if (Health.available(context)) OutlinedButton(onClick = onRequestHealth) { Text("Allow Health Connect access") }
        }

        Text("Version $version", color = P.Muted, fontSize = 12.sp)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = P.Card)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, color = P.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
