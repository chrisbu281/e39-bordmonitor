package de.bordmonitor.core.sim

import de.bordmonitor.core.ibus.IbusDecoder
import de.bordmonitor.core.ibus.IbusFrameParser
import de.bordmonitor.core.ibus.IgnitionState
import de.bordmonitor.core.vehicle.VehicleSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DriveSimulatorTest {

    /** Lässt den Simulator durch die echte Parser- und Decoder-Kette laufen. */
    private fun drive(seconds: Int): Pair<VehicleSnapshot, IbusFrameParser> {
        val sim = DriveSimulator(seed = 42, glitchProbability = 0.05)
        val parser = IbusFrameParser()
        var snap = VehicleSnapshot()
        repeat(seconds * 10) {
            val out = sim.step(100)
            for (frame in parser.feed(out.busBytes)) snap = snap.withMessage(IbusDecoder.decode(frame), sim.timeMillis)
            snap = snap.withOil(out.oil, sim.timeMillis)
        }
        return snap to parser
    }

    @Test
    fun `simulated stream decodes through the real parser`() {
        val (snap, parser) = drive(300)
        assertEquals(IgnitionState.KL_15, snap.ignition?.value)
        assertNotNull(snap.rpm)
        assertNotNull(snap.coolantC)
        assertTrue(snap.odometerKm!!.value >= 238_500)
        assertTrue(snap.obc.isNotEmpty())
        assertTrue(parser.framesDecoded > 300)
    }

    @Test
    fun `engine warms up over a long drive`() {
        val (early, _) = drive(60)
        val (late, _) = drive(1800)
        assertTrue(early.oilTempC!!.value < 30)
        assertTrue(late.oilTempC!!.value > 80, "Öl nach 30 min: ${late.oilTempC!!.value}")
        assertTrue(late.coolantC!!.value in 85..92)
    }
}
