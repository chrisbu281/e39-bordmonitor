package de.bordmonitor.app.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import de.bordmonitor.app.BordmonitorApp
import de.bordmonitor.app.ui.common.Fmt
import de.bordmonitor.core.maintenance.DueInfo
import de.bordmonitor.core.maintenance.DueStatus
import de.bordmonitor.core.maintenance.MaintenanceCalculator
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Prüft zweimal täglich alle Wartungspunkte und meldet, was bald oder überfällig ist.
 * Jede Fälligkeit wird pro Stufe (bald / überfällig) nur einmal gemeldet.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as BordmonitorApp).container
        val logbook = container.logbook
        val settings = container.settings
        val today = LocalDate.now()

        val notified = settings.notifiedReminders().toMutableSet()
        val stillRelevant = HashSet<String>()

        for (vehicle in logbook.vehicles.getAll()) {
            val km = logbook.currentOdometer(vehicle.id)
            for (item in logbook.maintenance.getItems(vehicle.id)) {
                val info = MaintenanceCalculator.due(item.toDomain(), today, km)
                if (info.status != DueStatus.SOON && info.status != DueStatus.OVERDUE) continue
                val key = "${item.id}:${info.status}:${info.dueDate}:${info.dueKm}"
                stillRelevant += key
                if (key in notified) continue
                ReminderNotifications.show(
                    applicationContext,
                    id = item.id.toInt(),
                    title = "${vehicle.name}: ${item.name} ${if (info.status == DueStatus.OVERDUE) "überfällig" else "bald fällig"}",
                    text = describe(info),
                )
                notified += key
            }
        }
        settings.setNotifiedReminders(notified intersect stillRelevant)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "maintenance-reminders"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<ReminderWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun describe(info: DueInfo): String = buildList {
            info.dueDate?.let { add("Fällig am ${Fmt.date(it)}") }
            info.dueKm?.let { add("bei ${Fmt.km(it)}") }
        }.joinToString(", ").ifEmpty { "Fälligkeit unbekannt" }
    }
}
