package de.bordmonitor.app.data

import de.bordmonitor.core.maintenance.MaintenanceCalculator
import de.bordmonitor.core.vehicle.bestOdometer

/** Fahrzeuge, Tankbuch und Wartungsbuch an einer Stelle. */
class Logbook(private val db: AppDatabase, private val settings: AppSettings) {
    val vehicles = db.vehicles()
    val fuel = db.fuel()
    val maintenance = db.maintenance()

    /** Beim ersten Start: ein Fahrzeug mit den Standard-Wartungspunkten anlegen. */
    suspend fun ensureSeeded() {
        val all = vehicles.getAll()
        if (all.isEmpty()) {
            val id = addVehicle("BMW E39 530i")
            settings.selectVehicle(id)
        } else if (all.none { it.id == settings.selectedVehicleId.value }) {
            settings.selectVehicle(all.first().id)
        }
    }

    suspend fun addVehicle(name: String): Long {
        val id = vehicles.insert(VehicleEntity(name = name))
        maintenance.insertItems(
            MaintenanceCalculator.defaultTemplates.map {
                MaintenanceItemEntity(
                    vehicleId = id, name = it.name, intervalMonths = it.intervalMonths, intervalKm = it.intervalKm,
                    lastDoneEpochDay = null, lastDoneKm = null, dueAtEndOfMonth = it.dueAtEndOfMonth, notes = it.notes,
                )
            },
        )
        return id
    }

    /** Bester bekannter Kilometerstand eines Fahrzeugs aus echten Daten (nie aus der Simulation). */
    suspend fun currentOdometer(vehicleId: Long): Int? = bestOdometer(
        settings.lastKnownOdometer(vehicleId),
        fuel.maxOdometer(vehicleId),
        maintenance.maxRecordOdometer(vehicleId),
        maintenance.getItems(vehicleId).mapNotNull { it.lastDoneKm }.maxOrNull(),
    )
}
