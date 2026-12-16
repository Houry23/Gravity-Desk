package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.firebase.configureAppCheck
import com.example.service.ReminderNotificationHelper
import com.example.ui.GravityDeskApp
import com.example.ui.theme.GravityDeskTheme

class MainActivity : ComponentActivity() {

    private var pendingPortalUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI or ViewModels.
        configureAppCheck(this, intent)

        // Ensure notification channel exists for local agent reminders.
        ReminderNotificationHelper.ensureChannel(this)
        pendingPortalUrl = intent?.getStringExtra(ReminderNotificationHelper.EXTRA_URL)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            GravityDeskTheme {
                GravityDeskApp(
                    launchPortalUrlFromNotification = pendingPortalUrl,
                    onConsumedLaunchPortalUrl = { pendingPortalUrl = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val url = intent.getStringExtra(ReminderNotificationHelper.EXTRA_URL)
        if (!url.isNullOrBlank()) {
            pendingPortalUrl = url
        }
    }
}
