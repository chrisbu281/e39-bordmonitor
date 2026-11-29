package de.bordmonitor.core.ibus

/**
 * Ein Telegramm auf dem I-Bus:
 *
 * `Quelle | Länge | Ziel | Daten... | Prüfsumme`
 *
 * Die Länge zählt alle Bytes nach dem Längenbyte (Ziel + Daten + Prüfsumme).
 * Die Prüfsumme ist das XOR aller vorangehenden Bytes.
 * [data] enthält das Kommando als erstes Element.
 */
data class IbusFrame(
    val source: Int,
    val destination: Int,
    val data: List<Int>,
) {
    init {
        require(source in 0..0xFF) { "Quelle außerhalb 0..255: $source" }
        require(destination in 0..0xFF) { "Ziel außerhalb 0..255: $destination" }
        require(data.isNotEmpty()) { "Telegramm ohne Kommando" }
        require(data.all { it in 0..0xFF }) { "Datenbyte außerhalb 0..255" }
        require(data.size + 2 <= 0xFF) { "Telegramm zu lang" }
    }

    val command: Int get() = data[0]

    /** Länge laut Längenbyte. */
    val lengthByte: Int get() = data.size + 2

    fun encode(): ByteArray {
        val out = ByteArray(lengthByte + 2)
        out[0] = source.toByte()
        out[1] = lengthByte.toByte()
        out[2] = destination.toByte()
        data.forEachIndexed { i, b -> out[3 + i] = b.toByte() }
        out[out.size - 1] = checksum(out, 0, out.size - 1).toByte()
        return out
    }

    fun toHex(): String = encode().joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    override fun toString(): String =
        "${IbusDevice.label(source)} -> ${IbusDevice.label(destination)}: ${toHex()}"

    companion object {
        fun checksum(bytes: ByteArray, from: Int, toExclusive: Int): Int {
            var x = 0
            for (i in from until toExclusive) x = x xor (bytes[i].toInt() and 0xFF)
            return x
        }

        fun of(source: Int, destination: Int, vararg data: Int) = IbusFrame(source, destination, data.toList())
    }
}
