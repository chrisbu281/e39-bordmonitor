package de.bordmonitor.core.vehicle

import de.bordmonitor.core.ibus.IbusMessage
import de.bordmonitor.core.ibus.IgnitionState
import de.bordmonitor.core.ibus.ObcField

/** Ein Messwert mit dem Zeitpunkt, zu dem er zuletzt kam. */
data class Reading<T>(val value: T, val atMillis: Long) {
    fun isFresh(nowMillis: Long, maxAgeMillis: Long): Boolean = nowMillis - atMillis <= maxAgeMillis
}

/** Werte der eigenen Öl-Sensoren, schon in physikalische Größen umgerechnet. */
data class OilSample(val temperatureC: Double?, val pressureBar: Double?)

/** Alles, was gerade über das Auto bekannt ist. Felder sind null, solange nichts kam. */
data class VehicleSnapshot(
    val ignition: Reading<IgnitionState>? = null,
    val speedKmh: Reading<Int>? = null,
    val rpm: Reading<Int>? = null,
    val coolantC: Reading<Int>? = null,
    val outsideC: Reading<Int>? = null,
    val odometerKm: Reading<Int>? = null,
    val oilTempC: Reading<Double>? = null,
    val oilPressureBar: Reading<Double>? = null,
    val obc: Map<ObcField, Reading<String>> = emptyMap(),
    val framesReceived: Long = 0,
    val lastFrameAtMillis: Long? = null,
) {
    fun withMessage(message: IbusMessage, nowMillis: Long): VehicleSnapshot {
        val counted = copy(framesReceived = framesReceived + 1, lastFrameAtMillis = nowMillis)
        return when (message) {
            is IbusMessage.Ignition -> counted.copy(ignition = Reading(message.state, nowMillis))
            is IbusMessage.SpeedRpm -> counted.copy(
                speedKmh = Reading(message.speedKmh, nowMillis),
                rpm = Reading(message.rpm, nowMillis),
            )
            is IbusMessage.Temperatures -> counted.copy(
                outsideC = Reading(message.outsideC, nowMillis),
                coolantC = Reading(message.coolantC, nowMillis),
            )
            is IbusMessage.Odometer -> counted.copy(odometerKm = Reading(message.km, nowMillis))
            is IbusMessage.ObcText -> message.field?.let { field ->
                counted.copy(obc = obc + (field to Reading(message.text, nowMillis)))
            } ?: counted
            is IbusMessage.Unknown -> counted
        }
    }

    fun withOil(sample: OilSample, nowMillis: Long): VehicleSnapshot = copy(
        oilTempC = sample.temperatureC?.let { Reading(it, nowMillis) } ?: oilTempC,
        oilPressureBar = sample.pressureBar?.let { Reading(it, nowMillis) } ?: oilPressureBar,
    )
}

/**
 * Bester bekannter Kilometerstand: der höchste aus Kombiinstrument, Tankbuch und Wartungsbuch.
 */
fun bestOdometer(vararg candidates: Int?): Int? = candidates.filterNotNull().maxOrNull()
