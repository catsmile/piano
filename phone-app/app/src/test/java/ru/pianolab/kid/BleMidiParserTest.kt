package ru.pianolab.kid

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class BleMidiParserTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    private fun hex(a: ByteArray) = a.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    @Test
    fun noteOnSingleMessage() {
        val p = BleMidiParser()
        val out = p.feed(bytes(0x80, 0x80, 0x90, 0x24, 0x64))
        assertEquals(1, out.size)
        assertEquals("90 24 64", hex(out[0]))
    }

    @Test
    fun noteOnAndNoteOffWithTimestamps() {
        val p = BleMidiParser()
        val out = p.feed(bytes(0x80, 0x80, 0x90, 0x24, 0x64, 0x85, 0x80, 0x24, 0x00))
        assertEquals(2, out.size)
        assertEquals("90 24 64", hex(out[0]))
        assertEquals("80 24 00", hex(out[1]))
    }

    @Test
    fun runningStatusSharedTimestamp() {
        val p = BleMidiParser()
        val out = p.feed(bytes(0x80, 0x80, 0x90, 0x24, 0x64, 0x25, 0x50))
        assertEquals(2, out.size)
        assertEquals("90 24 64", hex(out[0]))
        assertEquals("90 25 50", hex(out[1]))
    }

    @Test
    fun runningStatusNextPacketWithTimestamp() {
        val p = BleMidiParser()
        val first = p.feed(bytes(0x80, 0x80, 0x90, 0x24, 0x64))
        val second = p.feed(bytes(0x80, 0x81, 0x24, 0x00))
        assertEquals(1, first.size)
        assertEquals(1, second.size)
        assertEquals("90 24 64", hex(first[0]))
        assertEquals("90 24 00", hex(second[0]))
    }

    @Test
    fun controlChange() {
        val p = BleMidiParser()
        val out = p.feed(bytes(0x80, 0x81, 0xB0, 0x40, 0x7F))
        assertEquals(1, out.size)
        assertEquals("B0 40 7F", hex(out[0]))
    }

    @Test
    fun programChangeOneDataByte() {
        val p = BleMidiParser()
        val out = p.feed(bytes(0x80, 0x80, 0xC0, 0x05))
        assertEquals(1, out.size)
        assertEquals("C0 05", hex(out[0]))
    }

    @Test
    fun timestampThatLooksLikeStatus() {
        val p = BleMidiParser()
        // timestampLow = 0xC5 (похож на status), затем 0x90 ...
        val out = p.feed(bytes(0x80, 0xC5, 0x90, 0x30, 0x7F))
        assertEquals(1, out.size)
        assertEquals("90 30 7F", hex(out[0]))
    }

    @Test
    fun realtimeBytesAreIgnored() {
        val p = BleMidiParser()
        val out = p.feed(bytes(0x80, 0x80, 0xF8, 0x90, 0x24, 0x64))
        assertEquals(1, out.size)
        assertEquals("90 24 64", hex(out[0]))
    }

    @Test
    fun manyMessagesInOnePacket() {
        val p = BleMidiParser()
        val packet = bytes(
            0x80, 0x80, 0x90, 0x24, 0x64,
            0x81, 0x80, 0x24, 0x00,
            0x82, 0xB0, 0x40, 0x7F,
            0x83, 0x90, 0x25, 0x70
        )
        val out = p.feed(packet)
        assertEquals(4, out.size)
        assertEquals("90 24 64", hex(out[0]))
        assertEquals("80 24 00", hex(out[1]))
        assertEquals("B0 40 7F", hex(out[2]))
        assertEquals("90 25 70", hex(out[3]))
    }

    @Test
    fun partialMessageContinuesInNextPacket() {
        val p = BleMidiParser()
        val first = p.feed(bytes(0x80, 0x80, 0x90, 0x24))
        assertEquals(0, first.size)
        val second = p.feed(bytes(0x80, 0x81, 0x64))
        assertEquals(1, second.size)
        assertEquals("90 24 64", hex(second[0]))
    }

    @Test
    fun resetClearsRunningStatus() {
        val p = BleMidiParser()
        p.feed(bytes(0x80, 0x80, 0x90, 0x24, 0x64))
        p.reset()
        val out = p.feed(bytes(0x80, 0x81, 0x25, 0x00))
        assertEquals(0, out.size)
    }
}
