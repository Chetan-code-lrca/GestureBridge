package com.chetan.gesturebridge.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ProtocolCodecTest {

    @Test
    fun crc16_matchesStandardCcittFalseCheckVector() {
        val vector = "123456789".toByteArray(Charsets.US_ASCII)
        assertEquals(0x29B1, Crc16.compute(vector))
    }

    @Test
    fun encodeDecode_allCommandsRoundTripWithZeroPayload() {
        ProtocolCommand.entries.forEachIndexed { idx, command ->
            val packet = ProtocolPacket.command(sequenceNumber = idx, command = command)
            val encoded1 = ProtocolCodec.encode(packet)
            val encoded2 = ProtocolCodec.encode(packet)

            // Deterministic encoding
            assertArrayEquals(encoded1, encoded2)
            assertEquals(ProtocolConstants.MIN_PACKET_SIZE_BYTES, encoded1.size)

            val decoded = ProtocolCodec.decode(encoded1)
            assertTrue("Expected success for $command, got $decoded", decoded is DecodeResult.Success)
            assertEquals(packet, (decoded as DecodeResult.Success).packet)
        }
    }

    @Test
    fun encodeDecode_ackNackAndHeartbeatRoundTrip() {
        ProtocolStatusCode.entries.forEach { status ->
            val ack = ProtocolPacket.ack(sequenceNumber = 42, command = ProtocolCommand.HOME, status = status)
            val decodedAck = ProtocolCodec.decode(ProtocolCodec.encode(ack))
            assertTrue(decodedAck is DecodeResult.Success)
            assertEquals(ack, (decodedAck as DecodeResult.Success).packet)
            assertEquals(status, decodedAck.packet.statusCode)

            val nack = ProtocolPacket.nack(sequenceNumber = 43, command = ProtocolCommand.BACK, errorCode = status)
            val decodedNack = ProtocolCodec.decode(ProtocolCodec.encode(nack))
            assertTrue(decodedNack is DecodeResult.Success)
            assertEquals(nack, (decodedNack as DecodeResult.Success).packet)
            assertEquals(status, decodedNack.packet.statusCode)
        }

        val heartbeat = ProtocolPacket.heartbeat(sequenceNumber = 99)
        val decodedHb = ProtocolCodec.decode(ProtocolCodec.encode(heartbeat))
        assertTrue(decodedHb is DecodeResult.Success)
        assertEquals(heartbeat, (decodedHb as DecodeResult.Success).packet)
    }

    @Test
    fun encodeDecode_supportsMaxPayloadAndRejectsOversized() {
        val maxPayload = ByteArray(ProtocolConstants.MAX_PAYLOAD_SIZE_BYTES) { it.toByte() }
        val packet = ProtocolPacket.command(sequenceNumber = 1234, command = ProtocolCommand.PING, payload = maxPayload)
        val encoded = ProtocolCodec.encode(packet)
        assertEquals(ProtocolConstants.MAX_PACKET_SIZE_BYTES, encoded.size)

        val decoded = ProtocolCodec.decode(encoded)
        assertTrue(decoded is DecodeResult.Success)
        assertArrayEquals(maxPayload, (decoded as DecodeResult.Success).packet.payload)

        // Oversized wire frame rejected cleanly without throwing.
        val oversized = ByteArray(ProtocolConstants.MAX_PACKET_SIZE_BYTES + 1)
        val failure = ProtocolCodec.decode(oversized)
        assertTrue(failure is DecodeResult.Failure)
        assertEquals(ProtocolStatusCode.INVALID_PACKET, (failure as DecodeResult.Failure).errorCode)
    }

    @Test
    fun encodeDecode_sequenceNumberBoundariesLittleEndian() {
        val boundaries = listOf(0, 1, 255, 256, 32767, 32768, 65534, 65535)
        boundaries.forEach { seq ->
            val packet = ProtocolPacket.command(sequenceNumber = seq, command = ProtocolCommand.RECENTS)
            val bytes = ProtocolCodec.encode(packet)
            // Verify explicit little-endian wire layout.
            assertEquals(seq and 0xFF, bytes[2].toInt() and 0xFF)
            assertEquals((seq ushr 8) and 0xFF, bytes[3].toInt() and 0xFF)

            val decoded = ProtocolCodec.decode(bytes)
            assertTrue(decoded is DecodeResult.Success)
            assertEquals(seq, (decoded as DecodeResult.Success).packet.sequenceNumber)
        }
    }

    @Test
    fun decode_rejectsTruncatedPacketsAndTrailingBytes() {
        for (len in 0 until ProtocolConstants.MIN_PACKET_SIZE_BYTES) {
            val res = ProtocolCodec.decode(ByteArray(len))
            assertTrue("Length $len should fail", res is DecodeResult.Failure)
            assertEquals(ProtocolStatusCode.INVALID_PACKET, (res as DecodeResult.Failure).errorCode)
        }

        val valid = ProtocolCodec.encode(ProtocolPacket.command(1, ProtocolCommand.BACK))
        val withTrailing = valid + byteArrayOf(0x00)
        val trailingRes = ProtocolCodec.decode(withTrailing)
        assertTrue(trailingRes is DecodeResult.Failure)
        assertEquals(ProtocolStatusCode.INVALID_PACKET, (trailingRes as DecodeResult.Failure).errorCode)

        val declaredTooLong = valid.copyOf().also { it[5] = 4 }
        val shortPayloadRes = ProtocolCodec.decode(declaredTooLong)
        assertTrue(shortPayloadRes is DecodeResult.Failure)
        assertEquals(ProtocolStatusCode.INVALID_PACKET, (shortPayloadRes as DecodeResult.Failure).errorCode)

        val declaredOverMax = valid.copyOf().also { it[5] = (ProtocolConstants.MAX_PAYLOAD_SIZE_BYTES + 1).toByte() }
        val overMaxRes = ProtocolCodec.decode(declaredOverMax)
        assertTrue(overMaxRes is DecodeResult.Failure)
        assertEquals(ProtocolStatusCode.INVALID_PACKET, (overMaxRes as DecodeResult.Failure).errorCode)
    }

    @Test
    fun decode_rejectsBadCrcUnsupportedVersionUnknownTypeAndUnknownCommand() {
        val base = ProtocolCodec.encode(ProtocolPacket.command(7, ProtocolCommand.HOME))

        // Invalid CRC
        val badCrc = base.copyOf().also { it[it.lastIndex] = (it[it.lastIndex].toInt() xor 0x01).toByte() }
        assertEquals(ProtocolStatusCode.INVALID_PACKET, (ProtocolCodec.decode(badCrc) as DecodeResult.Failure).errorCode)

        // Unsupported version
        val badVer = base.copyOf().also { it[0] = 0x02 }
        assertEquals(ProtocolStatusCode.UNSUPPORTED_VERSION, (ProtocolCodec.decode(badVer) as DecodeResult.Failure).errorCode)

        // Unknown message type (with valid CRC so message type check is exercised directly)
        val badType = withValidCrc(base.copyOf().also { it[1] = 0x44 })
        assertEquals(ProtocolStatusCode.INVALID_PACKET, (ProtocolCodec.decode(badType) as DecodeResult.Failure).errorCode)

        // Unknown command (with valid CRC so command check is exercised directly)
        val badCmd = withValidCrc(base.copyOf().also { it[4] = 0x7F })
        assertEquals(ProtocolStatusCode.UNKNOWN_COMMAND, (ProtocolCodec.decode(badCmd) as DecodeResult.Failure).errorCode)
    }

    @Test
    fun decode_rejectsMalformedAckPayload() {
        // ACK with 0-byte payload
        val rawEmptyAck = byteArrayOf(0x01, 0x80.toByte(), 0x01, 0x00, 0x01, 0x00, 0x00, 0x00)
        withValidCrc(rawEmptyAck)
        assertEquals(
            ProtocolStatusCode.INVALID_PACKET,
            (ProtocolCodec.decode(rawEmptyAck) as DecodeResult.Failure).errorCode
        )

        // ACK with unknown status byte 0xEE
        val rawBadStatus = byteArrayOf(0x01, 0x80.toByte(), 0x01, 0x00, 0x01, 0x01, 0xEE.toByte(), 0x00, 0x00)
        withValidCrc(rawBadStatus)
        assertEquals(
            ProtocolStatusCode.INVALID_PACKET,
            (ProtocolCodec.decode(rawBadStatus) as DecodeResult.Failure).errorCode
        )
    }

    @Test
    fun decode_neverThrowsOnRandomMalformedBytes() {
        val random = Random(seed = 20261223)
        repeat(500) {
            val size = random.nextInt(0, 128)
            val noise = random.nextBytes(size)
            val result = ProtocolCodec.decode(noise)
            assertTrue(result is DecodeResult.Failure || result is DecodeResult.Success)
        }
    }

    private fun withValidCrc(frame: ByteArray): ByteArray {
        val crcOffset = frame.size - ProtocolConstants.CRC_SIZE_BYTES
        val crc = Crc16.compute(frame, offset = 0, length = crcOffset)
        frame[crcOffset] = (crc and 0xFF).toByte()
        frame[crcOffset + 1] = ((crc ushr 8) and 0xFF).toByte()
        return frame
    }
}
