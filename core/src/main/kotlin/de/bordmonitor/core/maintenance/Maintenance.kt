package de.bordmonitor.core.maintenance

import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class MaintenanceItem(
    val id: Long,
    val name: String,
    val intervalMonths: Int?,
    val intervalKm: Int?,
    val lastDoneDate: LocalDate?,
    val lastDoneKm: Int?,
    /** Fällig erst zum Monatsende, wie die HU-Plakette. */
    val dueAtEndOfMonth: Boolean = false,
    val notes: String = "",
)

enum class DueStatus { OK, SOON, OVERDUE, UNKNOWN }

data class DueInfo(
    val item: MaintenanceItem,
    val dueDate: LocalDate?,
    val dueKm: Int?,
    val daysLeft: Long?,
    val kmLeft: Int?,
    val status: DueStatus,
)

data class DueThresholds(val soonDays: Int = 30, val soonKm: Int = 1000)

/** Vorlage für ein neues Fahrzeug. Intervalle sind Vorschläge und gehören angepasst. */
data class MaintenanceTemplate(
    val name: String,
    val intervalMonths: Int?,
    val intervalKm: Int?,
    val dueAtEndOfMonth: Boolean = false,
    val notes: String = "",
)

object MaintenanceCalculator {

    val defaultTemplates = listOf(
        MaintenanceTemplate("HU/AU (TÜV)", intervalMonths = 24, intervalKm = null, dueAtEndOfMonth = true),
        MaintenanceTemplate(
            "Ölwechsel", intervalMonths = 12, intervalKm = 10_000,
            notes = "Vorschlag. An Öl und Fahrweise anpassen.",
        ),
        MaintenanceTemplate("Bremsflüssigkeit", intervalMonths = 24, intervalKm = null),
    )

    fun due(
        item: MaintenanceItem,
        today: LocalDate,
        currentKm: Int?,
        thresholds: DueThresholds = DueThresholds(),
    ): DueInfo {
        val dueDate = if (item.intervalMonths != null && item.lastDoneDate != null) {
            val d = item.lastDoneDate.plusMonths(item.intervalMonths.toLong())
            if (item.dueAtEndOfMonth) d.withDayOfMonth(d.lengthOfMonth()) else d
        } else null
        val dueKm = if (item.intervalKm != null && item.lastDoneKm != null) item.lastDoneKm + item.intervalKm else null

        val daysLeft = dueDate?.let { ChronoUnit.DAYS.between(today, it) }
        val kmLeft = if (dueKm != null && currentKm != null) dueKm - currentKm else null

        val status = when {
            daysLeft == null && kmLeft == null -> DueStatus.UNKNOWN
            (daysLeft != null && daysLeft < 0) || (kmLeft != null && kmLeft < 0) -> DueStatus.OVERDUE
            (daysLeft != null && daysLeft <= thresholds.soonDays) ||
                (kmLeft != null && kmLeft <= thresholds.soonKm) -> DueStatus.SOON
            else -> DueStatus.OK
        }
        return DueInfo(item, dueDate, dueKm, daysLeft, kmLeft, status)
    }

    /** Dringendes zuerst: überfällig, bald fällig, in Ordnung, unbekannt. */
    fun sortByUrgency(infos: List<DueInfo>): List<DueInfo> = infos.sortedWith(
        compareBy<DueInfo> {
            when (it.status) {
                DueStatus.OVERDUE -> 0
                DueStatus.SOON -> 1
                DueStatus.OK -> 2
                DueStatus.UNKNOWN -> 3
            }
        }.thenBy { it.daysLeft ?: Long.MAX_VALUE }.thenBy { it.kmLeft ?: Int.MAX_VALUE },
    )
}
