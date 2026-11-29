package de.bordmonitor.app

import android.app.Application
import de.bordmonitor.app.reminders.ReminderNotifications
import de.bordmonitor.app.reminders.ReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class BordmonitorApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        ReminderNotifications.createChannel(this)
        scheduleReminders()
        appScope.launch { container.logbook.ensureSeeded() }
    }

    protected open fun scheduleReminders() = ReminderWorker.schedule(this)
}
