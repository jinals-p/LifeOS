package com.lifeos

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.edit
import androidx.compose.ui.Modifier
import com.lifeos.core.navigation.LifeOsApp
import com.lifeos.core.designsystem.LifeOsTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var notificationDestination by mutableStateOf<String?>(null)
    private var notificationRelatedId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            val systemDarkAppearance = isSystemInDarkTheme()
            var darkAppearance by rememberSaveable {
                mutableStateOf(getSharedPreferences("lifeos_settings", MODE_PRIVATE).getBoolean("dark_appearance", systemDarkAppearance))
            }
            LifeOsTheme(darkTheme = darkAppearance) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    LifeOsApp(
                        darkAppearance = darkAppearance,
                        onDarkAppearanceChange = { dark ->
                            darkAppearance = dark
                            getSharedPreferences("lifeos_settings", MODE_PRIVATE).edit { putBoolean("dark_appearance", dark) }
                        },
                        notificationDestination = notificationDestination,
                        notificationRelatedId = notificationRelatedId,
                        onNotificationHandled = { notificationDestination = null; notificationRelatedId = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readNotificationIntent(intent)
    }

    private fun readNotificationIntent(intent: android.content.Intent?) {
        notificationDestination = intent?.getStringExtra(com.lifeos.core.reminders.ReminderAlarmScheduler.EXTRA_DESTINATION)
        notificationRelatedId = intent?.getLongExtra(com.lifeos.core.reminders.ReminderAlarmScheduler.EXTRA_RELATED_ID, -1L)
            ?.takeIf { it > 0L }
    }
}
