package com.chetan.gesturebridge.protocol

import com.chetan.gesturebridge.accessibility.AccessibilityServiceState
import com.chetan.gesturebridge.navigation.ConnectedExecutorHandle
import com.chetan.gesturebridge.navigation.NavigationAction
import com.chetan.gesturebridge.navigation.NavigationActionCommandAdapter
import com.chetan.gesturebridge.navigation.NavigationActionDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolCommandProcessorAndTransportTest {

    @Test
    fun sequenceManager_handlesWraparoundDuplicatesOutOfOrderAndWindowBound() {
        val manager = SequenceManager(windowSize = 4)

        assertEquals(SequenceCheckResult.ACCEPTED, manager.evaluate(65534))
        assertEquals(SequenceCheckResult.ACCEPTED, manager.evaluate(65535))
        assertEquals(SequenceCheckResult.ACCEPTED, manager.evaluate(0))
        assertEquals(SequenceCheckResult.ACCEPTED, manager.evaluate(1))

        // Duplicate within window
        assertEquals(SequenceCheckResult.DUPLICATE, manager.evaluate(0))
        assertEquals(SequenceCheckResult.DUPLICATE, manager.evaluate(65535))

        // Bounded window holds 4 entries; adding 2 evicts 65534
        assertEquals(SequenceCheckResult.ACCEPTED, manager.evaluate(2))
        assertEquals(4, manager.currentTrackedCount())
        assertEquals(SequenceCheckResult.OUT_OF_ORDER, manager.evaluate(65533))
        assertEquals(SequenceCheckResult.OUT_OF_ORDER, manager.evaluate(65534))

        // Explicit session reset allows sequence restart from 0
        manager.reset()
        assertEquals(0, manager.currentTrackedCount())
        assertEquals(SequenceCheckResult.ACCEPTED, manager.evaluate(0))
    }

    @Test
    fun processor_pingAndHeartbeatAckWithoutInvokingActionHandler() {
        var actionCalls = 0
        val processor = ProtocolCommandProcessor {
            actionCalls++
            CommandExecutionOutcome.ACCEPTED
        }

        val pingResp = processor.processBytes(ProtocolCodec.encode(ProtocolPacket.command(1, ProtocolCommand.PING)))
        assertEquals(ProtocolMessageType.ACK, pingResp.messageType)
        assertEquals(ProtocolStatusCode.OK, pingResp.statusCode)
        assertEquals(1, pingResp.sequenceNumber)

        val hbResp = processor.processBytes(ProtocolCodec.encode(ProtocolPacket.heartbeat(2)))
        assertEquals(ProtocolMessageType.ACK, hbResp.messageType)
        assertEquals(ProtocolStatusCode.OK, hbResp.statusCode)
        assertEquals(0, actionCalls)
    }

    @Test
    fun processor_duplicateAndMalformedPacketsNeverExecuteNavigationTwice() {
        val executed = mutableListOf<NavigationAction>()
        var now = 0L
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { AccessibilityServiceState.CONNECTED_READY },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 1L,
                    executor = { action ->
                        executed += action
                        true
                    },
                    activeCheck = { true }
                )
            },
            clockMillis = { now }
        )
        val processor = ProtocolCommandProcessor(
            actionHandler = NavigationActionCommandAdapter(dispatcher)
        )

        val frame = ProtocolCodec.encode(ProtocolPacket.command(10, ProtocolCommand.BACK))
        val first = processor.processBytes(frame)
        assertEquals(ProtocolMessageType.ACK, first.messageType)
        assertEquals(ProtocolStatusCode.OK, first.statusCode)

        // Exact replay
        now = 1000L
        val dup = processor.processBytes(frame)
        assertEquals(ProtocolMessageType.NACK, dup.messageType)
        assertEquals(ProtocolStatusCode.DUPLICATE_SEQUENCE, dup.statusCode)

        // Altered command reusing same sequence number must also be rejected!
        val alteredDup = ProtocolCodec.encode(ProtocolPacket.command(10, ProtocolCommand.HOME))
        val dup2 = processor.processBytes(alteredDup)
        assertEquals(ProtocolMessageType.NACK, dup2.messageType)
        assertEquals(ProtocolStatusCode.DUPLICATE_SEQUENCE, dup2.statusCode)

        // Malformed packet never calls dispatcher
        val malformed = processor.processBytes(byteArrayOf(0x01, 0x02, 0x03))
        assertEquals(ProtocolMessageType.NACK, malformed.messageType)
        assertEquals(ProtocolStatusCode.INVALID_PACKET, malformed.statusCode)

        assertEquals(listOf(NavigationAction.BACK), executed)
    }

    @Test
    fun processor_mapsUnavailableRejectedAndInternalErrorCorrectly() {
        var serviceState = AccessibilityServiceState.DISABLED
        var acceptAction = false
        var shouldThrow = false
        var now = 0L
        val dispatcher = NavigationActionDispatcher(
            serviceStateProvider = { serviceState },
            executorHandleProvider = {
                ConnectedExecutorHandle(
                    token = 1L,
                    executor = {
                        if (shouldThrow) throw IllegalStateException("boom")
                        acceptAction
                    },
                    activeCheck = { true }
                )
            },
            clockMillis = { now }
        )
        val processor = ProtocolCommandProcessor(
            actionHandler = NavigationActionCommandAdapter(dispatcher)
        )

        // Accessibility disabled
        val disabled = processor.processBytes(ProtocolCodec.encode(ProtocolPacket.command(1, ProtocolCommand.HOME)))
        assertEquals(ProtocolMessageType.NACK, disabled.messageType)
        assertEquals(ProtocolStatusCode.ACCESSIBILITY_UNAVAILABLE, disabled.statusCode)

        // Action rejected
        serviceState = AccessibilityServiceState.CONNECTED_READY
        now = 500L
        val rejected = processor.processBytes(ProtocolCodec.encode(ProtocolPacket.command(2, ProtocolCommand.SCREENSHOT)))
        assertEquals(ProtocolMessageType.NACK, rejected.messageType)
        assertEquals(ProtocolStatusCode.ACTION_REJECTED, rejected.statusCode)

        // Unexpected error
        shouldThrow = true
        now = 1000L
        val err = processor.processBytes(ProtocolCodec.encode(ProtocolPacket.command(3, ProtocolCommand.RECENTS)))
        assertEquals(ProtocolMessageType.NACK, err.messageType)
        assertEquals(ProtocolStatusCode.INTERNAL_ERROR, err.statusCode)
    }

    @Test
    fun virtualTransport_handlesCommandsDuplicatesFaultsDelayDisconnectAndLogBound() {
        val scheduled = mutableListOf<Pair<Long, () -> Unit>>()
        var processedCommands = 0
        lateinit var transport: VirtualEsp32Transport
        val processor = ProtocolCommandProcessor { cmd ->
            if (cmd != ProtocolCommand.PING) processedCommands++
            CommandExecutionOutcome.ACCEPTED
        }
        transport = VirtualEsp32Transport(
            scheduler = { delayMs, block ->
                if (delayMs > 0L) scheduled += (delayMs to block) else block()
            },
            onSessionReset = { processor.resetSession() },
            maxLogSize = 6
        )
        transport.setIncomingBytesListener { raw ->
            val resp = processor.processBytes(raw)
            transport.sendResponse(ProtocolCodec.encode(resp))
        }

        // Valid command + duplicate
        assertTrue(transport.sendCommand(ProtocolCommand.BACK))
        assertTrue(transport.sendDuplicate())
        assertEquals(1, processedCommands)

        // Faults never execute commands
        MalformedPacketType.entries.forEach { fault ->
            assertTrue(transport.sendMalformed(fault))
        }
        assertEquals(1, processedCommands)

        // Delayed packet executes only when scheduler runs it
        transport.setSimulatedDelayMs(150L)
        assertTrue(transport.sendCommand(ProtocolCommand.HOME))
        assertEquals(1, scheduled.size)
        assertEquals(150L, scheduled.first().first)
        assertEquals(1, processedCommands)
        scheduled.removeAt(0).second()
        assertEquals(2, processedCommands)

        // Delayed packet dropped if disconnected before delivery
        assertTrue(transport.sendCommand(ProtocolCommand.RECENTS))
        assertEquals(1, scheduled.size)
        transport.disconnect()
        assertFalse(transport.sendCommand(ProtocolCommand.BACK))
        scheduled.removeAt(0).second()
        assertEquals(2, processedCommands)

        // Log remains bounded
        assertTrue(transport.packetLog.value.size <= 6)

        // Reconnect resets session and allows fresh command delivery
        transport.setSimulatedDelayMs(0L)
        transport.connect()
        assertTrue(transport.sendCommand(ProtocolCommand.SCREENSHOT))
        assertEquals(3, processedCommands)
    }

    @Test
    fun virtualTransport_wrapsSequenceFrom65535To0() {
        val processor = ProtocolCommandProcessor { CommandExecutionOutcome.ACCEPTED }
        val transport = VirtualEsp32Transport(onSessionReset = { processor.resetSession() })
        transport.setIncomingBytesListener { raw ->
            transport.sendResponse(ProtocolCodec.encode(processor.processBytes(raw)))
        }
        transport.setNextSequenceForTesting(65535)

        assertTrue(transport.sendCommand(ProtocolCommand.BACK))
        assertEquals(0, transport.currentNextSequence())
        assertTrue(transport.sendCommand(ProtocolCommand.HOME))
        assertEquals(1, transport.currentNextSequence())

        val statuses = transport.packetLog.value
            .filter { it.direction == PacketLogDirection.RX_RESPONSE }
            .map { it.statusCode }
        assertEquals(listOf(ProtocolStatusCode.OK, ProtocolStatusCode.OK), statuses)
    }
}
