package com.workouttv.tv

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.workouttv.shared.AppState
import com.workouttv.shared.ExerciseLog
import com.workouttv.shared.SessionLog
import com.workouttv.shared.SetLog
import com.workouttv.tv.ui.C
import com.workouttv.tv.ui.MenuScreen
import com.workouttv.tv.ui.ProgressScreen
import com.workouttv.tv.ui.Screen
import com.workouttv.tv.ui.SettingsScreen
import com.workouttv.tv.ui.TodayScreen
import com.workouttv.tv.ui.TvTheme
import com.workouttv.tv.ui.WeekScreen
import com.workouttv.tv.ui.WorkoutScreen
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Renders each TV screen at 1920×1080 into /screenshots for a visual check. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val today = LocalDate.parse("2026-11-29")
    private lateinit var state: AppState

    @Before fun setUp() {
        TvRepo.init(ApplicationProvider.getApplicationContext())
        val now = System.currentTimeMillis()
        state = TvRepo.mergeFromPhone(AppState(
            startDate = "2026-11-29", startDateUpdatedAt = 1,
            sessions = mapOf(
                "2026-11-29" to SessionLog(
                    date = "2026-11-29", planId = "C", startedAt = now - 19 * 60_000, updatedAt = now,
                    exercises = mapOf(
                        "C_warmup" to ExerciseLog(done = true, minutes = 5),
                        "C_bss" to ExerciseLog(listOf(SetLog(10, 10), SetLog(9, 10), SetLog(9, 10)), done = true),
                        "C_ytw" to ExerciseLog(listOf(SetLog(8), SetLog(8), SetLog(8)), done = true),
                        "C_kb_clean_press" to ExerciseLog(listOf(SetLog(8, 20))),
                    ),
                ),
                "2026-11-25" to SessionLog("2026-11-25", "A", finishedAt = 1, updatedAt = 1, exercises = mapOf(
                    "A_incline_press" to ExerciseLog(listOf(SetLog(10, 20), SetLog(10, 20), SetLog(9, 20)), done = true))),
                "2026-11-27" to SessionLog("2026-11-27", "B", finishedAt = 1, updatedAt = 1),
            ),
        ))
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { TvTheme { Box(Modifier.fillMaxSize().background(C.Bg)) { content() } } }
        repeat(15) { rule.mainClock.advanceTimeBy(100) }
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }
        File(dir, "tv-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val sync get() = System.currentTimeMillis()

    @Test fun today() = shot("1-today") { TodayScreen(state, today, sync, {}, {}) }
    @Test fun workout() = shot("2-workout-mode") { WorkoutScreen(state, today, sync) }
    @Test fun week() = shot("3-week") { WeekScreen(state, today) }
    @Test fun progress() = shot("4-progress") { ProgressScreen(state, today) }
    @Test fun settings() = shot("5-settings") { SettingsScreen(state, sync) }
    @Test fun menu() = shot("6-menu") { MenuScreen(Screen.TODAY, state, today, {}, {}) }
    @Test @Config(qualifiers = "w240dp-h135dp-xhdpi") fun pip() = shot("8-corner-window") { WorkoutScreen(state, today, sync, compact = true) }
    @Test fun restDay() = shot("7-rest-day") { TodayScreen(state, LocalDate.parse("2026-12-03"), null, {}, {}) }
}
