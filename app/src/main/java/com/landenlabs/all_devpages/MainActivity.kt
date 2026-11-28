package com.landenlabs.all_devpages

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.landenlabs.all_devpages.app.DevPagesApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        com.landenlabs.all_devpages.app.Telemetry.init(
            applicationContext,
            getSharedPreferences("devpages", MODE_PRIVATE).getBoolean("shareTelemetry", true),
        )
        setContent { DevPagesApp() }
    }
}
