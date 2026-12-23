# GestureBridge

Android companion app for a future retractable Bluetooth gesture-sensor keyboard.

- **Package:** `com.chetan.gesturebridge`
- **Tech stack:** Kotlin, Jetpack Compose, Material 3
- **SDK:** `compileSdk 37`, `minSdk 29`, `targetSdk 36`

## Current Status

### Milestone 1 — Dashboard UI (complete)
- Dark charcoal utility dashboard with restrained blue/cyan accents.
- Header, device connection placeholder card, 2×2 navigation controls preview (`Back`, `Home`, `Recents`, `Screenshot`), accessibility status card, and planned gesture mappings card.
- Responsive scrollable layout verified at normal (`1080×2400 @ 420dpi`) and compact (`320×640 @ 160dpi`) phone resolutions.

### Milestone 2 — AccessibilityService foundation (current)
- Adds `GestureBridgeAccessibilityService` declared in `AndroidManifest.xml` with `android.permission.BIND_ACCESSIBILITY_SERVICE` and metadata at `res/xml/accessibility_service_config.xml`.
- Minimal privacy-preserving XML configuration:
  - `android:canPerformGestures="true"`
  - `android:canRetrieveWindowContent="false"`
  - No accessibility event types subscribed.
- Tracks live connection state via `AccessibilityServiceStatus` using a `StateFlow<Boolean>` only — no static references to the service instance, `Context`, or UI components.
- Separately checks Android secure settings (`ACCESSIBILITY_ENABLED` and `ENABLED_ACCESSIBILITY_SERVICES`) and distinguishes:
  - **Not enabled** (`DISABLED`)
  - **Enabled, not connected** (`ENABLED_NOT_CONNECTED`) — does not report ready merely because settings says enabled
  - **Connected and ready** (`CONNECTED_READY`) — requires both enabled in settings and an active `onServiceConnected()` binding
  - **Status unavailable** (`UNAVAILABLE`) — shown when secure settings cannot be read
- Refreshes status automatically on `ON_RESUME` and reacts to live service connect/unbind/destroy callbacks.
- Wires the **Configure accessibility** button to `Settings.ACTION_ACCESSIBILITY_SETTINGS` and shows an inline error message if settings cannot be opened on the device.

## Current Limitations
- **Navigation buttons (`Back`, `Home`, `Recents`, `Screenshot`) are UI previews only** — global actions are not implemented yet (planned for Milestone 3).
- **No gesture dispatch or recognition** is implemented yet.
- **No BLE scanning, pairing, or ESP32-S3 hardware integration** is implemented yet.
- **No window content access** — `canRetrieveWindowContent` is explicitly `false`.
- **Android restricted settings:** On Android 13+, sideloaded APKs may require allowing restricted settings in App Info before the accessibility toggle can be enabled.
- **Process/service lifecycle:** If the system kills or disconnects the service while it remains enabled in Settings, the dashboard accurately reports **Enabled, not connected** until Android binds the service again.

## Build & Test

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

## Manual Verification Steps (AccessibilityService)
1. Install and launch the debug build on an Android device or emulator.
2. Confirm the Accessibility card shows **Accessibility service not enabled** (badge: `OFF`).
3. Tap **Configure accessibility** and verify Android's Accessibility Settings screen opens.
4. Enable **GestureBridge** in Accessibility Settings and return to the app.
5. Verify the dashboard refreshes on resume and shows **Accessibility service connected** (badge: `READY`).
6. Disable **GestureBridge** in Accessibility Settings and return to the app.
7. Verify the dashboard returns to **Accessibility service not enabled** (badge: `OFF`).
8. Confirm the `Back`, `Home`, `Recents`, and `Screenshot` tiles remain non-operational placeholders.
