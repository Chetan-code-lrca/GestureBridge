package com.chetan.gesturebridge.protocol

/**
 * Wire-level constants for GestureBridge Binary Protocol v1.
 *
 * Packet layout (all multi-byte integers are little-endian):
 * - Byte 0: Protocol version (`0x01`)
 * - Byte 1: Message type ([ProtocolMessageType])
 * - Bytes 2..3: Unsigned 16-bit sequence number (`0..65535`, LE)
 * - Byte 4: Command ([ProtocolCommand])
 * - Byte 5: Payload length `N` (`0..64`)
 * - Bytes 6..(6+N-1): Payload bytes
 * - Bytes (6+N)..(7+N): CRC-16/CCITT-FALSE over bytes `0..(5+N)` (LE)
 *
 * Any breaking change to this wire layout MUST increment [PROTOCOL_VERSION].
 */
object ProtocolConstants {
    const val PROTOCOL_VERSION: Int = 0x01
    const val HEADER_SIZE_BYTES: Int = 6
    const val CRC_SIZE_BYTES: Int = 2
    const val MIN_PACKET_SIZE_BYTES: Int = HEADER_SIZE_BYTES + CRC_SIZE_BYTES
    const val MAX_PAYLOAD_SIZE_BYTES: Int = 64
    const val MAX_PACKET_SIZE_BYTES: Int = HEADER_SIZE_BYTES + MAX_PAYLOAD_SIZE_BYTES + CRC_SIZE_BYTES
    const val MAX_SEQUENCE_NUMBER: Int = 0xFFFF
    const val ACK_NACK_PAYLOAD_SIZE_BYTES: Int = 1
}

enum class ProtocolMessageType(val wireValue: Int) {
    COMMAND(0x01),
    HEARTBEAT(0x02),
    ACK(0x80),
    NACK(0x81);

    companion object {
        fun fromWireValue(value: Int): ProtocolMessageType? =
            entries.firstOrNull { it.wireValue == (value and 0xFF) }
    }
}

enum class ProtocolCommand(val wireValue: Int) {
    BACK(0x01),
    HOME(0x02),
    RECENTS(0x03),
    SCREENSHOT(0x04),
    PING(0x05);

    companion object {
        fun fromWireValue(value: Int): ProtocolCommand? =
            entries.firstOrNull { it.wireValue == (value and 0xFF) }
    }
}

/**
 * Stable status and error codes carried as the 1-byte payload of `ACK` / `NACK` packets.
 */
enum class ProtocolStatusCode(val wireValue: Int) {
    OK(0x00),
    INVALID_PACKET(0x01),
    UNSUPPORTED_VERSION(0x02),
    UNKNOWN_COMMAND(0x03),
    DUPLICATE_SEQUENCE(0x04),
    ACCESSIBILITY_UNAVAILABLE(0x05),
    ACTION_REJECTED(0x06),
    INTERNAL_ERROR(0x07),
    OUT_OF_ORDER_SEQUENCE(0x08);

    companion object {
        fun fromWireValue(value: Int): ProtocolStatusCode? =
            entries.firstOrNull { it.wireValue == (value and 0xFF) }
    }
}

/**
 * Validated in-memory representation of a GestureBridge binary protocol packet.
 */
data class ProtocolPacket(
    val version: Int = ProtocolConstants.PROTOCOL_VERSION,
    val messageType: ProtocolMessageType,
    val sequenceNumber: Int,
    val command: ProtocolCommand,
    val payload: ByteArray = ByteArray(0)
) {
    init {
        require(version in 0..0xFF) { "version must be in 0..255, was $version" }
        require(sequenceNumber in 0..ProtocolConstants.MAX_SEQUENCE_NUMBER) {
            "sequenceNumber must be in 0..${ProtocolConstants.MAX_SEQUENCE_NUMBER}, was $sequenceNumber"
        }
        require(payload.size <= ProtocolConstants.MAX_PAYLOAD_SIZE_BYTES) {
            "payload size must be <= ${ProtocolConstants.MAX_PAYLOAD_SIZE_BYTES}, was ${payload.size}"
        }
    }

    val statusCode: ProtocolStatusCode?
        get() = if (
            (messageType == ProtocolMessageType.ACK || messageType == ProtocolMessageType.NACK) &&
            payload.size == ProtocolConstants.ACK_NACK_PAYLOAD_SIZE_BYTES
        ) {
            ProtocolStatusCode.fromWireValue(payload[0].toInt() and 0xFF)
        } else {
            null
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ProtocolPacket) return false
        return version == other.version &&
            messageType == other.messageType &&
            sequenceNumber == other.sequenceNumber &&
            command == other.command &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = version
        result = 31 * result + messageType.hashCode()
        result = 31 * result + sequenceNumber
        result = 31 * result + command.hashCode()
        result = 31 * result + payload.contentHashCode()
        return result
    }

    companion object {
        fun command(
            sequenceNumber: Int,
            command: ProtocolCommand,
            payload: ByteArray = ByteArray(0)
        ): ProtocolPacket = ProtocolPacket(
            version = ProtocolConstants.PROTOCOL_VERSION,
            messageType = ProtocolMessageType.COMMAND,
            sequenceNumber = sequenceNumber,
            command = command,
            payload = payload.copyOf()
        )

        fun heartbeat(
            sequenceNumber: Int,
            payload: ByteArray = ByteArray(0)
        ): ProtocolPacket = ProtocolPacket(
            version = ProtocolConstants.PROTOCOL_VERSION,
            messageType = ProtocolMessageType.HEARTBEAT,
            sequenceNumber = sequenceNumber,
            command = ProtocolCommand.PING,
            payload = payload.copyOf()
        )

        fun ack(
            sequenceNumber: Int,
            command: ProtocolCommand,
            status: ProtocolStatusCode = ProtocolStatusCode.OK
        ): ProtocolPacket = ProtocolPacket(
            version = ProtocolConstants.PROTOCOL_VERSION,
            messageType = ProtocolMessageType.ACK,
            sequenceNumber = sequenceNumber,
            command = command,
            payload = byteArrayOf(status.wireValue.toByte())
        )

        fun nack(
            sequenceNumber: Int,
            command: ProtocolCommand,
            errorCode: ProtocolStatusCode
        ): ProtocolPacket = ProtocolPacket(
            version = ProtocolConstants.PROTOCOL_VERSION,
            messageType = ProtocolMessageType.NACK,
            sequenceNumber = sequenceNumber,
            command = command,
            payload = byteArrayOf(errorCode.wireValue.toByte())
        )
    }
}

/**
 * Formats bytes as uppercase space-separated hex (e.g., `"01 01 0A 00"`).
 */
fun ByteArray.toHexString(): String = joinToString(" ") { byte ->
    val v = byte.toInt() and 0xFF
    val hi = "0123456789ABCDEF"[v ushr 4]
    val lo = "0123456789ABCDEF"[v and 0x0F]
    "$hi$lo"
}
