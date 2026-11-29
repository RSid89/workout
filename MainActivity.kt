package com.workouttv.tv

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.workouttv.tv.ui.TvApp

class MainActivity : ComponentActivity() {
    private var server: TvServer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TvRepo.init(applicationContext)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { TvApp(onExit = { finish() }) }
    }

    override fun onStart() {
        super.onStart()
        server = TvServer(applicationContext).also { it.begin() }
    }

    override fun onStop() {
        server?.end()
        server = null
        super.onStop()
    }
}
