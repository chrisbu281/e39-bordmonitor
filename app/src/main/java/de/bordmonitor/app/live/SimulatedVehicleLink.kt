package de.bordmonitor.app.live

import de.bordmonitor.core.ibus.IbusDecoder
import de.bordmonitor.core.ibus.IbusFrameParser
import de.bordmonitor.core.ibus.IbusMessage
import de.bordmonitor.core.sim.DriveSimulator
import de.bordmonitor.core.vehicle.VehicleSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Speist die App mit einer simulierten Fahrt. Die Bytes laufen durch denselben Parser und
 * Decoder wie später die echten Dongle-Daten.
 */
class SimulatedVehicleLink(
    private val speedFactor: StateFlow<Int>,
) : VehicleLink {
    override val isSimulation = true
    override val label: String get() = "Simulation ${speedFactor.value}×"

    private val _snapshot = MutableStateFlow(VehicleSnapshot())
    override val snapshot: StateFlow<VehicleSnapshot> = _snapshot.asStateFlow()

    private val _busLog = MutableStateFlow<List<BusLogEntry>>(emptyList())
    override val busLog: StateFlow<List<BusLogEntry>> = _busLog.asStateFlow()

    private val _stats = MutableStateFlow(LinkStats())
    override val stats: StateFlow<LinkStats> = _stats.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var simulator = DriveSimulator()
    private var parser = IbusFrameParser()
    private val log = ArrayDeque<BusLogEntry>()

    @Synchronized
    override fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                tick()
                delay(TICK_MS)
            }
        }
    }

    @Synchronized
    override fun stop() {
        job?.cancel()
        job = null
    }

    /** Neue Fahrt mit kaltem Motor. */
    @Synchronized
    fun restart() {
        val wasRunning = job?.isActive == true
        stop()
        simulator = DriveSimulator(seed = System.currentTimeMillis())
        parser = IbusFrameParser()
        log.clear()
        _snapshot.value = VehicleSnapshot()
        _busLog.value = emptyList()
        _stats.value = LinkStats()
        if (wasRunning) start()
    }

    @Synchronized
    private fun tick() {
        val now = System.currentTimeMillis()
        val out = simulator.step(TICK_MS * speedFactor.value)
        var snap = _snapshot.value
        for (frame in parser.feed(out.busBytes)) {
            val message = IbusDecoder.decode(frame)
            snap = snap.withMessage(message, now)
            log.addLast(BusLogEntry(now, frame, describe(message)))
            while (log.size > LOG_SIZE) log.removeFirst()
        }
        _snapshot.value = snap.withOil(out.oil, now)
        _busLog.value = log.toList()
        _stats.value = LinkStats(parser.framesDecoded, parser.checksumErrors, parser.discardedBytes)
    }

    private fun describe(m: IbusMessage): String = when (m) {
        is IbusMessage.Ignition -> "Zündung: ${m.state.label}"
        is IbusMessage.SpeedRpm -> "${m.speedKmh} km/h, ${m.rpm} U/min"
        is IbusMessage.Temperatures -> "Außen ${m.outsideC} °C, Kühlwasser ${m.coolantC} °C"
        is IbusMessage.Odometer -> "Kilometerstand ${m.km}"
        is IbusMessage.ObcText -> "${m.field?.label ?: "Feld 0x%02X".format(m.fieldCode)}: ${m.text}"
        is IbusMessage.Unknown -> "unbekannt"
    }

    private companion object {
        const val TICK_MS = 100L
        const val LOG_SIZE = 200
    }
}
