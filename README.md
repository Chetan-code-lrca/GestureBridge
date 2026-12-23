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
- Minimal privacy-preserving XML configuration:
  - `android:canPerformGestures="true"`
  - `android:canRetrieveWindowContent="false"`
  - No accessibility event types subscribed.
- Tracks live connection state via `AccessibilityServiceStatus` and distinguishes:
  - **Not enabled** (`DISABLED`)
  - **Enabled, not connected** (`ENABLED_NOT_CONNECTED`) — does not report ready solely because Android settings says enabled
  - **Connected and ready** (`CONNECTED_READY`) — requires both enabled in settings and an active `onServiceConnected()` binding
  - **Status unavailable** (`UNAVAILABLE`) — shown when secure settings cannot be read
- Refreshes status automatically on `ON_RESUME` and reacts to live service connect/unbind/destroy callbacks.
- Wires **Configure accessibility** to `Settings.ACTION_ACCESSIBILITY_SETTINGS` with inline error handling if settings cannot be opened.

### Milestone 3 — Functional Android Navigation (current)
- Reusable navigation action layer under `com.chetan.gesturebridge.navigation`:
  - `NavigationAction` enum mapping to standard Android AccessibilityService global actions:
    - `BACK` → `GLOBAL_ACTION_BACK` (API 16+)
    - `HOME` → `GLOBAL_ACTION_HOME` (API 16+)
    - `RECENTS` → `GLOBAL_ACTION_RECENTS` (API 16+)
    - `SCREENSHOT` → `GLOBAL_ACTION_TAKE_SCREENSHOT` (API 28+)
  - `NavigationActionResult` sealed interface reporting `Accepted`, `Rejected`, `ServiceDisabled`, `ServiceNotConnected`, `ServiceUnavailable`, `ServiceDisconnected`, `Debounced`, and `Error`.
  - `GlobalActionExecutor` + `ConnectedExecutorHandle` abstractions decoupled from Android UI so future BLE command handlers can reuse the same dispatcher.
  - `NavigationActionDispatcher` verifies service readiness, prevents rapid double-execution (350 ms cooldown), guards against stale/disconnected handles, and wraps unexpected errors safely.
  - `AndroidNavigationActionController` ensures execution and result delivery occur on the main thread.
- Leak-free service bridge:
  - `GestureBridgeAccessibilityService` implements `GlobalActionExecutor` and registers a `WeakReference` paired with a monotonic connection token in `AccessibilityServiceStatus`.
  - No strong static references to any `AccessibilityService`, `Activity`, or `Context` are retained.
  - Stale service instances cannot clear or overwrite newer connections.
- Dashboard integration:
  - Navigation tiles are interactive only when `AccessibilityServiceState.CONNECTED_READY` and visually dimmed/disabled otherwise.
  - Inline feedback banner (polite accessibility live region) reports whether Android accepted or rejected each request.
  - Stale `Accepted` banners are cleared automatically if the service disconnects or is disabled.

## AccessibilityService Setup
1. Install and launch GestureBridge on Android 10+ (API 29+).
2. Tap **Configure accessibility** to open Android's Accessibility Settings.
3. Locate **GestureBridge** and toggle it **On**, then accept the system prompt.
   - On Android 13+, sideloaded APKs may first require enabling **Allow restricted settings** in **App Info**.
4. Return to GestureBridge and confirm both **Accessibility** and **Navigation controls** show `READY`.

When the service is disabled, unavailable, or enabled in Settings without a live binding, the navigation tiles remain disabled and no global actions are dispatched.

## Emulator Verification (`Pixel_8_API_34`, Android 14 / API 34)
- **Screenshot**: Created a new PNG in `/sdcard/Pictures/Screenshots/` and showed *"Screenshot request accepted by Android."*
- **Rapid double-tap debounce**: Double-tapping Screenshot produced only 1 new screenshot file instead of 2.
- **Recents**: Opened Android's Overview/Recents screen showing *"Recents request accepted by Android."*
- **Home**: Returned to `NexusLauncherActivity`; reopening GestureBridge worked normally.
- **Back**: Performed Back from root `MainActivity`, returning to launcher.
- **Disable / re-enable**: Disabling the service immediately disabled the tiles and cleared stale accepted feedback; re-enabling restored `READY` state and active tiles.
- **Logcat**: Zero `AndroidRuntime` crashes or exceptions.

> **Important:** Emulator verification is **not** a substitute for testing on physical hardware. Real-device behavior — especially on the **Vivo Y200** (Funtouch OS OEM restrictions, background service killing, restricted settings, and screenshot behavior) — has **not yet been tested**.

## Current Limitations
- **`Accepted` means request accepted, not guaranteed effect**: `performGlobalAction()` returning `true` confirms Android accepted the request, not that every OEM screen or protected window honors it.
- **No gesture recognition or gesture dispatch** yet (`Swipe left`, `Swipe right`, `Swipe up`, `Double tap` remain planned labels).
- **No BLE scanning, GATT protocol, ESP32-S3 firmware, or physical sensor/slider integration** yet.
- **No recent-app card dismissal, force-stop, cursor, or touchpad features.**
- **No window content access**: `canRetrieveWindowContent` remains `false`.

## Build, Test & Lint

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
