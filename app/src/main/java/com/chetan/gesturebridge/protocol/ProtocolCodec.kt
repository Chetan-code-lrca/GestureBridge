package com.chetan.gesturebridge.protocol

/**
 * Outcome of strictly decoding raw wire bytes into a [ProtocolPacket].
 */
sealed interface DecodeResult {
    data class Success(val packet: ProtocolPacket) : DecodeResult

    data class Failure(
        val errorCode: ProtocolStatusCode,
        val reason: String,
        val sequenceNumber: Int? = null,
        val rawCommand: Int? = null
    ) : DecodeResult
}

/**
 * Deterministic, pure Kotlin encoder and strict decoder for GestureBridge Protocol v1.
 *
 * Never throws on arbitrary or malformed incoming byte arrays.
 */
object ProtocolCodec {

    fun encode(packet: ProtocolPacket): ByteArray {
        val payloadSize = packet.payload.size
        require(packet.version == ProtocolConstants.PROTOCOL_VERSION) {
            "Unsupported protocol version: ${packet.version}"
        }
        if (
            packet.messageType == ProtocolMessageType.ACK ||
            packet.messageType == ProtocolMessageType.NACK
        ) {
            require(payloadSize == ProtocolConstants.ACK_NACK_PAYLOAD_SIZE_BYTES) {
                "${packet.messageType} requires a 1-byte status/error payload, got $payloadSize"
            }
            require(ProtocolStatusCode.fromWireValue(packet.payload[0].toInt() and 0xFF) != null) {
                "Unknown status/error code: 0x${(packet.payload[0].toInt() and 0xFF).toString(16)}"
            }
        }

        val totalSize = ProtocolConstants.HEADER_SIZE_BYTES + payloadSize + ProtocolConstants.CRC_SIZE_BYTES
        val buffer = ByteArray(totalSize)

        buffer[0] = (packet.version and 0xFF).toByte()
        buffer[1] = (packet.messageType.wireValue and 0xFF).toByte()
        buffer[2] = (packet.sequenceNumber and 0xFF).toByte() // LE low byte
        buffer[3] = ((packet.sequenceNumber ushr 8) and 0xFF).toByte() // LE high byte
        buffer[4] = (packet.command.wireValue and 0xFF).toByte()
        buffer[5] = (payloadSize and 0xFF).toByte()

        if (payloadSize > 0) {
            packet.payload.copyInto(buffer, destinationOffset = ProtocolConstants.HEADER_SIZE_BYTES)
        }

        val crcOffset = ProtocolConstants.HEADER_SIZE_BYTES + payloadSize
        val crc = Crc16.compute(buffer, offset = 0, length = crcOffset)
        buffer[crcOffset] = (crc and 0xFF).toByte() // LE low byte
        buffer[crcOffset + 1] = ((crc ushr 8) and 0xFF).toByte() // LE high byte

        return buffer
    }

    fun decode(bytes: ByteArray): DecodeResult {
        if (bytes.size < ProtocolConstants.MIN_PACKET_SIZE_BYTES) {
            return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.INVALID_PACKET,
                reason = "Truncated packet: ${bytes.size} bytes (minimum ${ProtocolConstants.MIN_PACKET_SIZE_BYTES})"
            )
        }
        if (bytes.size > ProtocolConstants.MAX_PACKET_SIZE_BYTES) {
            return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.INVALID_PACKET,
                reason = "Oversized packet: ${bytes.size} bytes (maximum ${ProtocolConstants.MAX_PACKET_SIZE_BYTES})"
            )
        }

        val version = bytes[0].toInt() and 0xFF
        val rawMessageType = bytes[1].toInt() and 0xFF
        val seqLo = bytes[2].toInt() and 0xFF
        val seqHi = bytes[3].toInt() and 0xFF
        val sequenceNumber = seqLo or (seqHi shl 8)
        val rawCommand = bytes[4].toInt() and 0xFF
        val payloadLength = bytes[5].toInt() and 0xFF

        if (version != ProtocolConstants.PROTOCOL_VERSION) {
            return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.UNSUPPORTED_VERSION,
                reason = "Unsupported protocol version: $version (expected ${ProtocolConstants.PROTOCOL_VERSION})",
                sequenceNumber = sequenceNumber,
                rawCommand = rawCommand
            )
        }

        if (payloadLength > ProtocolConstants.MAX_PAYLOAD_SIZE_BYTES) {
            return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.INVALID_PACKET,
                reason = "Invalid payload length: $payloadLength (maximum ${ProtocolConstants.MAX_PAYLOAD_SIZE_BYTES})",
                sequenceNumber = sequenceNumber,
                rawCommand = rawCommand
            )
        }

        val expectedSize = ProtocolConstants.HEADER_SIZE_BYTES + payloadLength + ProtocolConstants.CRC_SIZE_BYTES
        if (bytes.size != expectedSize) {
            return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.INVALID_PACKET,
                reason = if (bytes.size < expectedSize) {
                    "Truncated payload/CRC: got ${bytes.size} bytes, expected $expectedSize"
                } else {
                    "Unexpected trailing bytes: got ${bytes.size} bytes, expected $expectedSize"
                },
                sequenceNumber = sequenceNumber,
                rawCommand = rawCommand
            )
        }

        val crcOffset = ProtocolConstants.HEADER_SIZE_BYTES + payloadLength
        val expectedCrc = Crc16.compute(bytes, offset = 0, length = crcOffset)
        val receivedCrcLo = bytes[crcOffset].toInt() and 0xFF
        val receivedCrcHi = bytes[crcOffset + 1].toInt() and 0xFF
        val receivedCrc = receivedCrcLo or (receivedCrcHi shl 8)

        if (receivedCrc != expectedCrc) {
            return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.INVALID_PACKET,
                reason = "CRC mismatch: received 0x${receivedCrc.toString(16)}, expected 0x${expectedCrc.toString(16)}",
                sequenceNumber = sequenceNumber,
                rawCommand = rawCommand
            )
        }

        val messageType = ProtocolMessageType.fromWireValue(rawMessageType)
            ?: return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.INVALID_PACKET,
                reason = "Unknown message type: 0x${rawMessageType.toString(16)}",
                sequenceNumber = sequenceNumber,
                rawCommand = rawCommand
            )

        val command = ProtocolCommand.fromWireValue(rawCommand)
            ?: return DecodeResult.Failure(
                errorCode = ProtocolStatusCode.UNKNOWN_COMMAND,
                reason = "Unknown command: 0x${rawCommand.toString(16)}",
                sequenceNumber = sequenceNumber,
                rawCommand = rawCommand
            )

        val payload = if (payloadLength == 0) {
            ByteArray(0)
        } else {
            bytes.copyOfRange(ProtocolConstants.HEADER_SIZE_BYTES, crcOffset)
        }

        if (messageType == ProtocolMessageType.ACK || messageType == ProtocolMessageType.NACK) {
            if (payload.size != ProtocolConstants.ACK_NACK_PAYLOAD_SIZE_BYTES) {
                return DecodeResult.Failure(
                    errorCode = ProtocolStatusCode.INVALID_PACKET,
                    reason = "$messageType requires 1-byte status payload, got ${payload.size}",
                    sequenceNumber = sequenceNumber,
                    rawCommand = rawCommand
                )
            }
            if (ProtocolStatusCode.fromWireValue(payload[0].toInt() and 0xFF) == null) {
                return DecodeResult.Failure(
                    errorCode = ProtocolStatusCode.INVALID_PACKET,
                    reason = "Unknown status code in $messageType: 0x${(payload[0].toInt() and 0xFF).toString(16)}",
                    sequenceNumber = sequenceNumber,
                    rawCommand = rawCommand
                )
            }
        }

        return DecodeResult.Success(
            ProtocolPacket(
                version = version,
                messageType = messageType,
                sequenceNumber = sequenceNumber,
                command = command,
                payload = payload
            )
        )
    }
}
