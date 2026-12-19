package com.eyeoftheworld.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.eyeoftheworld.app.ai.configureAppCheck
import com.eyeoftheworld.app.ui.EyeOfTheWorldScreen
import com.eyeoftheworld.app.ui.theme.EyeOfTheWorldTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            EyeOfTheWorldTheme {
                EyeOfTheWorldScreen()
            }
        }
    }
}
