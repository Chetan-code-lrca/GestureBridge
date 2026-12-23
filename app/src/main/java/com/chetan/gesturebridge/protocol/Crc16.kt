package com.chetan.gesturebridge.protocol

/**
 * Pure Kotlin CRC-16/CCITT-FALSE implementation.
 *
 * Parameters:
 * - Polynomial: `0x1021`
 * - Initial value: `0xFFFF`
 * - Input reflected: `false`
 * - Output reflected: `false`
 * - Final XOR: `0x0000`
 * - Standard check value for ASCII `"123456789"`: `0x29B1`
 */
object Crc16 {
    private const val POLYNOMIAL: Int = 0x1021
    private const val INITIAL_VALUE: Int = 0xFFFF

    fun compute(
        bytes: ByteArray,
        offset: Int = 0,
        length: Int = bytes.size - offset
    ): Int {
        require(offset >= 0 && length >= 0 && offset + length <= bytes.size) {
            "Invalid CRC slice: offset=$offset length=$length size=${bytes.size}"
        }
        var crc = INITIAL_VALUE
        for (i in offset until offset + length) {
            val b = bytes[i].toInt() and 0xFF
            crc = crc xor (b shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor POLYNOMIAL) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return crc and 0xFFFF
    }
}
