package ru.pianolab.kid

/**
 * Парсер BLE-MIDI пакетов (GATT notifications).
 *
 * Формат BLE-MIDI: [header] { [timestampLow] MIDI-байты } ...
 * header и timestampLow имеют старший бит 1; байты данных — 0.
 * Running status и незавершённые сообщения сохраняются между пакетами.
 */
class BleMidiParser {
    private var runningStatus = 0
    private var inSysex = false
    private var partialStatus = 0
    private val partialData = ArrayList<Int>(2)
    private var pendingData = ArrayList<Int>(2) // данные, пришедшие до статуса (running status)

    fun reset() {
        runningStatus = 0
        inSysex = false
        partialStatus = 0
        partialData.clear()
        pendingData.clear()
    }

    fun feed(packet: ByteArray): List<ByteArray> {
        val out = ArrayList<ByteArray>()
        if (packet.isEmpty()) return out
        var i = 0
        if ((packet[0].toInt() and 0x80) != 0) i = 1 // header
        var needTimestamp = true

        while (i < packet.size) {
            val b = packet[i].toInt() and 0xFF

            // System Realtime (clock, start/stop, active sensing) — пропускаем
            if (b >= 0xF8) { i++; continue }

            if (inSysex) {
                if (b == 0xF7) { inSysex = false; needTimestamp = true }
                i++
                continue
            }

            // В начале группы всегда идёт timestampLow (старший бит 1)
            if (needTimestamp && b >= 0x80) {
                i++
                needTimestamp = false
                continue
            }

            // Новый статус-байт?
            var status: Int
            if (b >= 0x80) {
                if (b == 0xF0) { inSysex = true; i++; continue }
                if (b >= 0xF0) { i++; needTimestamp = true; continue } // system common игнорируем
                runningStatus = b
                partialStatus = b
                partialData.clear()
                pendingData.clear()
                status = b
                i++
            } else {
                // Байт данных на границе: либо продолжение running status,
                // либо продолжение ранее начатого сообщения
                if (partialStatus == 0 && runningStatus == 0) { i++; needTimestamp = true; continue }
                status = if (partialStatus != 0) partialStatus else runningStatus
                if (partialStatus == 0) {
                    partialStatus = runningStatus
                    partialData.clear()
                }
            }

            val expected = expectedData(status)
            while (partialData.size < expected && i < packet.size) {
                val d = packet[i].toInt() and 0xFF
                if (d >= 0xF8) { i++; continue } // realtime
                if (d >= 0x80) break // timestampLow или новый статус — прервёт сообщение
                partialData.add(d)
                i++
            }

            if (partialData.size == expected) {
                val msg = ByteArray(1 + expected)
                msg[0] = status.toByte()
                for (k in 0 until expected) msg[1 + k] = partialData[k].toByte()
                out.add(msg)
                partialStatus = 0
                partialData.clear()
                needTimestamp = true
            } else {
                // Сообщение разорвано timestamp-байтом: сохраним статус+данные до следующего пакета.
                // Следующий байт с старшим битом — timestamp, его пропустим.
                needTimestamp = true
            }
        }
        return out
    }

    private fun expectedData(status: Int): Int = when (status and 0xF0) {
        0xC0, 0xD0 -> 1
        else -> 2
    }
}
