# GestureBridge

Android companion app for a future retractable Bluetooth gesture-sensor keyboard.

- **Package:** `com.chetan.gesturebridge`
- **Tech stack:** Kotlin, Jetpack Compose, Material 3
- **SDK:** `compileSdk 37`, `minSdk 29`, `targetSdk 36`

## Current Status

### Milestone 1 — Dashboard UI (complete)
- Dark charcoal utility dashboard with restrained blue/cyan accents.
- Header, device connection placeholder card, 2×2 navigation controls grid (`Back`, `Home`, `Recents`, `Screenshot`), accessibility status card, and planned gesture mappings card.
- Responsive scrollable layout verified at normal (`1080×2400 @ 420dpi`) and compact (`320×640 @ 160dpi`) phone resolutions.

### Milestone 2 — AccessibilityService foundation (complete)
- Declares `GestureBridgeAccessibilityService` in `AndroidManifest.xml` with `android.permission.BIND_ACCESSIBILITY_SERVICE` and metadata at `res/xml/accessibility_service_config.xml`.
- Minimal privacy-preserving XML configuration (`canPerformGestures="true"`, `canRetrieveWindowContent="false"`, no event types subscribed).
- Tracks live connection state via `AccessibilityServiceStatus` and distinguishes `DISABLED`, `ENABLED_NOT_CONNECTED`, `CONNECTED_READY`, and `UNAVAILABLE`.
- Wires **Configure accessibility** to `Settings.ACTION_ACCESSIBILITY_SETTINGS` with inline error handling.

### Milestone 3 — Functional Android Navigation (complete)
- Reusable navigation action layer under `com.chetan.gesturebridge.navigation` (`NavigationAction`, `NavigationActionResult`, `GlobalActionExecutor`, `NavigationActionDispatcher`, `AndroidNavigationActionController`).
- Maps to standard Android global actions (`BACK`, `HOME`, `RECENTS`, `SCREENSHOT`).
- Verified on `Pixel_8_API_34` (Android 14 / API 34) with zero `AndroidRuntime` crashes.

### Milestone 4 — Gesture Recognition Engine (current)
Hardware-independent recognition engine under `com.chetan.gesturebridge.gesture`:

- **Supported gestures & navigation mapping:**
  - `SWIPE_LEFT` → `NavigationAction.BACK`
  - `SWIPE_RIGHT` → `NavigationAction.RECENTS`
  - `SWIPE_UP` → `NavigationAction.HOME`
  - `DOUBLE_TAP` → `NavigationAction.SCREENSHOT`
- **Input abstractions (`GestureInput.kt`):**
  - `PositionInputEvent(timestampMs, x, y, contactState)` — normalized `[0f, 1f]` coordinates (`(0, 0)` top-left, `+X` right, `+Y` down; upward swipes decrease `y`). Validates finite range and non-negative timestamps.
  - `ElectrodeInputEvent(timestampMs, electrodeId, state)` — discrete activation/release events for electrode arrays that do **not** provide continuous X/Y tracking (e.g., MPR121-class sensors).
- **Configurable thresholds (`GestureRecognitionConfig.kt`):**
  - `minSwipeDistance` (`0.25f`) — minimum dominant-axis displacement
  - `maxSwipeDurationMs` (`600L`) — maximum swipe duration
  - `directionDominanceRatio` (`1.5f`) — primary vs orthogonal axis dominance
  - `noiseThreshold` (`0.02f`) — jitter filter for position moves
  - `maxTapDisplacement` (`0.08f`) — maximum movement allowed for a tap
  - `minTapDurationMs` (`10L`) / `maxTapDurationMs` (`280L`) — glitch and slow-press filtering
  - `doubleTapIntervalMs` (`350L`) — max gap from first tap release to second tap down
  - `debounceWindowMs` (`400L`) — cooldown between emitted gestures
- **Recognizers & bridge:**
  - `PositionGestureRecognizer` — stateful 2D recognizer with noise filtering, wandering-stroke rejection, out-of-order rejection, invalid-sequence handling, and debouncing.
  - `ElectrodeGestureRecognizer` + `ElectrodeLayout` — discrete sequence recognizer supporting overlapping and non-overlapping ordered pad swipes and single-pad `DOUBLE_TAP`. Exposes `supportedGestures()` / `unsupportedGestures()` and returns `GestureRecognitionResult.Unsupported` instead of guessing when a layout cannot distinguish a gesture.
  - `GestureToNavigationBridge` — routes `GestureRecognitionResult.Recognized` directly into the existing `NavigationActionDispatcher` with zero duplicated global-action code.
- **Development-only simulator:**
  - `GestureSimulator` lives in `app/src/debug/java/com/chetan/gesturebridge/gesture/GestureSimulator.kt` so it is available for debug builds and JVM unit tests, **excluded from release builds**, and not exposed in the production dashboard UI.

## Hardware Limitations
- Discrete capacitive controllers such as the **MPR121** do **not** natively provide continuous 2D X/Y coordinates; `ElectrodeGestureRecognizer` relies strictly on ordered electrode layouts and reports unsupported gestures explicitly.
- On ordered electrode arrays, fast swipes that skip an intermediate pad still count as monotonic direction, and accidental sequential touches on two distinct pads within `maxSwipeDurationMs` can resemble a swipe.
- `PositionGestureRecognizer` evaluates net start-to-end swipe displacement rather than full curved path length.
- Position-based recognition assumes normalized coordinates supplied by an external upstream source (not yet connected to real hardware).
- Emulator verification is **not** a substitute for testing on the physical **Vivo Y200** (Funtouch OS OEM restrictions, restricted settings, background killing, and screenshot behavior remain untested).

## Strict Exclusions / Not Yet Implemented
- No BLE scanning, GATT protocol, or ESP32-S3 firmware.
- No MPR121 hardware driver or calibration UI.
- No physical slider controls, recent-app dismissal, force-stop, cursor, or touchpad logic.
- No new Android permissions or extra dependencies.

## Build, Test & Lint

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Unit tests covering gesture recognition, electrode limitations, and bridge routing live in `app/src/test/java/com/chetan/gesturebridge/gesture/GestureEngineTest.kt`.
