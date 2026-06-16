# AimAssistOverlay

An educational Android overlay tool for pool games. Draws a geometric aim guide on top of any app using standard ghost-ball physics. No memory reading, no code injection — just a transparent overlay you position manually.

## How it works

1. Launch the app and grant **"Draw over other apps"** permission.
2. Tap **Start Overlay** — a foreground service starts.
3. Switch to your pool game.
4. Drag the three anchor circles to set:
   - **CB** — Cue Ball position
   - **OB** — Object Ball position
   - **P** — Target Pocket
5. The overlay draws the aim trajectory line.
6. Use the floating control bubble to **lock** (pass-through touches to the game) or **unlock** (drag anchors) the overlay.

## Architecture

- **Jetpack Compose** — Main activity UI
- **Foreground Service** (`AimOverlayService`) — Keeps the overlay alive
- **Two-window overlay pattern**:
  - Full-screen transparent view for aim lines and anchors
  - Small draggable control bubble for lock/unlock/close
- **Ghost-ball physics** — Calculates aim angle from cue ball → object ball → pocket

## Tech stack

- Kotlin 1.9.22
- Android Gradle Plugin 8.2.2
- `compileSdk` / `targetSdk` 34
- `minSdk` 26 (Android 8.0)
- Jetpack Compose 2024.02.00 BOM
- Material 3

## Build

```bash
./gradlew assembleRelease
```

The release APK is signed with the included `aimassist.keystore`.

## Permissions

- `SYSTEM_ALERT_WINDOW` — Required for drawing overlays
- `FOREGROUND_SERVICE` — Keeps the overlay running
- `POST_NOTIFICATIONS` — Android 13+ foreground service notification
