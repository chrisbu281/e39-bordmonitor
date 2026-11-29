package de.bordmonitor.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import de.bordmonitor.core.fuel.FuelEntry
import de.bordmonitor.core.maintenance.MaintenanceItem
import java.time.LocalDate

@Entity(tableName = "vehicles")
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "fuel_entries",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class FuelEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val epochDay: Long,
    val odometerKm: Int,
    val liters: Double,
    val totalPriceCents: Long,
    val fullTank: Boolean,
    val note: String,
) {
    fun toDomain() = FuelEntry(id, LocalDate.ofEpochDay(epochDay), odometerKm, liters, totalPriceCents, fullTank, note)

    companion object {
        fun from(vehicleId: Long, e: FuelEntry) = FuelEntryEntity(
            id = e.id, vehicleId = vehicleId, epochDay = e.date.toEpochDay(), odometerKm = e.odometerKm,
            liters = e.liters, totalPriceCents = e.totalPriceCents, fullTank = e.fullTank, note = e.note,
        )
    }
}

@Entity(
    tableName = "maintenance_items",
    foreignKeys = [ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("vehicleId")],
)
data class MaintenanceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val name: String,
    val intervalMonths: Int?,
    val intervalKm: Int?,
    val lastDoneEpochDay: Long?,
    val lastDoneKm: Int?,
    val dueAtEndOfMonth: Boolean,
    val notes: String,
) {
    fun toDomain() = MaintenanceItem(
        id = id, name = name, intervalMonths = intervalMonths, intervalKm = intervalKm,
        lastDoneDate = lastDoneEpochDay?.let(LocalDate::ofEpochDay), lastDoneKm = lastDoneKm,
        dueAtEndOfMonth = dueAtEndOfMonth, notes = notes,
    )

    companion object {
        fun from(vehicleId: Long, i: MaintenanceItem) = MaintenanceItemEntity(
            id = i.id, vehicleId = vehicleId, name = i.name, intervalMonths = i.intervalMonths,
            intervalKm = i.intervalKm, lastDoneEpochDay = i.lastDoneDate?.toEpochDay(), lastDoneKm = i.lastDoneKm,
            dueAtEndOfMonth = i.dueAtEndOfMonth, notes = i.notes,
        )
    }
}

/** Ein erledigter Service: was, wann, bei welchem Kilometerstand, womit (z. B. Ölsorte). */
@Entity(
    tableName = "service_records",
    foreignKeys = [
        ForeignKey(VehicleEntity::class, ["id"], ["vehicleId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(MaintenanceItemEntity::class, ["id"], ["itemId"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("vehicleId"), Index("itemId")],
)
data class ServiceRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vehicleId: Long,
    val itemId: Long?,
    val epochDay: Long,
    val odometerKm: Int?,
    val title: String,
    val notes: String,
    val costCents: Long?,
) {
    val date: LocalDate get() = LocalDate.ofEpochDay(epochDay)
}
