package com.lifeos

import android.app.Application
import com.lifeos.core.reminders.ReminderAlarmScheduler
import com.lifeos.core.reminders.ReminderStartupEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class LifeOsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val scheduler = EntryPointAccessors.fromApplication(this, ReminderStartupEntryPoint::class.java).reminderScheduler()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { scheduler.rescheduleEnabledReminders() }
    }
}
