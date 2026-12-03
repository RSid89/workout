package com.workouttv.tv

import android.app.PictureInPictureParams
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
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
            TvApp(
                onExit = { finish() },
                inPip = inPip.value,
                onScreen = { screen = it; updatePipParams() },
                onShrink = { enterPip(fromUser = true) },
            )
        }
    }

    private fun pipParams(): PictureInPictureParams {
        val b = PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(screen == Screen.WORKOUT)
        return b.build()
    }

    /** Lets Android shrink workout mode to the corner by itself when you go Home (Android 12+). */
    private fun updatePipParams() {
        if (!TvRepo.pipSupported) return
        try {
            setPictureInPictureParams(pipParams())
        } catch (e: Exception) {
            Log.w(TAG, "Could not set corner-window options", e)
        }
    }

    private fun enterPip(fromUser: Boolean) {
        if (isInPictureInPictureMode) return
        if (!TvRepo.pipSupported) {
            if (fromUser) toast("This TV doesn't support corner windows.")
            return
        }
        try {
            if (!enterPictureInPictureMode(pipParams())) toast("The TV declined the corner window.")
        } catch (e: Exception) {
            Log.w(TAG, "Corner window failed", e)
            toast("Corner window failed: ${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** Pressing Home (or opening another app) during workout mode shrinks it to a corner window. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (screen == Screen.WORKOUT) enterPip(fromUser = false)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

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

    companion object { private const val TAG = "MainActivity" }
}
