package de.bordmonitor.core.ibus

import kotlin.test.Test
import kotlin.test.assertEquals

class IbusFrameParserTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    /** Zündung Stellung 2 vom Kombiinstrument, Prüfsumme von Hand gerechnet. */
    private val ignitionOn = bytes(0x80, 0x04, 0xBF, 0x11, 0x03, 0x29)

    @Test
    fun `parses a complete frame`() {
        val frames = IbusFrameParser().feed(ignitionOn)
        assertEquals(listOf(IbusFrame.of(0x80, 0xBF, 0x11, 0x03)), frames)
    }

    @Test
    fun `encode matches hand-computed bytes`() {
        assertEquals(ignitionOn.toList(), IbusFrame.of(0x80, 0xBF, 0x11, 0x03).encode().toList())
    }

    @Test
    fun `frame split across reads is assembled`() {
        val parser = IbusFrameParser()
        assertEquals(emptyList(), parser.feed(ignitionOn.copyOfRange(0, 2)))
        assertEquals(emptyList(), parser.feed(ignitionOn.copyOfRange(2, 5)))
        assertEquals(1, parser.feed(ignitionOn.copyOfRange(5, 6)).size)
    }

    @Test
    fun `resynchronises after garbage`() {
        val parser = IbusFrameParser()
        val second = IbusFrame.of(0x80, 0xBF, 0x18, 25, 21).encode()
        val stream = bytes(0x13, 0x37, 0x05) + ignitionOn + bytes(0xAA) + second
        val frames = parser.feed(stream)
        assertEquals(2, frames.size)
        assertEquals(0x11, frames[0].command)
        assertEquals(0x18, frames[1].command)
        assertEquals(4L, parser.discardedBytes)
    }

    @Test
    fun `corrupted checksum is dropped and counted`() {
        val parser = IbusFrameParser()
        val broken = ignitionOn.copyOf().also { it[5] = 0x28 }
        assertEquals(emptyList(), parser.feed(broken))
        assertEquals(1, parser.checksumErrors)
        assertEquals(1, parser.feed(ignitionOn).size)
    }

    @Test
    fun `round trips arbitrary frames`() {
        val frame = IbusFrame(0x68, 0x3B, listOf(0x23, 0x62, 0x30) + "RADIO".map { it.code })
        assertEquals(listOf(frame), IbusFrameParser().feed(frame.encode()))
    }
}
