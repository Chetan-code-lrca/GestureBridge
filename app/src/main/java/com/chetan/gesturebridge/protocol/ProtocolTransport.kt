package com.chetan.gesturebridge.protocol

import kotlinx.coroutines.flow.StateFlow

/**
 * Transport connection state shared by both the debug virtual ESP32 transport
 * and future real Android BLE GATT implementations.
 */
enum class TransportConnectionState {
    DISCONNECTED,
    CONNECTED
}

/**
 * Hardware-independent transport abstraction for receiving raw command bytes
 * and sending raw ACK/NACK response bytes.
 */
interface DeviceTransport {
    val connectionState: StateFlow<TransportConnectionState>

    fun connect()

    fun disconnect()

    fun sendResponse(bytes: ByteArray): Boolean

    fun setIncomingBytesListener(listener: ((ByteArray) -> Unit)?)
}
