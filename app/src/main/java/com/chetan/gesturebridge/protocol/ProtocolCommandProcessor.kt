package com.chetan.gesturebridge.protocol

/**
 * Pure Kotlin result of asking the host platform to perform a [ProtocolCommand].
 */
enum class CommandExecutionOutcome {
    ACCEPTED,
    ACCESSIBILITY_UNAVAILABLE,
    ACTION_REJECTED,
    INTERNAL_ERROR
}

/**
 * Platform-independent command execution boundary injected into [ProtocolCommandProcessor].
 */
fun interface CommandActionHandler {
    fun execute(command: ProtocolCommand): CommandExecutionOutcome
}

/**
 * Hardware-independent processor for incoming binary protocol frames.
 *
 * Pipeline:
 * 1. Decode & validate wire bytes via [ProtocolCodec.decode].
 * 2. Check sequence validity & duplicates via [SequenceManager].
 * 3. Handle `PING` / `HEARTBEAT` without invoking navigation actions.
 * 4. Route navigation commands (`BACK`, `HOME`, `RECENTS`, `SCREENSHOT`) to [actionHandler].
 * 5. Emit a typed `ACK` or `NACK` [ProtocolPacket] response.
 */
class ProtocolCommandProcessor(
    private val sequenceManager: SequenceManager = SequenceManager(),
    private val actionHandler: CommandActionHandler
) {
    /**
     * Processes raw wire bytes (e.g., from a BLE characteristic notification or simulator).
     * Never throws on malformed input and never executes navigation for invalid packets.
     */
    fun processBytes(rawBytes: ByteArray): ProtocolPacket {
        return when (val decoded = ProtocolCodec.decode(rawBytes)) {
            is DecodeResult.Failure -> {
                val safeSeq = (decoded.sequenceNumber ?: 0) and ProtocolConstants.MAX_SEQUENCE_NUMBER
                val safeCmd = decoded.rawCommand?.let { ProtocolCommand.fromWireValue(it) }
                    ?: ProtocolCommand.PING
                ProtocolPacket.nack(safeSeq, safeCmd, decoded.errorCode)
            }

            is DecodeResult.Success -> processPacket(decoded.packet)
        }
    }

    /**
     * Processes an already-decoded [ProtocolPacket].
     */
    fun processPacket(packet: ProtocolPacket): ProtocolPacket {
        if (packet.version != ProtocolConstants.PROTOCOL_VERSION) {
            return ProtocolPacket.nack(
                packet.sequenceNumber,
                packet.command,
                ProtocolStatusCode.UNSUPPORTED_VERSION
            )
        }

        if (packet.messageType == ProtocolMessageType.HEARTBEAT) {
            return ProtocolPacket.ack(
                packet.sequenceNumber,
                packet.command,
                ProtocolStatusCode.OK
            )
        }

        if (packet.messageType != ProtocolMessageType.COMMAND) {
            return ProtocolPacket.nack(
                packet.sequenceNumber,
                packet.command,
                ProtocolStatusCode.INVALID_PACKET
            )
        }

        return when (sequenceManager.evaluate(packet.sequenceNumber)) {
            SequenceCheckResult.DUPLICATE -> ProtocolPacket.nack(
                packet.sequenceNumber,
                packet.command,
                ProtocolStatusCode.DUPLICATE_SEQUENCE
            )

            SequenceCheckResult.OUT_OF_ORDER -> ProtocolPacket.nack(
                packet.sequenceNumber,
                packet.command,
                ProtocolStatusCode.OUT_OF_ORDER_SEQUENCE
            )

            SequenceCheckResult.ACCEPTED -> executeAcceptedCommand(packet)
        }
    }

    /**
     * Clears sequence tracking on transport disconnect/reconnect.
     */
    fun resetSession() {
        sequenceManager.reset()
    }

    private fun executeAcceptedCommand(packet: ProtocolPacket): ProtocolPacket {
        if (packet.command == ProtocolCommand.PING) {
            return ProtocolPacket.ack(packet.sequenceNumber, ProtocolCommand.PING, ProtocolStatusCode.OK)
        }

        return try {
            when (actionHandler.execute(packet.command)) {
                CommandExecutionOutcome.ACCEPTED -> ProtocolPacket.ack(
                    packet.sequenceNumber,
                    packet.command,
                    ProtocolStatusCode.OK
                )

                CommandExecutionOutcome.ACCESSIBILITY_UNAVAILABLE -> ProtocolPacket.nack(
                    packet.sequenceNumber,
                    packet.command,
                    ProtocolStatusCode.ACCESSIBILITY_UNAVAILABLE
                )

                CommandExecutionOutcome.ACTION_REJECTED -> ProtocolPacket.nack(
                    packet.sequenceNumber,
                    packet.command,
                    ProtocolStatusCode.ACTION_REJECTED
                )

                CommandExecutionOutcome.INTERNAL_ERROR -> ProtocolPacket.nack(
                    packet.sequenceNumber,
                    packet.command,
                    ProtocolStatusCode.INTERNAL_ERROR
                )
            }
        } catch (_: Throwable) {
            ProtocolPacket.nack(
                packet.sequenceNumber,
                packet.command,
                ProtocolStatusCode.INTERNAL_ERROR
            )
        }
    }
}
