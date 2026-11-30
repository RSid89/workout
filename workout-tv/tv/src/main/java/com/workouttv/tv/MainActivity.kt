package com.workouttv.tv

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import com.workouttv.tv.ui.Screen
import com.workouttv.tv.ui.TvApp

class MainActivity : ComponentActivity() {
    private var server: TvServer? = null
    private val inPip = mutableStateOf(false)
    private var screen = Screen.TODAY

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TvRepo.init(applicationContext)
        TvRepo.pipSupported = packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        addOnPictureInPictureModeChangedListener { inPip.value = it.isInPictureInPictureMode }
        setContent {
            TvApp(onExit = { finish() }, inPip = inPip.value, onScreen = { screen = it })
        }
    }

    /** Pressing Home (or opening another app) during workout mode shrinks it to a corner window. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (TvRepo.pipSupported && screen == Screen.WORKOUT && !isInPictureInPictureMode) {
            runCatching {
                enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
            }
        }
    }

    // The server runs while the app is visible, including as a corner window (paused, not stopped).
    override fun onStart() {
        super.onStart()
        if (server == null) server = TvServer(applicationContext).also { it.begin() }
    }

    override fun onStop() {
        server?.end()
        server = null
        super.onStop()
    }
}
