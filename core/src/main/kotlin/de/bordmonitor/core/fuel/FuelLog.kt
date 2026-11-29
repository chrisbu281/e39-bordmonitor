package de.bordmonitor.core.fuel

import java.time.LocalDate

data class FuelEntry(
    val id: Long,
    val date: LocalDate,
    val odometerKm: Int,
    val liters: Double,
    val totalPriceCents: Long,
    /** Bis zum Abschalten der Zapfpistole getankt. Nur dann lässt sich der Verbrauch berechnen. */
    val fullTank: Boolean,
    val note: String = "",
) {
    val pricePerLiter: Double get() = totalPriceCents / 100.0 / liters
}

data class FuelEntryStats(
    val entry: FuelEntry,
    /** Kilometer seit der vorherigen Tankung. */
    val distanceKm: Int?,
    /** Verbrauch seit der letzten Volltankung; nur bei Volltankungen mit Vorgänger. */
    val consumptionLPer100Km: Double?,
    /** Kosten pro 100 km für dasselbe Intervall, in Cent. */
    val costPer100KmCents: Double?,
)

data class FuelSummary(
    /** Neueste Tankung zuerst. */
    val entries: List<FuelEntryStats>,
    val averageConsumptionLPer100Km: Double?,
    val averageCostPer100KmCents: Double?,
    val totalCostCents: Long,
    val totalLiters: Double,
    /** Strecke zwischen erster und letzter Volltankung; nur darüber ist der Schnitt gerechnet. */
    val measuredDistanceKm: Int,
)

enum class FuelValidationError(val message: String) {
    LITERS_NOT_POSITIVE("Liter müssen größer als 0 sein."),
    PRICE_NEGATIVE("Der Betrag darf nicht negativ sein."),
    ODOMETER_NEGATIVE("Der Kilometerstand darf nicht negativ sein."),
    ODOMETER_NOT_AFTER_EARLIER("Kilometerstand ist nicht höher als bei einer früheren Tankung."),
    ODOMETER_NOT_BEFORE_LATER("Kilometerstand ist nicht niedriger als bei einer späteren Tankung."),
    DUPLICATE("Am selben Tag gibt es schon eine Tankung mit diesem Kilometerstand."),
}

/**
 * Verbrauch nach der Volltank-Methode: Zwischen zwei Volltankungen zählt alles, was nach der
 * ersten bis einschließlich der zweiten getankt wurde, geteilt durch die gefahrene Strecke.
 * Teilbetankungen gehen in das Intervall der nächsten Volltankung ein.
 */
object FuelLogCalculator {

    fun analyze(entries: List<FuelEntry>): FuelSummary {
        val sorted = entries.sortedWith(compareBy({ it.odometerKm }, { it.date }, { it.id }))
        val stats = ArrayList<FuelEntryStats>(sorted.size)

        var lastFullIndex = -1
        var firstFullIndex = -1
        for ((i, e) in sorted.withIndex()) {
            val distance = if (i > 0) e.odometerKm - sorted[i - 1].odometerKm else null
            var consumption: Double? = null
            var cost: Double? = null
            if (e.fullTank) {
                if (lastFullIndex >= 0) {
                    val window = sorted.subList(lastFullIndex + 1, i + 1)
                    val km = e.odometerKm - sorted[lastFullIndex].odometerKm
                    if (km > 0) {
                        consumption = window.sumOf { it.liters } / km * 100.0
                        cost = window.sumOf { it.totalPriceCents }.toDouble() / km * 100.0
                    }
                } else {
                    firstFullIndex = i
                }
                lastFullIndex = i
            }
            stats += FuelEntryStats(e, distance, consumption, cost)
        }

        var avgConsumption: Double? = null
        var avgCost: Double? = null
        var measuredKm = 0
        if (firstFullIndex >= 0 && lastFullIndex > firstFullIndex) {
            val window = sorted.subList(firstFullIndex + 1, lastFullIndex + 1)
            measuredKm = sorted[lastFullIndex].odometerKm - sorted[firstFullIndex].odometerKm
            if (measuredKm > 0) {
                avgConsumption = window.sumOf { it.liters } / measuredKm * 100.0
                avgCost = window.sumOf { it.totalPriceCents }.toDouble() / measuredKm * 100.0
            }
        }

        return FuelSummary(
            entries = stats.reversed(),
            averageConsumptionLPer100Km = avgConsumption,
            averageCostPer100KmCents = avgCost,
            totalCostCents = sorted.sumOf { it.totalPriceCents },
            totalLiters = sorted.sumOf { it.liters },
            measuredDistanceKm = measuredKm,
        )
    }

    /** Prüft eine neue oder geänderte Tankung gegen die vorhandenen (gleiche ID wird ignoriert). */
    fun validate(candidate: FuelEntry, existing: List<FuelEntry>): List<FuelValidationError> {
        val errors = ArrayList<FuelValidationError>()
        if (candidate.liters <= 0.0 || candidate.liters.isNaN()) errors += FuelValidationError.LITERS_NOT_POSITIVE
        if (candidate.totalPriceCents < 0) errors += FuelValidationError.PRICE_NEGATIVE
        if (candidate.odometerKm < 0) errors += FuelValidationError.ODOMETER_NEGATIVE

        val others = existing.filter { it.id != candidate.id }
        if (others.any { it.date.isBefore(candidate.date) && it.odometerKm >= candidate.odometerKm }) {
            errors += FuelValidationError.ODOMETER_NOT_AFTER_EARLIER
        }
        if (others.any { it.date.isAfter(candidate.date) && it.odometerKm <= candidate.odometerKm }) {
            errors += FuelValidationError.ODOMETER_NOT_BEFORE_LATER
        }
        if (others.any { it.date == candidate.date && it.odometerKm == candidate.odometerKm }) {
            errors += FuelValidationError.DUPLICATE
        }
        return errors
    }
}
