package de.bordmonitor.app.export

import de.bordmonitor.app.data.FuelEntryEntity
import de.bordmonitor.app.data.MaintenanceItemEntity
import de.bordmonitor.app.data.ServiceRecordEntity
import de.bordmonitor.core.fuel.FuelLogCalculator
import java.io.OutputStream
import java.time.LocalDate
import java.util.Locale

/**
 * CSV für Excel und LibreOffice im deutschen Format: Semikolon, Dezimalkomma, UTF-8 mit BOM.
 */
object CsvExport {

    fun writeFuel(out: OutputStream, vehicleName: String, entries: List<FuelEntryEntity>) {
        val summary = FuelLogCalculator.analyze(entries.map { it.toDomain() })
        val rows = summary.entries.reversed().map { s ->
            val e = s.entry
            listOf(
                e.date.toString(), e.odometerKm.toString(), dec(e.liters, 2), dec(e.totalPriceCents / 100.0, 2),
                dec(e.pricePerLiter, 3), if (e.fullTank) "ja" else "nein", s.distanceKm?.toString().orEmpty(),
                s.consumptionLPer100Km?.let { dec(it, 2) }.orEmpty(), e.note,
            )
        }
        write(
            out, vehicleName,
            listOf("Datum", "km-Stand", "Liter", "Betrag EUR", "EUR/l", "voll", "km seit letzter", "l/100km", "Notiz"),
            rows,
        )
    }

    fun writeMaintenance(
        out: OutputStream,
        vehicleName: String,
        items: List<MaintenanceItemEntity>,
        records: List<ServiceRecordEntity>,
    ) {
        val names = items.associate { it.id to it.name }
        val rows = records.sortedBy { it.epochDay }.map { r ->
            listOf(
                LocalDate.ofEpochDay(r.epochDay).toString(), r.odometerKm?.toString().orEmpty(), r.title,
                r.itemId?.let(names::get).orEmpty(), r.costCents?.let { dec(it / 100.0, 2) }.orEmpty(), r.notes,
            )
        }
        write(out, vehicleName, listOf("Datum", "km-Stand", "Arbeit", "Wartungspunkt", "Kosten EUR", "Notiz"), rows)
    }

    private fun write(out: OutputStream, vehicleName: String, header: List<String>, rows: List<List<String>>) {
        val text = buildString {
            append('﻿')
            append(line(listOf("Fahrzeug", vehicleName)))
            append(line(header))
            rows.forEach { append(line(it)) }
        }
        out.write(text.toByteArray(Charsets.UTF_8))
        out.flush()
    }

    private fun line(cells: List<String>) = cells.joinToString(";") { escape(it) } + "\r\n"

    private fun escape(cell: String): String =
        if (cell.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell

    private fun dec(value: Double, decimals: Int) = String.format(Locale.GERMANY, "%.${decimals}f", value)
}
