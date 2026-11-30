package com.workouttv.phone.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.PermissionController
import com.workouttv.phone.Health
import com.workouttv.phone.HealthResult
import com.workouttv.phone.PhoneRepo
import com.workouttv.shared.Schedule
import kotlinx.coroutines.launch
import java.time.LocalDate

object P {
    val Bg = Color(0xFF0E1116)
    val Card = Color(0xFF161B22)
    val Card2 = Color(0xFF1F2630)
    val Text = Color(0xFFF2F4F7)
    val Soft = Color(0xFFC4CBD5)
    val Muted = Color(0xFF9AA4B2)
    val Line = Color(0xFF4A5361)
    val Done = Color(0xFF7FD1AE)
    val Accent = Color(0xFFC6F432)
    val Warn = Color(0xFFFFB86B)
}

@Composable
fun PhoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = P.Accent, onPrimary = P.Bg, secondary = P.Done, onSecondary = P.Bg,
            background = P.Bg, onBackground = P.Text, surface = P.Bg, onSurface = P.Text,
            surfaceVariant = P.Card, onSurfaceVariant = P.Soft, surfaceContainer = P.Card,
            secondaryContainer = P.Card2, onSecondaryContainer = P.Text, outline = P.Line,
        ),
        content = content,
    )
}

@Composable
fun PhoneApp() {
    PhoneTheme {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val snackbar = remember { SnackbarHostState() }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var day by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
        var healthTick by remember { mutableIntStateOf(0) }

        val askHealth = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
            healthTick++
        }
        val requestHealth = { askHealth.launch(Health.permissions) }

        /** Finish a day: mark it done, then try to save it to Health Connect. */
        val finish: (LocalDate) -> Unit = { date ->
            PhoneRepo.updateSession(date, planIdFor(date)) { it.copy(finishedAt = System.currentTimeMillis()) }
            scope.launch {
                val s = PhoneRepo.state.value.sessions[date.toString()] ?: return@launch
                val program = PhoneRepo.program
                val w = program.workout(s.planId)
                val title = w?.let { "${it.name}: ${it.subtitle}" } ?: program.rest(s.planId)?.name ?: "Workout"
                val minutes = w?.minutes ?: s.minutes ?: 30
                val result = Health.save(context, s, title, minutes, s.note)
                if (result == HealthResult.SAVED || result == HealthResult.ALREADY_RECORDED) {
                    PhoneRepo.updateSession(date, s.planId) { it.copy(healthSaved = true) }
                }
                val msg = when (result) {
                    HealthResult.SAVED -> "Saved to Google Health"
                    HealthResult.ALREADY_RECORDED -> "Finished. Your Fitbit already recorded this workout, so nothing was added."
                    HealthResult.NO_PERMISSION -> "Finished. Allow Health Connect access to save it to Google Health."
                    HealthResult.UNAVAILABLE -> "Finished. Health Connect isn't available on this phone."
                    HealthResult.FAILED -> "Finished, but saving to Google Health failed."
                }
                val r = snackbar.showSnackbar(msg, actionLabel = if (result == HealthResult.NO_PERMISSION) "Allow" else null)
                if (r == SnackbarResult.ActionPerformed) requestHealth()
            }
        }

        Scaffold(
            containerColor = P.Bg,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                NavigationBar(containerColor = P.Card) {
                    val colors = NavigationBarItemDefaults.colors(indicatorColor = P.Accent, selectedIconColor = P.Bg,
                        selectedTextColor = P.Text, unselectedIconColor = P.Muted, unselectedTextColor = P.Muted)
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, colors = colors,
                        icon = { Icon(Icons.Filled.DateRange, null) }, label = { Text("Today") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, colors = colors,
                        icon = { Icon(Icons.AutoMirrored.Filled.List, null) }, label = { Text("History") })
                    NavigationBarItem(selected = tab == 2, onClick = { tab = 2 }, colors = colors,
                        icon = { Icon(Icons.Filled.Settings, null) }, label = { Text("Settings") })
                }
            },
        ) { pad ->
            val m = Modifier.padding(pad)
            when (tab) {
                0 -> TodayScreen(LocalDate.parse(day), onDay = { day = it.toString() }, onFinish = finish,
                    onOpenSettings = { tab = 2 }, modifier = m)
                1 -> HistoryScreen(onOpen = { day = it.toString(); tab = 0 }, modifier = m)
                else -> SettingsScreen(healthTick, onRequestHealth = requestHealth, modifier = m)
            }
        }
    }
}

fun planIdFor(date: LocalDate): String {
    val st = PhoneRepo.state.value
    return Schedule.planFor(PhoneRepo.program, Schedule.parseDate(st.startDate), date).planId
}
