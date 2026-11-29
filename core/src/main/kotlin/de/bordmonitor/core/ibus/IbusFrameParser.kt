package de.bordmonitor.core.ibus

/**
 * Setzt einen rohen Bytestrom wieder zu Telegrammen zusammen.
 *
 * Der Strom kann mitten in einem Telegramm beginnen oder Störbytes enthalten. Passt die
 * Prüfsumme nicht, wird genau ein Byte verworfen und ab dem nächsten neu gesucht.
 * So findet der Parser nach Störungen von selbst wieder in den Takt.
 *
 * Nicht threadsicher: pro Datenquelle eine Instanz.
 */
class IbusFrameParser(
    /** Längere Längenbytes gelten als Störung. */
    private val maxLengthByte: Int = DEFAULT_MAX_LENGTH_BYTE,
) {
    private val buffer = ArrayList<Int>(256)

    var framesDecoded: Long = 0
        private set
    var checksumErrors: Long = 0
        private set
    var discardedBytes: Long = 0
        private set

    fun feed(bytes: ByteArray, offset: Int = 0, length: Int = bytes.size - offset): List<IbusFrame> {
        for (i in offset until offset + length) buffer.add(bytes[i].toInt() and 0xFF)
        return extract()
    }

    fun reset() = buffer.clear()

    private fun extract(): List<IbusFrame> {
        val frames = ArrayList<IbusFrame>()
        while (buffer.size >= 2) {
            val len = buffer[1]
            if (len < MIN_LENGTH_BYTE || len > maxLengthByte) {
                dropFirst()
                continue
            }
            val total = len + 2
            if (buffer.size < total) {
                // Ein Störbyte kann ein langes Telegramm vortäuschen. Steht dahinter schon ein
                // vollständiges, gültiges Telegramm, war der Anfang Müll.
                val next = findCompleteFrameFrom(1)
                if (next < 0) break
                repeat(next) { dropFirst() }
                continue
            }

            var x = 0
            for (i in 0 until total - 1) x = x xor buffer[i]
            if (x == buffer[total - 1]) {
                frames += IbusFrame(buffer[0], buffer[2], ArrayList(buffer.subList(3, total - 1)))
                buffer.subList(0, total).clear()
                framesDecoded++
            } else {
                checksumErrors++
                dropFirst()
            }
        }
        return frames
    }

    /**
     * Sucht ab [start] ein vollständiges Telegramm mit gültiger Prüfsumme und bekannter Quelle.
     * Die bekannte Quelle senkt das Risiko, ein Stück Nutzdaten für ein Telegramm zu halten.
     */
    private fun findCompleteFrameFrom(start: Int): Int {
        for (k in start until buffer.size - 1) {
            val len = buffer[k + 1]
            if (len < MIN_LENGTH_BYTE || len > maxLengthByte) continue
            val end = k + len + 2
            if (end > buffer.size || IbusDevice.of(buffer[k]) == null) continue
            var x = 0
            for (i in k until end - 1) x = x xor buffer[i]
            if (x == buffer[end - 1]) return k
        }
        return -1
    }

    private fun dropFirst() {
        buffer.removeAt(0)
        discardedBytes++
    }

    companion object {
        /** Ziel + Kommando + Prüfsumme. */
        const val MIN_LENGTH_BYTE = 3
        const val DEFAULT_MAX_LENGTH_BYTE = 0x7F
    }
}
