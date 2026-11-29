package de.bordmonitor.app.ui.maintenance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.bordmonitor.app.AppContainer
import de.bordmonitor.app.data.MaintenanceItemEntity
import de.bordmonitor.app.data.ServiceRecordEntity
import de.bordmonitor.core.maintenance.DueInfo
import de.bordmonitor.core.maintenance.DueStatus
import de.bordmonitor.core.maintenance.MaintenanceCalculator
import de.bordmonitor.core.maintenance.MaintenanceItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class MaintenanceUiState(
    val vehicleId: Long = 0,
    val due: List<DueInfo> = emptyList(),
    val records: List<ServiceRecordEntity> = emptyList(),
    val itemNames: Map<Long, String> = emptyMap(),
    val currentOdometer: Int? = null,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MaintenanceViewModel(container: AppContainer) : ViewModel() {
    private val logbook = container.logbook
    private val dao = logbook.maintenance

    val state: StateFlow<MaintenanceUiState> = container.settings.selectedVehicleId
        .flatMapLatest { id ->
            combine(dao.observeItems(id), dao.observeRecords(id), logbook.fuel.observe(id)) { items, records, _ ->
                val km = logbook.currentOdometer(id)
                val today = LocalDate.now()
                MaintenanceUiState(
                    vehicleId = id,
                    due = MaintenanceCalculator.sortByUrgency(items.map { MaintenanceCalculator.due(it.toDomain(), today, km) }),
                    records = records,
                    itemNames = items.associate { it.id to it.name },
                    currentOdometer = km,
                    loaded = true,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MaintenanceUiState())

    val dueCount: StateFlow<Int> = state
        .map { s -> s.due.count { it.status == DueStatus.SOON || it.status == DueStatus.OVERDUE } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun saveItem(item: MaintenanceItem) {
        val vehicleId = state.value.vehicleId
        viewModelScope.launch { dao.upsertItem(MaintenanceItemEntity.from(vehicleId, item)) }
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch { dao.deleteItem(id) }
    }

    /** Wartungspunkt erledigt: Stand übernehmen und im Verlauf festhalten. */
    fun markDone(item: MaintenanceItem, date: LocalDate, km: Int?, notes: String, costCents: Long?) {
        val vehicleId = state.value.vehicleId
        val updated = item.copy(lastDoneDate = date, lastDoneKm = km ?: item.lastDoneKm)
        viewModelScope.launch {
            dao.markDone(
                MaintenanceItemEntity.from(vehicleId, updated),
                ServiceRecordEntity(
                    vehicleId = vehicleId, itemId = item.id, epochDay = date.toEpochDay(), odometerKm = km,
                    title = item.name, notes = notes, costCents = costCents,
                ),
            )
        }
    }

    /** Arbeit ohne festen Wartungspunkt, z. B. neue Bremsbeläge. */
    fun addRecord(title: String, date: LocalDate, km: Int?, notes: String, costCents: Long?) {
        val vehicleId = state.value.vehicleId
        viewModelScope.launch {
            dao.insertRecord(
                ServiceRecordEntity(
                    vehicleId = vehicleId, itemId = null, epochDay = date.toEpochDay(), odometerKm = km,
                    title = title, notes = notes, costCents = costCents,
                ),
            )
        }
    }

    fun deleteRecord(id: Long) {
        viewModelScope.launch { dao.deleteRecord(id) }
    }
}
