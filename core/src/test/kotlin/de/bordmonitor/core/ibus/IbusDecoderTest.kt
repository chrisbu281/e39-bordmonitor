package de.bordmonitor.core.ibus

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class IbusDecoderTest {
    private val ike = IbusDevice.IKE.address
    private val glo = IbusDevice.GLO.address

    @Test
    fun ignition() {
        val states = listOf(0x00, 0x01, 0x03, 0x07).map {
            (IbusDecoder.decode(IbusFrame.of(ike, glo, 0x11, it)) as IbusMessage.Ignition).state
        }
        assertEquals(listOf(IgnitionState.OFF, IgnitionState.KL_R, IgnitionState.KL_15, IgnitionState.START), states)
    }

    @Test
    fun `speed in 2 kmh steps and rpm in 100 steps`() {
        assertEquals(IbusMessage.SpeedRpm(100, 2700), IbusDecoder.decode(IbusFrame.of(ike, glo, 0x18, 50, 27)))
    }

    @Test
    fun `temperatures are signed`() {
        assertEquals(
            IbusMessage.Temperatures(outsideC = -7, coolantC = 88),
            IbusDecoder.decode(IbusFrame.of(ike, glo, 0x19, 0xF9, 88, 0x00)),
        )
    }

    @Test
    fun `odometer is little endian`() {
        val km = 238_512
        val frame = IbusFrame.of(ike, glo, 0x17, km and 0xFF, (km shr 8) and 0xFF, km shr 16, 0x00, 0x00)
        assertEquals(IbusMessage.Odometer(km), IbusDecoder.decode(frame))
    }

    @Test
    fun `obc text is trimmed and field resolved`() {
        val text = "  9.8 L/100".map { it.code }
        val msg = IbusDecoder.decode(IbusFrame(ike, IbusDevice.ANZV.address, listOf(0x24, 0x04, 0x00) + text))
        assertIs<IbusMessage.ObcText>(msg)
        assertEquals(ObcField.CONSUMPTION_1, msg.field)
        assertEquals("9.8 L/100", msg.text)
        assertEquals(9.8, IbusDecoder.numberIn(msg.text))
    }

    @Test
    fun `frames from other devices are not interpreted`() {
        assertIs<IbusMessage.Unknown>(IbusDecoder.decode(IbusFrame.of(0x68, glo, 0x18, 50, 27)))
    }

    @Test
    fun `truncated frames do not crash`() {
        assertIs<IbusMessage.Unknown>(IbusDecoder.decode(IbusFrame.of(ike, glo, 0x18, 50)))
        assertIs<IbusMessage.Unknown>(IbusDecoder.decode(IbusFrame.of(ike, glo, 0x17, 1, 2)))
    }

    @Test
    fun `numberIn accepts comma`() {
        assertEquals(-3.5, IbusDecoder.numberIn("-3,5°C"))
        assertEquals(null, IbusDecoder.numberIn("--.- L/100"))
    }
}
