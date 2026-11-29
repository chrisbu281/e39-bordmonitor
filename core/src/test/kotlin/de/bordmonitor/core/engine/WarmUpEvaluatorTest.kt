package de.bordmonitor.core.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WarmUpEvaluatorTest {

    @Test
    fun `no oil temperature means no verdict`() {
        assertEquals(WarmState.NO_DATA, WarmUpEvaluator.evaluate(null, null, null, WarmState.NO_DATA).state)
        assertEquals(WarmState.OIL_UNKNOWN, WarmUpEvaluator.evaluate(null, 90, 2000, WarmState.NO_DATA).state)
    }

    @Test
    fun `cold warming warm`() {
        assertEquals(WarmState.COLD, WarmUpEvaluator.evaluate(30.0, 60, 1000, WarmState.NO_DATA).state)
        assertEquals(WarmState.WARMING, WarmUpEvaluator.evaluate(65.0, 90, 1000, WarmState.COLD).state)
        assertEquals(WarmState.WARM, WarmUpEvaluator.evaluate(80.0, 90, 1000, WarmState.WARMING).state)
    }

    @Test
    fun `hysteresis keeps warm state`() {
        assertEquals(WarmState.WARM, WarmUpEvaluator.evaluate(78.0, 90, 1000, WarmState.WARM).state)
        assertEquals(WarmState.WARMING, WarmUpEvaluator.evaluate(76.0, 90, 1000, WarmState.WARM).state)
        assertEquals(WarmState.WARMING, WarmUpEvaluator.evaluate(78.0, 90, 1000, WarmState.WARMING).state)
    }

    @Test
    fun `rpm warning only while not warm`() {
        val cold = WarmUpEvaluator.evaluate(40.0, 70, 4200, WarmState.COLD)
        assertTrue(cold.overRevWhileCold)
        assertEquals(3500, cold.rpmLimit)
        val warm = WarmUpEvaluator.evaluate(90.0, 90, 6000, WarmState.WARM)
        assertFalse(warm.overRevWhileCold)
        assertNull(warm.rpmLimit)
    }

    @Test
    fun `progress runs from 20 degrees to threshold`() {
        assertEquals(0.0, WarmUpEvaluator.evaluate(10.0, null, null, WarmState.NO_DATA).progress)
        assertEquals(0.5, WarmUpEvaluator.evaluate(50.0, null, null, WarmState.NO_DATA).progress)
        assertEquals(1.0, WarmUpEvaluator.evaluate(85.0, null, null, WarmState.NO_DATA).progress)
    }
}
