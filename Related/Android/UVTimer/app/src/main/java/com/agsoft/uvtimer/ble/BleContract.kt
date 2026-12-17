package com.agsoft.uvtimer.ble

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

object BleContract {
    const val DEVICE_NAME = "UVTimer"

    val SERVICE_UUID: UUID = UUID.fromString("f387825f-e2ac-435a-972c-032473091597")

    val SET_TIME_UUID: UUID = UUID.fromString("90a421e3-8f4c-4fdb-8329-fb81651a77e2")

    val CONTROL_UUID: UUID = UUID.fromString("6c65f530-0188-4057-aa10-c1aed0526f98")

    val STATUS_UUID: UUID = UUID.fromString("4c955014-9008-40eb-9000-9af2236a987e")

    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    const val CONTROL_START: Byte = 0x01
    const val CONTROL_STOP: Byte = 0x00

    fun uint32ToLeBytes(value: Long): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value.toInt()).array()

    fun leBytesToUint32(bytes: ByteArray): Long {
        if (bytes.size < 4) return 0L
        return ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
    }
}
