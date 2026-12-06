package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.example.firebase.configureAppCheck
import com.example.notifications.NotificationChannels
import com.example.ui.MemoryBridgeApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent before Compose UI or Firebase calls
        configureAppCheck(this, intent)

        // STEP 2: Prepare Android notification channels for reminders and emergency care alerts
        NotificationChannels.ensureChannels(this)

        // STEP 3: Render MemoryBridge AI with full Edge-to-Edge insets and live Stage 8 Theme & Locale
        enableEdgeToEdge()
        setContent {
            // Provide the real ComponentActivity directly at the root so every screen,
            // including photo-picker screens, can access the Activity Result Registry.
            CompositionLocalProvider(
                LocalActivityResultRegistryOwner provides this@MainActivity
            ) {
                MemoryBridgeApp()
            }
        }
    }
}
