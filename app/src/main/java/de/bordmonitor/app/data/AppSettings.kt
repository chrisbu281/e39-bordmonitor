package de.bordmonitor.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Kleine Einstellungen. Fahrtenbuch-Daten liegen in der Datenbank, nicht hier. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _selectedVehicleId = MutableStateFlow(prefs.getLong(KEY_VEHICLE, 0L))
    val selectedVehicleId: StateFlow<Long> = _selectedVehicleId.asStateFlow()

    private val _warmOilC = MutableStateFlow(prefs.getFloat(KEY_WARM_OIL, 80f).toDouble())
    val warmOilC: StateFlow<Double> = _warmOilC.asStateFlow()

    private val _simulationSpeed = MutableStateFlow(prefs.getInt(KEY_SIM_SPEED, 10))
    val simulationSpeed: StateFlow<Int> = _simulationSpeed.asStateFlow()

    fun selectVehicle(id: Long) {
        prefs.edit().putLong(KEY_VEHICLE, id).apply()
        _selectedVehicleId.value = id
    }

    fun setWarmOilC(value: Double) {
        prefs.edit().putFloat(KEY_WARM_OIL, value.toFloat()).apply()
        _warmOilC.value = value
    }

    fun setSimulationSpeed(factor: Int) {
        prefs.edit().putInt(KEY_SIM_SPEED, factor).apply()
        _simulationSpeed.value = factor
    }

    /** Kilometerstand, den das echte Auto zuletzt gemeldet hat. Die Simulation schreibt hier nie. */
    fun lastKnownOdometer(vehicleId: Long): Int? =
        prefs.getInt(odoKey(vehicleId), -1).takeIf { it >= 0 }

    fun setLastKnownOdometer(vehicleId: Long, km: Int) {
        prefs.edit().putInt(odoKey(vehicleId), km).apply()
    }

    /** Schon gemeldete Erinnerungen, damit nicht jeden Tag dieselbe Benachrichtigung kommt. */
    fun notifiedReminders(): Set<String> = prefs.getStringSet(KEY_NOTIFIED, emptySet()).orEmpty()

    fun setNotifiedReminders(keys: Set<String>) {
        prefs.edit().putStringSet(KEY_NOTIFIED, keys).apply()
    }

    private fun odoKey(vehicleId: Long) = "odometer_$vehicleId"

    private companion object {
        const val KEY_VEHICLE = "selected_vehicle"
        const val KEY_WARM_OIL = "warm_oil_c"
        const val KEY_SIM_SPEED = "simulation_speed"
        const val KEY_NOTIFIED = "notified_reminders"
    }
}
