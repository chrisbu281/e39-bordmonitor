package de.bordmonitor.core.ibus

/** Zündschlossstellung laut Kombiinstrument. */
enum class IgnitionState(val label: String) {
    OFF("Aus"),
    KL_R("Radiostellung"),
    KL_15("Zündung an"),
    START("Start"),
}

/**
 * Bordcomputer-Felder, die das Kombiinstrument als Text sendet (Kommando 0x24).
 * Codes nach wilhelm-docs; am eigenen Auto mit einem Mitschnitt gegenprüfen.
 */
enum class ObcField(val code: Int, val label: String) {
    TIME(0x01, "Uhrzeit"),
    DATE(0x02, "Datum"),
    OUTSIDE_TEMP(0x03, "Außentemperatur"),
    CONSUMPTION_1(0x04, "Verbrauch 1"),
    CONSUMPTION_2(0x05, "Verbrauch 2"),
    RANGE(0x06, "Reichweite"),
    DISTANCE(0x07, "Distanz"),
    ARRIVAL(0x08, "Ankunft"),
    SPEED_LIMIT(0x09, "Limit"),
    AVERAGE_SPEED(0x0A, "Ø Geschwindigkeit");

    companion object {
        private val byCode = entries.associateBy { it.code }
        fun of(code: Int): ObcField? = byCode[code]
    }
}

sealed interface IbusMessage {
    data class Ignition(val state: IgnitionState) : IbusMessage
    data class SpeedRpm(val speedKmh: Int, val rpm: Int) : IbusMessage
    data class Temperatures(val outsideC: Int, val coolantC: Int) : IbusMessage
    data class Odometer(val km: Int) : IbusMessage
    data class ObcText(val fieldCode: Int, val text: String) : IbusMessage {
        val field: ObcField? get() = ObcField.of(fieldCode)
    }
    data class Unknown(val frame: IbusFrame) : IbusMessage
}

/**
 * Übersetzt Telegramme des Kombiinstruments in Messwerte.
 *
 * Belegung der Kommandos nach wilhelm-docs. Sie ist für den E39 plausibel, aber erst mit
 * einem Mitschnitt vom eigenen Auto bestätigt. Alles Unbekannte wird [IbusMessage.Unknown].
 */
object IbusDecoder {
    const val CMD_IGNITION = 0x11
    const val CMD_ODOMETER = 0x17
    const val CMD_SPEED_RPM = 0x18
    const val CMD_TEMPERATURE = 0x19
    const val CMD_OBC_TEXT = 0x24

    fun decode(frame: IbusFrame): IbusMessage {
        if (frame.source != IbusDevice.IKE.address) return IbusMessage.Unknown(frame)
        val d = frame.data
        return when (frame.command) {
            CMD_IGNITION -> if (d.size >= 2) IbusMessage.Ignition(ignitionOf(d[1])) else IbusMessage.Unknown(frame)

            // Geschwindigkeit in 2-km/h-Schritten, Drehzahl in 100er-Schritten.
            CMD_SPEED_RPM -> if (d.size >= 3) IbusMessage.SpeedRpm(d[1] * 2, d[2] * 100) else IbusMessage.Unknown(frame)

            // Beide Werte vorzeichenbehaftet in °C. Manche Kombis hängen ein drittes Byte an.
            CMD_TEMPERATURE -> if (d.size >= 3) {
                IbusMessage.Temperatures(outsideC = d[1].toByte().toInt(), coolantC = d[2].toByte().toInt())
            } else IbusMessage.Unknown(frame)

            // Kilometerstand: drei Bytes, niederwertiges zuerst.
            CMD_ODOMETER -> if (d.size >= 4) IbusMessage.Odometer(d[1] or (d[2] shl 8) or (d[3] shl 16)) else IbusMessage.Unknown(frame)

            // Feld, ein Steuerbyte, dann Text (ISO-8859-1, mit Leerzeichen aufgefüllt).
            CMD_OBC_TEXT -> if (d.size >= 3) {
                val bytes = ByteArray(d.size - 3) { d[3 + it].toByte() }
                IbusMessage.ObcText(d[1], String(bytes, Charsets.ISO_8859_1).trim())
            } else IbusMessage.Unknown(frame)

            else -> IbusMessage.Unknown(frame)
        }
    }

    private fun ignitionOf(b: Int): IgnitionState = when {
        b and 0x04 != 0 -> IgnitionState.START
        b and 0x02 != 0 -> IgnitionState.KL_15
        b and 0x01 != 0 -> IgnitionState.KL_R
        else -> IgnitionState.OFF
    }

    private val number = Regex("""-?\d+(?:[.,]\d+)?""")

    /**
     * Erste Zahl aus einem Bordcomputer-Text, z. B. "10.4 L/100" → 10.4.
     * Platzhalter wie "--.- L/100" ergeben null, nicht die 100 aus der Einheit.
     */
    fun numberIn(text: String): Double? {
        if ("--" in text) return null
        return number.find(text)?.value?.replace(',', '.')?.toDoubleOrNull()
    }
}
