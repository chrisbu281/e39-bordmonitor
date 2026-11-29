package de.bordmonitor.app.live

import de.bordmonitor.core.ibus.IbusFrame
import de.bordmonitor.core.vehicle.VehicleSnapshot
import kotlinx.coroutines.flow.StateFlow

data class BusLogEntry(val atMillis: Long, val frame: IbusFrame, val description: String)

data class LinkStats(val framesDecoded: Long = 0, val checksumErrors: Long = 0, val discardedBytes: Long = 0)

/** Woher die Live-Daten kommen: Simulation jetzt, später der USB-Dongle. */
interface VehicleLink {
    val label: String

    /** True, solange keine echten Daten fließen. Simulierte Werte landen nie im Fahrtenbuch. */
    val isSimulation: Boolean
    val snapshot: StateFlow<VehicleSnapshot>
    val busLog: StateFlow<List<BusLogEntry>>
    val stats: StateFlow<LinkStats>

    fun start()
    fun stop()
}
