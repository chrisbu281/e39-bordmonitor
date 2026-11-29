package de.bordmonitor.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import de.bordmonitor.app.BordmonitorApp
import de.bordmonitor.app.reminders.ReminderNotifications
import de.bordmonitor.app.ui.theme.BordmonitorTheme

class MainActivity : ComponentActivity() {
    private val container get() = (application as BordmonitorApp).container

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !ReminderNotifications.canNotify(this)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            BordmonitorTheme { AppRoot() }
        }
    }

    // Live-Daten nur, solange die App sichtbar ist.
    override fun onStart() {
        super.onStart()
        container.link.start()
    }

    override fun onStop() {
        container.link.stop()
        super.onStop()
    }
}
