package de.bordmonitor.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {
    @Query("SELECT * FROM vehicles ORDER BY id")
    fun observeAll(): Flow<List<VehicleEntity>>

    @Query("SELECT * FROM vehicles ORDER BY id")
    suspend fun getAll(): List<VehicleEntity>

    @Insert
    suspend fun insert(vehicle: VehicleEntity): Long

    @Update
    suspend fun update(vehicle: VehicleEntity)
}

@Dao
interface FuelDao {
    @Query("SELECT * FROM fuel_entries WHERE vehicleId = :vehicleId ORDER BY odometerKm DESC")
    fun observe(vehicleId: Long): Flow<List<FuelEntryEntity>>

    @Query("SELECT * FROM fuel_entries WHERE vehicleId = :vehicleId ORDER BY odometerKm")
    suspend fun getAll(vehicleId: Long): List<FuelEntryEntity>

    @Query("SELECT MAX(odometerKm) FROM fuel_entries WHERE vehicleId = :vehicleId")
    suspend fun maxOdometer(vehicleId: Long): Int?

    @Upsert
    suspend fun upsert(entry: FuelEntryEntity): Long

    @Query("DELETE FROM fuel_entries WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface MaintenanceDao {
    @Query("SELECT * FROM maintenance_items WHERE vehicleId = :vehicleId ORDER BY name")
    fun observeItems(vehicleId: Long): Flow<List<MaintenanceItemEntity>>

    @Query("SELECT * FROM maintenance_items WHERE vehicleId = :vehicleId ORDER BY name")
    suspend fun getItems(vehicleId: Long): List<MaintenanceItemEntity>

    @Query("SELECT * FROM service_records WHERE vehicleId = :vehicleId ORDER BY epochDay DESC, id DESC")
    fun observeRecords(vehicleId: Long): Flow<List<ServiceRecordEntity>>

    @Query("SELECT * FROM service_records WHERE vehicleId = :vehicleId ORDER BY epochDay DESC, id DESC")
    suspend fun getRecords(vehicleId: Long): List<ServiceRecordEntity>

    @Query("SELECT MAX(odometerKm) FROM service_records WHERE vehicleId = :vehicleId")
    suspend fun maxRecordOdometer(vehicleId: Long): Int?

    /**
     * Echtes Upsert. REPLACE würde die Zeile löschen und neu anlegen; der Fremdschlüssel
     * (ON DELETE SET NULL) würde dabei die Verknüpfung aller Verlaufseinträge kappen.
     */
    @Upsert
    suspend fun upsertItem(item: MaintenanceItemEntity): Long

    @Insert
    suspend fun insertItems(items: List<MaintenanceItemEntity>)

    @Query("DELETE FROM maintenance_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Insert
    suspend fun insertRecord(record: ServiceRecordEntity): Long

    @Query("DELETE FROM service_records WHERE id = :id")
    suspend fun deleteRecord(id: Long)

    /** Service eintragen und den Wartungspunkt auf diesen Stand setzen. */
    @Transaction
    suspend fun markDone(item: MaintenanceItemEntity, record: ServiceRecordEntity) {
        upsertItem(item)
        insertRecord(record)
    }
}
