package de.bordmonitor.app.ui.fuel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.bordmonitor.app.AppContainer
import de.bordmonitor.app.data.FuelEntryEntity
import de.bordmonitor.core.fuel.FuelEntry
import de.bordmonitor.core.fuel.FuelLogCalculator
import de.bordmonitor.core.fuel.FuelSummary
import de.bordmonitor.core.fuel.FuelValidationError
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FuelUiState(
    val vehicleId: Long = 0,
    val summary: FuelSummary = FuelLogCalculator.analyze(emptyList()),
    val currentOdometer: Int? = null,
    val loaded: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FuelViewModel(container: AppContainer) : ViewModel() {
    private val logbook = container.logbook

    val state: StateFlow<FuelUiState> = container.settings.selectedVehicleId
        .flatMapLatest { id ->
            logbook.fuel.observe(id).map { rows ->
                FuelUiState(id, FuelLogCalculator.analyze(rows.map { it.toDomain() }), logbook.currentOdometer(id), loaded = true)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FuelUiState())

    /** Speichert, wenn gültig. Gibt sonst die Fehler zurück und speichert nichts. */
    fun save(entry: FuelEntry): List<FuelValidationError> {
        val current = state.value
        val errors = FuelLogCalculator.validate(entry, current.summary.entries.map { it.entry })
        if (errors.isEmpty()) {
            viewModelScope.launch { logbook.fuel.upsert(FuelEntryEntity.from(current.vehicleId, entry)) }
        }
        return errors
    }

    fun delete(id: Long) {
        viewModelScope.launch { logbook.fuel.delete(id) }
    }
}
