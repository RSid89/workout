package com.workouttv.tv.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.workouttv.tv.TvRepo

enum class Screen(val label: String) {
    TODAY("Today"),
    WORKOUT("Workout mode"),
    WEEK("This week"),
    PROGRESS("Streaks & progress"),
    SETTINGS("Settings & pairing"),
}

@Composable
fun TvApp(onExit: () -> Unit) {
    TvTheme {
        val state by TvRepo.state.collectAsState()
        val lastSync by TvRepo.lastPhoneSync.collectAsState()
        val today = rememberToday()
        var screen by rememberSaveable { mutableStateOf(Screen.TODAY) }
        var menuOpen by rememberSaveable { mutableStateOf(false) }

        BackHandler {
            when {
                menuOpen -> menuOpen = false
                screen != Screen.TODAY -> screen = Screen.TODAY
                else -> menuOpen = true
            }
        }

        Box(Modifier.fillMaxSize().background(C.Bg)) {
            if (menuOpen) {
                MenuScreen(
                    current = screen,
                    state = state,
                    today = today,
                    onPick = { screen = it; menuOpen = false },
                    onExit = onExit,
                )
            } else when (screen) {
                Screen.TODAY -> TodayScreen(state, today, lastSync,
                    onStart = { screen = Screen.WORKOUT }, onMenu = { menuOpen = true })
                Screen.WORKOUT -> WorkoutScreen(state, today, lastSync)
                Screen.WEEK -> WeekScreen(state, today)
                Screen.PROGRESS -> ProgressScreen(state, today)
                Screen.SETTINGS -> SettingsScreen(state, lastSync)
            }
        }
    }
}
