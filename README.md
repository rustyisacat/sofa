# Sofa

Sofa is an Android control-panel app built for a jailbroken Amazon Echo Show 5
(960x480 landscape touchscreen). It runs alongside Fully Kiosk Browser / a
bedside dashboard rather than replacing them — launch it like any other app.

Three areas, all reachable from Home: **School Mode** (Pomodoro, timers,
assignments, tasks, notes, study stats), **TV Mode** (local-network Roku
remote via ECP, multi-Roku discovery/selection, Movie Mode), plus a laptop
companion link and a small automation engine tying it together.

## Build

Requires an Android SDK with platform `android-36`/build-tools `36.0.0`
(matches `compileSdk`/`targetSdk`), a JDK 17+, and network access the first
time (Gradle/dependency download).

```bash
./gradlew assembleDebug
```

The APK lands at `app/build/outputs/apk/debug/app-debug.apk`. Install with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Run the test suite (JVM + Robolectric, no device needed):

```bash
./gradlew testDebugUnitTest
```

## Architecture

- **Kotlin + Jetpack Compose**, single Activity, Navigation-Compose between
  Home/School/TV/Settings.
- **Persistence**: DataStore (Preferences) + kotlinx.serialization JSON blobs
  per collection (assignments, tasks, notes, known Rokus, automation rules,
  settings) — chosen over Room/KSP for this scale; see the comment in
  `app/build.gradle.kts`.
- **Timers**: `TimerManager` is wall-clock-based (persisted start/end
  timestamps, not an in-memory countdown), so Pomodoro/countdown/stopwatch
  state survives backgrounding, screen sleep, or a process restart. A
  foreground service (`TimerForegroundService`) keeps a running timer alive
  and visible via notification.
- **Roku**: `RokuDiscoveryService` does real SSDP discovery (multicast
  M-SEARCH for `roku:ecp`) and `RokuEcpClient` talks Roku's documented
  External Control Protocol (`/query/device-info`, `/query/apps`,
  `/query/active-app`, `/keypress/*`, `/launch/*`) over HTTP on port 8060.
  Only commands Roku actually documents are implemented — no invented
  functionality.
- **Laptop link**: `LaptopController` is a small paired REST client; the
  laptop side is `companion/sofa_laptop_companion.py` (stdlib-only Python).
  Sofa also runs a local NanoHTTPD listener (`LaptopListenerService`) so the
  laptop can push "now playing" / temporary messages back.
- **Automation**: a flat trigger → actions rule engine (`AutomationEngine`),
  driven by mode changes, Pomodoro/study/watch-timer events, and time-of-day.
- **Interfaces for future work**: `SmartHomeController` (currently a no-op),
  `MusicController`, `WeatherProvider` — swap in real backends without
  touching UI or automation code.

## Laptop companion

On the Linux laptop:

```bash
python3 companion/sofa_laptop_companion.py --pair   # prints a pairing token
python3 companion/sofa_laptop_companion.py          # runs the daemon on :8765
```

Enter the laptop's IP, port, and the printed token in Sofa's
Settings > Laptop, then "Test connection". Commands run through whatever the
desktop already has (`loginctl`, `systemctl`, `pactl`, `playerctl`,
`notify-send`) and degrade to a clear error rather than crashing if a tool
isn't installed.

## Known limitations (by design, not oversight)

- Roku volume/mute keypresses are sent per ECP spec, but many Roku
  **players** (as opposed to Roku TVs/soundbars) don't actually act on them
  since their audio routes through the TV — this is a Roku hardware
  limitation, not a bug here.
- Roku's ECP has no "previous/next" media-track command, so TV Mode's
  transport controls stop at rewind/play-pause/fast-forward.
- Smart-home and weather are behind clean interfaces but have no real
  ecosystem wired up yet (`NoOpSmartHomeController`, Open-Meteo for weather
  since it needs no API key).
- `WRITE_SETTINGS` (for brightness) requires a one-time grant on-device;
  Sofa no-ops brightness changes rather than crashing if it's not granted.
