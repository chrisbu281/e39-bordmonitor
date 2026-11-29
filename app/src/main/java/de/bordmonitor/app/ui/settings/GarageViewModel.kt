package de.bordmonitor.app.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.bordmonitor.app.AppContainer
import de.bordmonitor.app.data.VehicleEntity
import de.bordmonitor.app.export.CsvExport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Fahrzeuge, Einstellungen, Simulation und Export. */
class GarageViewModel(private val container: AppContainer) : ViewModel() {
    private val logbook = container.logbook
    private val settings = container.settings

    val vehicles: StateFlow<List<VehicleEntity>> =
        logbook.vehicles.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val selectedId: StateFlow<Long> = settings.selectedVehicleId
    val warmOilC: StateFlow<Double> = settings.warmOilC
    val simulationSpeed: StateFlow<Int> = settings.simulationSpeed
    val linkLabel: StateFlow<String> = settings.simulationSpeed
        .map { "Quelle: Simulation $it×" }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun select(id: Long) = settings.selectVehicle(id)

    fun addVehicle(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = logbook.addVehicle(name.trim())
            settings.selectVehicle(id)
        }
    }

    fun renameVehicle(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { logbook.vehicles.update(VehicleEntity(id, name.trim())) }
    }

    fun setWarmOilC(v: Double) = settings.setWarmOilC(v)
    fun setSimulationSpeed(v: Int) = settings.setSimulationSpeed(v)
    fun restartSimulation() = container.simulatedLink.restart()
    fun clearMessage() {
        _message.value = null
    }

    fun exportFuel(uri: Uri, resolver: ContentResolver) = export(uri, resolver, "Tankbuch") { out, vehicle ->
        CsvExport.writeFuel(out, vehicle.name, logbook.fuel.getAll(vehicle.id))
    }

    fun exportMaintenance(uri: Uri, resolver: ContentResolver) = export(uri, resolver, "Wartungsbuch") { out, vehicle ->
        CsvExport.writeMaintenance(out, vehicle.name, logbook.maintenance.getItems(vehicle.id), logbook.maintenance.getRecords(vehicle.id))
    }

    private fun export(
        uri: Uri,
        resolver: ContentResolver,
        what: String,
        write: suspend (java.io.OutputStream, VehicleEntity) -> Unit,
    ) {
        viewModelScope.launch {
            _message.value = try {
                withContext(Dispatchers.IO) {
                    val vehicle = logbook.vehicles.getAll().first { it.id == settings.selectedVehicleId.value }
                    resolver.openOutputStream(uri, "wt")?.use { write(it, vehicle) }
                        ?: error("Datei ließ sich nicht öffnen")
                }
                "$what exportiert."
            } catch (e: Exception) {
                "Export fehlgeschlagen: ${e.message}"
            }
        }
    }
}
