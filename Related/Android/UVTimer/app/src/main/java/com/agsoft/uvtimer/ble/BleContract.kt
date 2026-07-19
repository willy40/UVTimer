package com.agsoft.uvtimer.ble

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Kontrakt GATT wystawiany przez firmware ESP32-C3 (patrz .claude/CLAUDE.md).
 * Wszystkie wartości liczbowe w protokole są little-endian.
 */
object BleContract {
    /** Nazwa reklamowanego urządzenia BLE. */
    const val DEVICE_NAME = "UVTimer"

    val SERVICE_UUID: UUID = UUID.fromString("f387825f-e2ac-435a-972c-032473091597")

    /** SET_TIME (write) — 4 bajty uint32 LE, sekundy naświetlania. */
    val SET_TIME_UUID: UUID = UUID.fromString("90a421e3-8f4c-4fdb-8329-fb81651a77e2")

    /** CONTROL (write) — 1 bajt: 0x01 START, 0x00 STOP. */
    val CONTROL_UUID: UUID = UUID.fromString("6c65f530-0188-4057-aa10-c1aed0526f98")

    /** STATUS (notify) — 4 bajty uint32 LE, pozostałe sekundy (0 = bezczynny). */
    val STATUS_UUID: UUID = UUID.fromString("4c955014-9008-40eb-9000-9af2236a987e")

    /** Standardowy deskryptor CCCD do włączania notyfikacji. */
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val CONTROL_START: Byte = 0x01
    const val CONTROL_STOP: Byte = 0x00

    /** Koduje sekundy jako 4 bajty uint32 little-endian (dla SET_TIME). */
    fun uint32ToLeBytes(value: Long): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value.toInt()).array()

    /** Dekoduje 4 bajty uint32 little-endian na wartość (dla STATUS). */
    fun leBytesToUint32(bytes: ByteArray): Long {
        if (bytes.size < 4) return 0L
        return ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
    }
}
