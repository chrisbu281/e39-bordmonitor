package de.bordmonitor.core.maintenance

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class MaintenanceCalculatorTest {
    private val today = LocalDate.of(2026, 11, 29)

    private fun item(months: Int?, km: Int?, date: LocalDate?, lastKm: Int?, endOfMonth: Boolean = false) =
        MaintenanceItem(1, "x", months, km, date, lastKm, endOfMonth)

    @Test
    fun `hu is due at end of month`() {
        val info = MaintenanceCalculator.due(item(24, null, LocalDate.of(2025, 3, 14), null, endOfMonth = true), today, null)
        assertEquals(LocalDate.of(2027, 3, 31), info.dueDate)
        assertEquals(DueStatus.OK, info.status)
    }

    @Test
    fun `km interval decides when it comes first`() {
        val info = MaintenanceCalculator.due(item(12, 10_000, LocalDate.of(2026, 6, 1), 230_000), today, 239_400)
        assertEquals(240_000, info.dueKm)
        assertEquals(600, info.kmLeft)
        assertEquals(DueStatus.SOON, info.status)
    }

    @Test
    fun overdue() {
        val info = MaintenanceCalculator.due(item(12, null, LocalDate.of(2025, 11, 1), null), today, null)
        assertEquals(DueStatus.OVERDUE, info.status)
        assertEquals(-28, info.daysLeft)
    }

    @Test
    fun `unknown without last service`() {
        assertEquals(DueStatus.UNKNOWN, MaintenanceCalculator.due(item(12, 10_000, null, null), today, 1000).status)
    }

    @Test
    fun `km interval without current odometer is unknown on km side`() {
        val info = MaintenanceCalculator.due(item(null, 10_000, null, 230_000), today, null)
        assertEquals(240_000, info.dueKm)
        assertEquals(DueStatus.UNKNOWN, info.status)
    }

    @Test
    fun `sorted by urgency`() {
        val ok = MaintenanceCalculator.due(item(24, null, LocalDate.of(2026, 1, 1), null), today, null)
        val overdue = MaintenanceCalculator.due(item(12, null, LocalDate.of(2025, 1, 1), null), today, null)
        val soon = MaintenanceCalculator.due(item(12, null, LocalDate.of(2025, 12, 10), null), today, null)
        assertEquals(listOf(overdue, soon, ok), MaintenanceCalculator.sortByUrgency(listOf(ok, overdue, soon)))
    }
}
