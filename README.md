# GestureBridge

Android companion app for a future retractable Bluetooth gesture-sensor keyboard.

- **Package:** `com.chetan.gesturebridge`
- **Tech stack:** Kotlin, Jetpack Compose, Material 3
- **SDK:** `compileSdk 37`, `minSdk 29`, `targetSdk 36`

## Current Status

- **Milestone 1 — Dashboard UI** (complete): Dark charcoal utility UI verified on `1080×2400 @ 420dpi` and `320×640 @ 160dpi`.
- **Milestone 2 — AccessibilityService foundation** (complete): `GestureBridgeAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`, `canPerformGestures="true"`, `canRetrieveWindowContent="false"`), leak-free state tracking (`DISABLED`, `ENABLED_NOT_CONNECTED`, `CONNECTED_READY`, `UNAVAILABLE`).
- **Milestone 3 — Functional Android Navigation** (complete): Reusable `navigation/` layer (`BACK`, `HOME`, `RECENTS`, `SCREENSHOT`) verified on `Pixel_8_API_34`.
- **Milestone 4 — Gesture Recognition Engine** (complete): Hardware-independent `PositionGestureRecognizer` and `ElectrodeGestureRecognizer` + `GestureToNavigationBridge`.
- **Milestone 5 — Virtual Sensor Studio** (complete, **debug builds only**): Interactive touch canvas, configurable electrode panel, Simulation (safe default) vs Live mode (explicit confirmation), metrics, bounded event history.
- **Milestone 6 — BLE Protocol v1 & Virtual ESP32 Simulator** (current): Pure-Kotlin binary protocol (`com.chetan.gesturebridge.protocol`) + debug-only `VirtualEsp32Transport` integrated into Virtual Sensor Studio. **No real BLE scanning, GATT services, or Bluetooth permissions yet.**

---

## Binary Protocol Specification (v1)

### Packet Layout (little-endian multi-byte fields)

| Offset | Field | Size | Notes |
|---:|---|---:|---|
| 0 | Protocol version | 1 byte | Fixed `0x01` (any breaking change MUST increment version) |
| 1 | Message type | 1 byte | See table below |
| 2–3 | Sequence number | 2 bytes | Unsigned 16-bit (`0..65535`), little-endian |
| 4 | Command | 1 byte | See table below |
| 5 | Payload length `N` | 1 byte | `0..64` bytes (`ACK`/`NACK` MUST be exactly `1` byte) |
| 6 .. 6+N-1 | Payload | `N` bytes | Variable; for `ACK`/`NACK`, byte 0 is `ProtocolStatusCode` |
| 6+N .. 7+N | CRC-16 | 2 bytes | CRC-16/CCITT-FALSE over bytes `0..(5+N)`, little-endian |

- **Min frame size:** `8` bytes (`6`-byte header + `0`-byte payload + `2`-byte CRC)
- **Max payload size:** `64` bytes (BLE ATT-friendly)
- **Max frame size:** `72` bytes

### CRC-16 Parameters (`Crc16.kt`)
- Algorithm: **CRC-16/CCITT-FALSE**
- Polynomial: `0x1021`
- Initial value: `0xFFFF`
- Input reflected: `false` | Output reflected: `false` | Final XOR: `0x0000`
- Standard check vector: ASCII `"123456789"` → `0x29B1`

### Message Types
| Name | Value | Notes |
|---|---:|---|
| `COMMAND` | `0x01` | Device → Android command request |
| `HEARTBEAT` | `0x02` | Keepalive (returns `ACK(OK)`, no navigation executed) |
| `ACK` | `0x80` | Android → Device success response (1-byte status payload) |
| `NACK` | `0x81` | Android → Device error response (1-byte error payload) |

### Commands
| Name | Value | Maps to |
|---|---:|---|
| `BACK` | `0x01` | `NavigationAction.BACK` |
| `HOME` | `0x02` | `NavigationAction.HOME` |
| `RECENTS` | `0x03` | `NavigationAction.RECENTS` |
| `SCREENSHOT` | `0x04` | `NavigationAction.SCREENSHOT` |
| `PING` | `0x05` | No navigation; returns `ACK(OK)` |

### Status / Error Codes (`ProtocolStatusCode`)
| Name | Value | Meaning |
|---|---:|---|
| `OK` | `0x00` | Accepted (`ACK`) |
| `INVALID_PACKET` | `0x01` | Truncated, oversized, bad CRC, trailing bytes, unknown type, or invalid ACK/NACK payload |
| `UNSUPPORTED_VERSION` | `0x02` | Protocol version ≠ `0x01` |
| `UNKNOWN_COMMAND` | `0x03` | Command byte not recognized |
| `DUPLICATE_SEQUENCE` | `0x04` | Sequence number already seen in active sliding window |
| `ACCESSIBILITY_UNAVAILABLE` | `0x05` | AccessibilityService disabled, not connected, unavailable, or disconnected |
| `ACTION_REJECTED` | `0x06` | `performGlobalAction()` returned `false` or debounced |
| `INTERNAL_ERROR` | `0x07` | Unexpected execution error |
| `OUT_OF_ORDER_SEQUENCE` | `0x08` | Sequence number behind the latest accepted value (and not in seen window) |

### Verified Example Frames
```text
CMD BACK   seq=1      : 01 01 01 00 01 00 64 A4
ACK BACK   seq=1 OK   : 01 80 01 00 01 01 00 DF 33
NACK BACK  seq=1 DUP  : 01 81 01 00 01 01 04 FB 36
CMD PING   seq=0xFFFF : 01 01 FF FF 05 00 D4 9A
```

### Sequence & Duplicate Protection (`SequenceManager.kt`)
- Uses unsigned 16-bit sequence numbers with signed modular wraparound (`65535 → 0` has distance `+1`).
- **Duplicate detection key:** 16-bit **sequence number alone** inside a bounded sliding window (default `64` entries). Rejecting by sequence alone blocks replays even if a command/payload byte is altered on a reused sequence number.
- Out-of-order packets older than the latest accepted sequence (outside the seen window) return `OUT_OF_ORDER_SEQUENCE`.
- `reset()` clears the window explicitly on transport disconnect/reconnect so stale commands are not mixed across sessions.

---

## Virtual Sensor Studio & Virtual ESP32 Simulator (Debug Only)
All simulator code lives under `app/src/debug/` and is **excluded from release builds**.
1. Build and install debug: `./gradlew :app:installDebug`
2. Open **Virtual Sensor Studio** from the bottom of the dashboard.
3. Keep mode on **Simulation** (safe default; never executes Android navigation), or switch to **Live** (requires explicit confirmation dialog).
4. In the **Virtual ESP32 transport** card you can:
   - Connect / Disconnect (resets session sequence state).
   - Toggle **Route recognized gestures via Virtual ESP32** so touch/electrode gestures encode to Protocol v1 bytes and pass through `ProtocolCodec.decode()` → `ProtocolCommandProcessor`.
   - Toggle simulated delivery delay (`0 ms` / `150 ms`).
   - Send valid command packets (`BACK`, `HOME`, `RECENTS`, `SCREENSHOT`, `PING`), `Heartbeat`, `Duplicate`, or fault injections (`Bad CRC`, `Truncated`, `Bad Ver`, `Unknown Cmd`, `Extra Bytes`).
   - Inspect raw TX/RX hex frames and decoded summaries in the bounded log (max 30 entries).

## ESP32-S3 Firmware Compatibility Notes
- Match the exact little-endian layout above and CRC-16/CCITT-FALSE (`0x1021`, init `0xFFFF`, check `"123456789" -> 0x29B1`).
- Increment sequence numbers monotonically (`0..65535` wrapping to `0`).
- Default BLE ATT MTU is `23` bytes, leaving `20` bytes for characteristic value data (3-byte ATT header). Zero-payload commands (`8` bytes) and `ACK`/`NACK` (`9` bytes) fit easily; a max `72`-byte frame (`64`-byte payload) requires negotiating ATT MTU ≥ `75` bytes if sent in a single notification.
- On disconnect/reconnect, restart cleanly; Android resets its `SequenceManager` session window on transport disconnect/connect.

## Limitations
- **No actual BLE scanning, GATT services, Bluetooth permissions, ESP32 firmware, or MPR121 drivers** are implemented yet.
- **Simulation metrics are NOT physical sensor accuracy** (synthetic/on-screen drags do not capture real capacitive noise, drift, enclosure geometry, or BLE RF latency).
- Physical-device testing on the **Vivo Y200** remains pending.

## Build, Test & Lint

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```
