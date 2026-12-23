package com.chetan.gesturebridge.protocol

/**
 * Outcome of validating an incoming 16-bit sequence number.
 */
enum class SequenceCheckResult {
    ACCEPTED,
    DUPLICATE,
    OUT_OF_ORDER
}

/**
 * Bounded 16-bit sequence validator with wraparound (`65535 -> 0`) and duplicate detection.
 *
 * Duplicate policy:
 * - Keyed on the 16-bit **sequence number alone** within a bounded sliding window
 *   (default [DEFAULT_WINDOW_SIZE] = 64 most recent accepted sequence numbers).
 * - Rejecting by sequence number alone prevents replays even if a payload or command byte
 *   is altered on a reused sequence number.
 * - Out-of-order packets older than the latest accepted sequence number (using signed
 *   16-bit modular distance in `[-32768, 32767]`) are rejected as [SequenceCheckResult.OUT_OF_ORDER]
 *   unless already in the seen window (in which case they return [SequenceCheckResult.DUPLICATE]).
 * - Call [reset] explicitly when starting a new transport session/reconnect so stale
 *   packets from a previous session are not mixed with the new stream.
 */
class SequenceManager(
    private val windowSize: Int = DEFAULT_WINDOW_SIZE
) {
    init {
        require(windowSize in 1..4096) { "windowSize must be in 1..4096, was $windowSize" }
    }

    private val lock = Any()
    private val seenOrder = ArrayDeque<Int>(windowSize)
    private val seenSet = HashSet<Int>(windowSize * 2)
    private var lastAcceptedSequence: Int? = null

    fun evaluate(sequenceNumber: Int): SequenceCheckResult {
        require(sequenceNumber in 0..ProtocolConstants.MAX_SEQUENCE_NUMBER) {
            "sequenceNumber must be in 0..${ProtocolConstants.MAX_SEQUENCE_NUMBER}, was $sequenceNumber"
        }

        synchronized(lock) {
            if (sequenceNumber in seenSet) {
                return SequenceCheckResult.DUPLICATE
            }

            val last = lastAcceptedSequence
            if (last != null) {
                val delta = signedSequenceDistance(sequenceNumber, last)
                if (delta <= 0) {
                    return SequenceCheckResult.OUT_OF_ORDER
                }
            }

            recordAccepted(sequenceNumber)
            return SequenceCheckResult.ACCEPTED
        }
    }

    fun reset() {
        synchronized(lock) {
            seenOrder.clear()
            seenSet.clear()
            lastAcceptedSequence = null
        }
    }

    fun currentTrackedCount(): Int = synchronized(lock) { seenSet.size }

    private fun recordAccepted(sequenceNumber: Int) {
        lastAcceptedSequence = sequenceNumber
        if (seenOrder.size >= windowSize) {
            val evicted = seenOrder.removeFirst()
            seenSet.remove(evicted)
        }
        seenOrder.addLast(sequenceNumber)
        seenSet.add(sequenceNumber)
    }

    companion object {
        const val DEFAULT_WINDOW_SIZE: Int = 64
        private const val MODULO: Int = 0x10000
        private const val HALF_MODULO: Int = 0x8000

        /**
         * Returns the signed modular distance `(candidate - reference)` mapped into `[-32768, 32767]`.
         * For example, `signedSequenceDistance(0, 65535) == 1`.
         */
        fun signedSequenceDistance(candidate: Int, reference: Int): Int {
            val raw = ((candidate - reference) % MODULO + MODULO) % MODULO
            return if (raw >= HALF_MODULO) raw - MODULO else raw
        }
    }
}
