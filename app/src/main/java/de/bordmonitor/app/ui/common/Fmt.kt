package de.bordmonitor.app.ui.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale
import kotlin.math.roundToLong

/** Anzeige und Eingabe im deutschen Format. */
object Fmt {
    private val de = Locale.GERMANY
    private val dateOut = DateTimeFormatter.ofPattern("dd.MM.yyyy", de)
    private val dateIn = DateTimeFormatter.ofPattern("d.M.uuuu", de).withResolverStyle(ResolverStyle.STRICT)

    fun date(d: LocalDate): String = d.format(dateOut)
    fun km(v: Int): String = String.format(de, "%,d km", v)
    fun number(v: Int): String = String.format(de, "%,d", v)
    fun dec(v: Double, decimals: Int): String = String.format(de, "%.${decimals}f", v)
    fun euro(cents: Long): String = String.format(de, "%,.2f €", cents / 100.0)
    fun euro(cents: Double): String = String.format(de, "%,.2f €", cents / 100.0)

    fun parseDate(s: String): LocalDate? = try {
        LocalDate.parse(s.trim(), dateIn)
    } catch (_: DateTimeParseException) {
        null
    }

    /** Akzeptiert "52,3", "52.3" und "1.234,56". */
    fun parseDecimal(s: String): Double? {
        var t = s.trim().replace(" ", "").replace("€", "")
        if (t.isEmpty()) return null
        if (',' in t) t = t.replace(".", "").replace(',', '.')
        return t.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    /** Ganze Zahl, Tausenderpunkte erlaubt: "238.500". */
    fun parseInt(s: String): Int? = s.trim().replace(".", "").replace(" ", "").takeIf { it.isNotEmpty() }?.toIntOrNull()

    fun parseCents(s: String): Long? = parseDecimal(s)?.let { (it * 100).roundToLong() }

    fun centsToInput(cents: Long): String = dec(cents / 100.0, 2)
}
