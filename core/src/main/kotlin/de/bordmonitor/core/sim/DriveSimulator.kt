package de.bordmonitor.core.sim

import de.bordmonitor.core.ibus.IbusDecoder
import de.bordmonitor.core.ibus.IbusDevice
import de.bordmonitor.core.ibus.IbusFrame
import de.bordmonitor.core.ibus.IgnitionState
import de.bordmonitor.core.ibus.ObcField
import de.bordmonitor.core.vehicle.OilSample
import java.io.ByteArrayOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Was der Simulator in einem Zeitschritt liefert: rohe Busbytes und die Werte der Öl-Sensoren. */
class SimOutput(val busBytes: ByteArray, val oil: OilSample)

/**
 * Simuliert eine Fahrt mit Kaltstart: Zündung an, Motorstart, Stadt, Landstraße, Autobahn.
 *
 * Erzeugt echte I-Bus-Bytes, damit Parser und Decoder genauso laufen wie später mit dem Dongle.
 * Telegrammformate wie in [IbusDecoder]. Taktung, Verbrauch und Temperaturverläufe sind
 * plausibel ausgedacht, nicht vom Auto gemessen.
 */
class DriveSimulator(
    seed: Long = 1L,
    startOdometerKm: Int = 238_500,
    private val ambientC: Double = 5.0,
    /** Wahrscheinlichkeit pro Telegramm, dass ein Störbyte davor landet. */
    private val glitchProbability: Double = 0.01,
) {
    private data class Segment(val targetKmh: Double, val durationMs: Long)

    private val random = Random(seed)
    private val profile = listOf(
        Segment(0.0, 30_000), Segment(50.0, 60_000), Segment(0.0, 15_000), Segment(70.0, 60_000),
        Segment(100.0, 90_000), Segment(130.0, 120_000), Segment(80.0, 60_000), Segment(0.0, 20_000),
    )
    private val profileLengthMs = profile.sumOf { it.durationMs }

    var timeMillis: Long = 0
        private set

    private var speedKmh = 0.0
    private var rpm = 0
    private var coolantC = ambientC
    private var oilC = ambientC
    private var oilPressureBar = 0.0
    private var odometerMeters = startOdometerKm * 1000.0
    private var fuelUsedLiters = 0.0
    private var distanceMeters = 0.0
    private var fuelInTankLiters = 55.0
    private var ignition = IgnitionState.OFF

    private var lastIgnitionSentAt = Long.MIN_VALUE / 2
    private var lastSpeedSentAt = Long.MIN_VALUE / 2
    private var lastTempSentAt = Long.MIN_VALUE / 2
    private var lastOdoSentAt = Long.MIN_VALUE / 2
    private var lastObcSentAt = Long.MIN_VALUE / 2

    fun step(dtMillis: Long): SimOutput {
        require(dtMillis >= 0) { "Zeitschritt darf nicht negativ sein" }
        val out = ByteArrayOutputStream()
        var remaining = dtMillis
        while (remaining > 0) {
            val dt = min(remaining, PHYSICS_STEP_MS)
            advance(dt)
            emitDueFrames(out)
            remaining -= dt
        }
        val oil = OilSample(temperatureC = oilC, pressureBar = oilPressureBar)
        return SimOutput(out.toByteArray(), oil)
    }

    private fun advance(dtMs: Long) {
        timeMillis += dtMs
        val dt = dtMs / 1000.0

        val newIgnition = when {
            timeMillis < 2_000 -> IgnitionState.KL_R
            timeMillis < 3_000 -> IgnitionState.KL_15
            timeMillis < ENGINE_RUNNING_AT_MS -> IgnitionState.START
            else -> IgnitionState.KL_15
        }
        if (newIgnition != ignition) {
            ignition = newIgnition
            lastIgnitionSentAt = Long.MIN_VALUE / 2
        }
        val running = timeMillis >= ENGINE_RUNNING_AT_MS

        val target = if (running) targetSpeed(timeMillis - ENGINE_RUNNING_AT_MS) else 0.0
        speedKmh = if (target > speedKmh) min(target, speedKmh + ACCEL_KMH_PER_S * dt)
        else max(target, speedKmh - DECEL_KMH_PER_S * dt)

        val idle = if (oilC < 40) 900 else 750
        rpm = when {
            ignition == IgnitionState.START -> 250
            !running -> 0
            speedKmh < 3 -> idle
            else -> max(idle, (speedKmh * gearFactor(speedKmh)).toInt())
        }
        if (rpm > 0) rpm += random.nextInt(-20, 21)

        val coolantTarget = if (running) 90.0 else ambientC
        val coolantTau = if (running) 200.0 else 1800.0
        coolantC += (coolantTarget - coolantC) * dt / coolantTau

        val oilTarget = if (running) 95.0 + speedKmh * 0.05 else ambientC
        val oilTau = if (running) 600.0 else 2400.0
        oilC += (oilTarget - oilC) * dt / oilTau

        oilPressureBar = if (!running) 0.0 else {
            val base = min(4.8, 1.0 + rpm / 1000.0 * 0.9)
            val viscosityBonus = ((90.0 - oilC).coerceIn(0.0, 80.0) / 80.0) * 1.5
            min(5.5, base + viscosityBonus)
        }

        val meters = speedKmh / 3.6 * dt
        odometerMeters += meters
        distanceMeters += meters
        if (running) {
            val litersPerHour = 0.9 + 1.4 * (rpm / 1000.0) + 0.05 * speedKmh
            val used = litersPerHour * dt / 3600.0
            fuelUsedLiters += used
            fuelInTankLiters = max(0.0, fuelInTankLiters - used)
        }
    }

    private fun targetSpeed(driveMs: Long): Double {
        var t = driveMs % profileLengthMs
        for (s in profile) {
            if (t < s.durationMs) return s.targetKmh
            t -= s.durationMs
        }
        return 0.0
    }

    private fun gearFactor(kmh: Double): Double = when {
        kmh < 20 -> 110.0
        kmh < 40 -> 62.0
        kmh < 65 -> 42.0
        kmh < 95 -> 32.0
        else -> 26.0
    }

    private fun emitDueFrames(out: ByteArrayOutputStream) {
        val ike = IbusDevice.IKE.address
        val glo = IbusDevice.GLO.address

        if (timeMillis - lastIgnitionSentAt >= 10_000) {
            val b = when (ignition) {
                IgnitionState.OFF -> 0x00
                IgnitionState.KL_R -> 0x01
                IgnitionState.KL_15 -> 0x03
                IgnitionState.START -> 0x07
            }
            write(out, IbusFrame.of(ike, glo, IbusDecoder.CMD_IGNITION, b))
            lastIgnitionSentAt = timeMillis
        }

        val clamp15 = ignition == IgnitionState.KL_15 || ignition == IgnitionState.START
        if (!clamp15) return

        if (timeMillis - lastSpeedSentAt >= 1_000) {
            val speedByte = (speedKmh / 2).toInt().coerceIn(0, 0xFF)
            val rpmByte = (rpm / 100).coerceIn(0, 0xFF)
            write(out, IbusFrame.of(ike, glo, IbusDecoder.CMD_SPEED_RPM, speedByte, rpmByte))
            lastSpeedSentAt = timeMillis
        }
        if (timeMillis - lastTempSentAt >= 5_000) {
            val outside = ambientC.toInt() and 0xFF
            val coolant = coolantC.toInt().coerceIn(-128, 127) and 0xFF
            write(out, IbusFrame.of(ike, glo, IbusDecoder.CMD_TEMPERATURE, outside, coolant, 0x00))
            lastTempSentAt = timeMillis
        }
        if (timeMillis - lastOdoSentAt >= 30_000) {
            val km = (odometerMeters / 1000).toInt()
            write(
                out,
                IbusFrame.of(ike, glo, IbusDecoder.CMD_ODOMETER, km and 0xFF, (km shr 8) and 0xFF, (km shr 16) and 0xFF),
            )
            lastOdoSentAt = timeMillis
        }
        if (timeMillis - lastObcSentAt >= 10_000) {
            val km = distanceMeters / 1000
            val avg = if (km > 0.5) fuelUsedLiters / km * 100 else null
            val avgSpeed = if (timeMillis > ENGINE_RUNNING_AT_MS) km / ((timeMillis - ENGINE_RUNNING_AT_MS) / 3_600_000.0) else 0.0
            val range = avg?.let { fuelInTankLiters / it * 100 }
            obcText(out, ObcField.CONSUMPTION_1, avg?.let { fmt("%5.1f L/100", it) } ?: " --.- L/100")
            obcText(out, ObcField.RANGE, range?.let { fmt("%4.0f KM", it) } ?: " --- KM")
            obcText(out, ObcField.AVERAGE_SPEED, fmt("%4.0f KM/H", avgSpeed))
            obcText(out, ObcField.OUTSIDE_TEMP, fmt("%+5.1f°C", ambientC))
            lastObcSentAt = timeMillis
        }
    }

    private fun obcText(out: ByteArrayOutputStream, field: ObcField, text: String) {
        val bytes = text.toByteArray(Charsets.ISO_8859_1).map { it.toInt() and 0xFF }
        val data = listOf(IbusDecoder.CMD_OBC_TEXT, field.code, 0x00) + bytes
        write(out, IbusFrame(IbusDevice.IKE.address, IbusDevice.ANZV.address, data))
    }

    private fun write(out: ByteArrayOutputStream, frame: IbusFrame) {
        if (random.nextDouble() < glitchProbability) out.write(random.nextInt(0, 256))
        out.write(frame.encode())
    }

    private fun fmt(pattern: String, value: Double) = String.format(Locale.ROOT, pattern, value)

    companion object {
        private const val PHYSICS_STEP_MS = 100L
        private const val ENGINE_RUNNING_AT_MS = 3_800L
        private const val ACCEL_KMH_PER_S = 9.0
        private const val DECEL_KMH_PER_S = 11.0
    }
}
