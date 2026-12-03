package com.workouttv.phone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.workouttv.phone.ui.HistoryScreen
import com.workouttv.phone.ui.P
import com.workouttv.phone.ui.PhoneTheme
import com.workouttv.phone.ui.SettingsScreen
import com.workouttv.phone.ui.TodayScreen
import com.workouttv.shared.ExerciseLog
import com.workouttv.shared.SetLog
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Renders the phone screens at roughly Pixel 10 size into /screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val day = LocalDate.parse("2026-11-29")

    @Before fun setUp() {
        PhoneRepo.init(ApplicationProvider.getApplicationContext())
        PhoneRepo.updateSession(LocalDate.parse("2026-11-25"), "A") {
            it.copy(finishedAt = 1, exercises = mapOf("A_incline_press" to ExerciseLog(listOf(SetLog(10, 20), SetLog(10, 20), SetLog(9, 20)), done = true)))
        }
        PhoneRepo.updateSession(day, "C") {
            it.copy(exercises = mapOf(
                "C_warmup" to ExerciseLog(done = true, minutes = 5),
                "C_bss" to ExerciseLog(listOf(SetLog(10, 10), SetLog(9, 10)), note = ""),
            ))
        }
    }

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { PhoneTheme { Box(Modifier.fillMaxSize().background(P.Bg)) { content() } } }
        repeat(15) { rule.mainClock.advanceTimeBy(100) }
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }
        File(dir, "phone-$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun today() = shot("1-today") { TodayScreen(day, {}, {}, {}) }
    @Test fun rest() = shot("2-rest-day") { TodayScreen(LocalDate.parse("2026-12-03"), {}, {}, {}) }
    @Test fun history() = shot("3-history") { HistoryScreen({}) }
    @Test fun settings() = shot("4-settings") { SettingsScreen(0, {}) }
}
