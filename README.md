# GestureBridge

Android companion app for a future retractable Bluetooth gesture-sensor keyboard.

- **Package:** `com.chetan.gesturebridge`
- **Tech stack:** Kotlin, Jetpack Compose, Material 3
- **SDK:** `compileSdk 37`, `minSdk 29`, `targetSdk 36`

## Current Status

### Milestone 1 — Dashboard UI (complete)
- Dark charcoal utility dashboard with restrained blue/cyan accents.
- Responsive scrollable layout verified at normal (`1080×2400 @ 420dpi`) and compact (`320×640 @ 160dpi`) phone resolutions.

### Milestone 2 — AccessibilityService foundation (complete)
- Declares `GestureBridgeAccessibilityService` with `android.permission.BIND_ACCESSIBILITY_SERVICE`, `canPerformGestures="true"`, and `canRetrieveWindowContent="false"`.
- Tracks live binding state via `AccessibilityServiceStatus` and distinguishes `DISABLED`, `ENABLED_NOT_CONNECTED`, `CONNECTED_READY`, and `UNAVAILABLE`.

### Milestone 3 — Functional Android Navigation (complete)
- Reusable navigation action layer under `com.chetan.gesturebridge.navigation` (`NavigationAction`, `NavigationActionResult`, `GlobalActionExecutor`, `NavigationActionDispatcher`, `AndroidNavigationActionController`).
- Verified on `Pixel_8_API_34` (Android 14 / API 34) with zero `AndroidRuntime` crashes.

### Milestone 4 — Gesture Recognition Engine (complete)
- Hardware-independent engine under `com.chetan.gesturebridge.gesture` supporting `SWIPE_LEFT` → `BACK`, `SWIPE_RIGHT` → `RECENTS`, `SWIPE_UP` → `HOME`, and `DOUBLE_TAP` → `SCREENSHOT`.
- Supports both normalized 2D `PositionInputEvent` streams and discrete `ElectrodeInputEvent` sequences with `GestureRecognitionConfig` thresholds and `GestureToNavigationBridge`.

### Milestone 5 — Virtual Sensor Studio (current, debug builds only)
Because physical ESP32/MPR121 hardware is not yet available, GestureBridge includes a **debug-only Virtual Sensor Studio** (`app/src/debug/`) for testing the entire recognition pipeline without hardware.

- **Strict debug/release separation:**
  - `MainActivity` delegates to `GestureBridgeAppHost()`.
  - `app/src/debug/` provides the studio entry card, `VirtualSensorStudioScreen`, `VirtualSensorStudioController`, `StudioModels`, `GestureSimulator`, and studio strings.
  - `app/src/release/` renders only `GestureBridgeDashboard()` — **zero studio classes, UI, or strings are compiled into release builds.**
- **Features:**
  - **Virtual touch surface:** interactive drag canvas normalizing coordinates to `[0f, 1f]`, emitting monotonic `DOWN` / `MOVE` / `UP` / `CANCEL` events into `PositionGestureRecognizer`, live X/Y & contact readout, stroke trail preview, and one-tap synthetic sequence chips powered by `GestureSimulator`.
  - **Virtual electrode panel:** interactive press/release pads with preset layouts (`3H + 2V`, `3H only`, `2V only`, `1 Pad`, `Empty`) feeding `ElectrodeGestureRecognizer` and explicitly displaying **supported** vs **unsupported** gestures.
  - **Latest result & bounded event history:** displays recognized gesture, mapped `NavigationAction`, monotonic timestamp, rejection/unsupported reason, live dispatch result, and a Clear/Reset button (history capped at 40 entries).
  - **Simulation metrics:** tracks input events, recognized, rejected, unsupported, recognition rate (among evaluated outcomes), and average processing time (µs).

#### Simulation Mode vs Live Mode
- **Simulation mode (safe default):** recognizes gestures and displays the mapped navigation action without ever executing Android navigation.
- **Live mode (requires explicit confirmation dialog):** routes recognized gestures through the existing `GestureToNavigationBridge` and `NavigationActionDispatcher`. Actions execute only when `AccessibilityService` is connected and ready; otherwise `ServiceDisabled`, `ServiceNotConnected`, `ServiceUnavailable`, or `Rejected` results are reported inline.

## How to Run Simulations
1. Build and install the **debug** variant (`./gradlew :app:installDebug`).
2. Scroll to the bottom of the dashboard and tap **Open studio** on the **Virtual Sensor Studio (`DEBUG`)** card.
3. Leave mode on **Simulation** to test safely, or switch to **Live** (and confirm the dialog) after enabling GestureBridge in Accessibility Settings.

## Limitations & Accuracy Note
- **Simulation metrics are NOT physical sensor accuracy:** Synthetic sequences and phone-screen touch drags do not capture real capacitive coupling, humidity drift, baseline noise, false triggers, enclosure geometry, or latency of physical electrodes / BLE links.
- **No BLE, ESP32 firmware, MPR121 drivers, or physical hardware integration** are implemented yet.
- Physical-device testing on the **Vivo Y200** (Funtouch OS OEM restrictions, restricted settings, background killing, screenshot behavior) remains pending.

## Build, Test & Lint

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease
```
