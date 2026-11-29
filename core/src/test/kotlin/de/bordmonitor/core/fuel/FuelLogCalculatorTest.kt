package de.bordmonitor.core.fuel

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FuelLogCalculatorTest {
    private fun e(id: Long, day: Int, km: Int, liters: Double, cents: Long, full: Boolean = true) =
        FuelEntry(id, LocalDate.of(2026, 1, day), km, liters, cents, full)

    @Test
    fun `first full fill has no consumption`() {
        val s = FuelLogCalculator.analyze(listOf(e(1, 1, 1000, 50.0, 8000)))
        assertNull(s.entries.single().consumptionLPer100Km)
        assertNull(s.averageConsumptionLPer100Km)
    }

    @Test
    fun `full to full consumption`() {
        val s = FuelLogCalculator.analyze(listOf(e(1, 1, 1000, 50.0, 8000), e(2, 5, 1500, 55.0, 9900)))
        val latest = s.entries.first()
        assertEquals(2, latest.entry.id)
        assertEquals(500, latest.distanceKm)
        assertEquals(11.0, latest.consumptionLPer100Km!!, 1e-9)
        assertEquals(1980.0, latest.costPer100KmCents!!, 1e-9)
        assertEquals(11.0, s.averageConsumptionLPer100Km!!, 1e-9)
        assertEquals(500, s.measuredDistanceKm)
    }

    @Test
    fun `partial fill counts toward next full fill`() {
        val s = FuelLogCalculator.analyze(
            listOf(e(1, 1, 1000, 50.0, 8000), e(2, 3, 1300, 20.0, 3600, full = false), e(3, 6, 1600, 46.0, 8280)),
        )
        val byId = s.entries.associateBy { it.entry.id }
        assertNull(byId[2]!!.consumptionLPer100Km)
        assertEquals(11.0, byId[3]!!.consumptionLPer100Km!!, 1e-9)
    }

    @Test
    fun `average ignores partial fills after last full`() {
        val s = FuelLogCalculator.analyze(
            listOf(e(1, 1, 1000, 50.0, 8000), e(2, 3, 1500, 50.0, 8000), e(3, 6, 1700, 15.0, 2700, full = false)),
        )
        assertEquals(10.0, s.averageConsumptionLPer100Km!!, 1e-9)
        assertEquals(115.0, s.totalLiters, 1e-9)
    }

    @Test
    fun `entries sorted by odometer, newest first in output`() {
        val s = FuelLogCalculator.analyze(listOf(e(2, 5, 1500, 55.0, 9900), e(1, 1, 1000, 50.0, 8000)))
        assertEquals(listOf(2L, 1L), s.entries.map { it.entry.id })
    }

    @Test
    fun validation() {
        val existing = listOf(e(1, 1, 1000, 50.0, 8000), e(2, 10, 2000, 50.0, 8000))
        assertEquals(emptyList(), FuelLogCalculator.validate(e(3, 5, 1500, 40.0, 7000), existing))
        assertTrue(FuelValidationError.ODOMETER_NOT_AFTER_EARLIER in FuelLogCalculator.validate(e(3, 5, 900, 40.0, 7000), existing))
        assertTrue(FuelValidationError.ODOMETER_NOT_BEFORE_LATER in FuelLogCalculator.validate(e(3, 5, 2100, 40.0, 7000), existing))
        assertTrue(FuelValidationError.LITERS_NOT_POSITIVE in FuelLogCalculator.validate(e(3, 5, 1500, 0.0, 7000), existing))
        assertTrue(FuelValidationError.DUPLICATE in FuelLogCalculator.validate(e(3, 1, 1000, 10.0, 100), existing))
        // Bearbeiten einer bestehenden Tankung kollidiert nicht mit sich selbst.
        assertEquals(emptyList(), FuelLogCalculator.validate(e(2, 10, 2000, 52.0, 8100), existing))
    }
}
