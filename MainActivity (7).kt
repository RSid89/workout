package com.workouttv.phone

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.workouttv.phone.ui.PhoneApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PhoneRepo.init(applicationContext)
        enableEdgeToEdge()
        setContent { PhoneApp() }
    }

    override fun onStart() {
        super.onStart()
        PhoneRepo.onForeground()
    }

    override fun onStop() {
        PhoneRepo.onBackground()
        super.onStop()
    }
}
