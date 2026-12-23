package com.chetan.gesturebridge.protocol

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Fault types the debug Virtual ESP32 simulator can inject to verify strict decoding.
 */
enum class MalformedPacketType(val label: String) {
    BAD_CRC("Bad CRC"),
    TRUNCATED("Truncated"),
    UNSUPPORTED_VERSION("Bad Ver"),
    UNKNOWN_COMMAND("Unknown Cmd"),
    TRAILING_BYTES("Extra Bytes")
}

/**
 * Direction tag for entries recorded in the simulator's bounded packet log.
 */
enum class PacketLogDirection {
    TX_DEVICE,
    RX_RESPONSE,
    SYSTEM
}

/**
 * Single entry in the debug Virtual ESP32 packet log.
 */
data class ProtocolLogEntry(
    val id: Long,
    val timestampMs: Long,
    val direction: PacketLogDirection,
    val rawHex: String,
    val summary: String,
    val statusCode: ProtocolStatusCode? = null
)

/**
 * Debug-only virtual ESP32-S3 transport implementing [DeviceTransport].
 *
 * Encodes real Protocol v1 binary frames and sends them through the exact same
 * listener / decoder / [ProtocolCommandProcessor] pipeline that a future Android
 * BLE GATT client will use.
 */
class VirtualEsp32Transport(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val scheduler: (delayMs: Long, block: () -> Unit) -> Unit = { _, block -> block() },
    private val onSessionReset: () -> Unit = {},
    private val maxLogSize: Int = DEFAULT_MAX_LOG_SIZE
) : DeviceTransport {

    init {
        require(maxLogSize > 0) { "maxLogSize must be > 0, was $maxLogSize" }
    }

    private val _connectionState = MutableStateFlow(TransportConnectionState.CONNECTED)
    override val connectionState: StateFlow<TransportConnectionState> = _connectionState.asStateFlow()

    private val _simulatedDelayMs = MutableStateFlow(0L)
    val simulatedDelayMs: StateFlow<Long> = _simulatedDelayMs.asStateFlow()

    private val _packetLog = MutableStateFlow<List<ProtocolLogEntry>>(emptyList())
    val packetLog: StateFlow<List<ProtocolLogEntry>> = _packetLog.asStateFlow()

    private var listener: ((ByteArray) -> Unit)? = null
    private var nextSequence: Int = 0
    private var lastSentRawFrame: ByteArray? = null
    private var logCounter: Long = 0L

    override fun setIncomingBytesListener(listener: ((ByteArray) -> Unit)?) {
        this.listener = listener
    }

    override fun connect() {
        _connectionState.value = TransportConnectionState.CONNECTED
        onSessionReset()
        lastSentRawFrame = null
        appendLog(
            direction = PacketLogDirection.SYSTEM,
            rawHex = "",
            summary = "Virtual ESP32 connected (session reset)"
        )
    }

    override fun disconnect() {
        _connectionState.value = TransportConnectionState.DISCONNECTED
        onSessionReset()
        appendLog(
            direction = PacketLogDirection.SYSTEM,
            rawHex = "",
            summary = "Virtual ESP32 disconnected"
        )
    }

    fun setSimulatedDelayMs(delayMs: Long) {
        _simulatedDelayMs.value = delayMs.coerceAtLeast(0L)
    }

    fun currentNextSequence(): Int = nextSequence

    fun hasLastSentFrame(): Boolean = lastSentRawFrame != null

    fun setNextSequenceForTesting(sequence: Int) {
        require(sequence in 0..ProtocolConstants.MAX_SEQUENCE_NUMBER)
        nextSequence = sequence
    }

    fun sendCommand(
        command: ProtocolCommand,
        payload: ByteArray = ByteArray(0)
    ): Boolean {
        val seq = allocateSequence()
        val packet = ProtocolPacket.command(seq, command, payload)
        val raw = ProtocolCodec.encode(packet)
        return transmitRaw(raw, "CMD ${command.name} seq=$seq (${payload.size}B payload)", saveAsLast = true)
    }

    fun sendHeartbeat(): Boolean {
        val seq = allocateSequence()
        val packet = ProtocolPacket.heartbeat(seq)
        val raw = ProtocolCodec.encode(packet)
        return transmitRaw(raw, "HEARTBEAT seq=$seq", saveAsLast = true)
    }

    fun sendDuplicate(): Boolean {
        val previous = lastSentRawFrame ?: run {
            appendLog(
                direction = PacketLogDirection.SYSTEM,
                rawHex = "",
                summary = "No previous packet to duplicate"
            )
            return false
        }
        return transmitRaw(previous.copyOf(), "DUPLICATE replay of previous packet", saveAsLast = false)
    }

    fun sendMalformed(fault: MalformedPacketType): Boolean {
        val seq = allocateSequence()
        val base = ProtocolCodec.encode(ProtocolPacket.command(seq, ProtocolCommand.BACK))
        val corrupted = when (fault) {
            MalformedPacketType.BAD_CRC -> base.copyOf().also { it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0xFF).toByte() }
            MalformedPacketType.TRUNCATED -> base.copyOf(base.size - 3)
            MalformedPacketType.UNSUPPORTED_VERSION -> buildWithValidCrc(
                base.copyOf().also { it[0] = 0x02 }
            )
            MalformedPacketType.UNKNOWN_COMMAND -> buildWithValidCrc(
                base.copyOf().also { it[4] = 0x7F }
            )
            MalformedPacketType.TRAILING_BYTES -> base + byteArrayOf(0xAA.toByte(), 0xBB.toByte())
        }
        return transmitRaw(corrupted, "FAULT ${fault.label} seq=$seq", saveAsLast = false)
    }

    override fun sendResponse(bytes: ByteArray): Boolean {
        if (_connectionState.value != TransportConnectionState.CONNECTED) {
            appendLog(
                direction = PacketLogDirection.SYSTEM,
                rawHex = bytes.toHexString(),
                summary = "Response dropped (disconnected)"
            )
            return false
        }
        val summary: String
        val status: ProtocolStatusCode?
        when (val decoded = ProtocolCodec.decode(bytes)) {
            is DecodeResult.Success -> {
                val p = decoded.packet
                status = p.statusCode
                summary = "${p.messageType.name} ${p.command.name} seq=${p.sequenceNumber} status=${status?.name ?: "?"}"
            }

            is DecodeResult.Failure -> {
                status = decoded.errorCode
                summary = "Invalid response: ${decoded.reason}"
            }
        }
        appendLog(
            direction = PacketLogDirection.RX_RESPONSE,
            rawHex = bytes.toHexString(),
            summary = summary,
            statusCode = status
        )
        return true
    }

    fun clearLog() {
        _packetLog.value = emptyList()
    }

    private fun transmitRaw(
        bytes: ByteArray,
        summary: String,
        saveAsLast: Boolean
    ): Boolean {
        if (_connectionState.value != TransportConnectionState.CONNECTED) {
            appendLog(
                direction = PacketLogDirection.SYSTEM,
                rawHex = bytes.toHexString(),
                summary = "TX dropped (disconnected): $summary"
            )
            return false
        }
        if (saveAsLast) {
            lastSentRawFrame = bytes.copyOf()
        }
        appendLog(
            direction = PacketLogDirection.TX_DEVICE,
            rawHex = bytes.toHexString(),
            summary = summary
        )
        val target = listener ?: return false
        val delay = _simulatedDelayMs.value
        val frameCopy = bytes.copyOf()
        scheduler(delay) {
            if (_connectionState.value == TransportConnectionState.CONNECTED) {
                target(frameCopy)
            } else {
                appendLog(
                    direction = PacketLogDirection.SYSTEM,
                    rawHex = frameCopy.toHexString(),
                    summary = "Delayed packet dropped after disconnect"
                )
            }
        }
        return true
    }

    private fun allocateSequence(): Int {
        val current = nextSequence
        nextSequence = (nextSequence + 1) and ProtocolConstants.MAX_SEQUENCE_NUMBER
        return current
    }

    private fun buildWithValidCrc(frame: ByteArray): ByteArray {
        val crcOffset = frame.size - ProtocolConstants.CRC_SIZE_BYTES
        val crc = Crc16.compute(frame, offset = 0, length = crcOffset)
        frame[crcOffset] = (crc and 0xFF).toByte()
        frame[crcOffset + 1] = ((crc ushr 8) and 0xFF).toByte()
        return frame
    }

    private fun appendLog(
        direction: PacketLogDirection,
        rawHex: String,
        summary: String,
        statusCode: ProtocolStatusCode? = null
    ) {
        val entry = ProtocolLogEntry(
            id = ++logCounter,
            timestampMs = clockMs().coerceAtLeast(0L),
            direction = direction,
            rawHex = rawHex,
            summary = summary,
            statusCode = statusCode
        )
        _packetLog.update { current ->
            (listOf(entry) + current).take(maxLogSize)
        }
    }

    companion object {
        const val DEFAULT_MAX_LOG_SIZE: Int = 30
    }
}
