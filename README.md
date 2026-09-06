# Sofa

Sofa is an Android control-panel app built for a jailbroken Amazon Echo Show 5
(960x480 landscape touchscreen). It runs alongside Fully Kiosk Browser / a
bedside dashboard rather than replacing them — launch it like any other app.

Four areas, all reachable from Home: **School Mode** (Pomodoro, timers,
assignments, tasks, notes, study stats), **TV Mode** (local-network Roku
remote via ECP, multi-Roku discovery/selection, Movie Mode), **Coding Mode**
(a Stream Deck-style grid of hotkeys running named shortcuts on the paired
laptop — tap the pencil icon to rearrange tiles by tapping two to swap them,
hide a tile with its ✕, or tap an empty slot to bring a hidden one back),
plus a laptop companion link and a small automation engine tying it together.

Coding Mode's grid density is user-selectable in Settings > Coding: Compact
(4x2, 8/page, 5 pages), Medium (4x3, 12/page, 4 pages), or Dense (6x3,
18/page, 3 pages — the default). Switching re-flows existing tiles into the
new grid in the same relative order; if there isn't room for all of them
under a sparser layout, the extras get hidden (reversible from Settings)
rather than left on an unreachable page.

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
  There's no rule-builder UI yet — Settings > Automation offers a few
  one-tap "Suggested automations" starter rules instead, plus toggle/delete
  for any rule however it was created.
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

To keep it running across reboots, install it as a systemd user service:

```bash
mkdir -p ~/.config/systemd/user
cat > ~/.config/systemd/user/sofa-laptop-companion.service <<'EOF'
[Unit]
Description=Sofa laptop companion (Echo Show control link)
After=network.target

[Service]
ExecStart=/usr/bin/python3 /path/to/sofa/companion/sofa_laptop_companion.py
Restart=on-failure
RestartSec=5

[Install]
WantedBy=default.target
EOF
systemctl --user daemon-reload
systemctl --user enable --now sofa-laptop-companion.service
```

If a firewall (ufw, firewalld, ...) is active on the laptop, open the port:
`sudo ufw allow 8765/tcp comment 'Sofa laptop companion'` — otherwise
Sofa's requests will silently time out even though `curl localhost:8765`
works fine locally.

### Coding Mode hotkeys

Coding Mode's tiles never send raw shell text — each one sends a *name*
(`open_terminal`, `screenshot`, `git_pull`, `workspace_1`, ...) and the
daemon looks it up in its own server-side safelist. The defaults live in
`DEFAULT_SHORTCUTS` in `sofa_laptop_companion.py`; override or add to them
without touching the script by editing
`~/.config/sofa-laptop-companion/shortcuts.json` (created on first run):

```json
{
  "shortcuts": { "deploy": ["kitty", "-e", "sh", "-c", "cd ~/Projects/myapp && ./deploy.sh"] },
  "labels": { "deploy": "Deploy" },
  "env": { "SOFA_PROJECT_DIR": "/home/you/Projects/myapp", "SOFA_BUILD_CMD": "./gradlew build" }
}
```

`SOFA_PROJECT_DIR`/`SOFA_BUILD_CMD`/`SOFA_TEST_CMD` feed the built-in
`git_status`/`git_pull`/`run_build`/`run_test` shortcuts. Add the matching
tile in Sofa's Settings > Coding (label + the shortcut name above) so it
shows up in the Coding Mode grid.

Editing `shortcuts.json` by hand works, but `sofa_shortcut_manager.py` is a
small desktop GUI (GTK4 + libadwaita) that does it for you:

```bash
python3 companion/sofa_shortcut_manager.py
```

Two ways to add a tile - **App Shortcut** (search any installed application;
name and command fill in automatically) or **Custom Tile** (type your own
name + command) - and either way an icon from Sofa's fixed set is guessed
from keywords/categories automatically, editable via the dropdown if the
guess is off. Saves straight into `shortcuts.json`; the daemon re-reads that
file on every request, so no restart is needed. Installing a `.desktop`
launcher for it (so it shows up in your app menu) is a one-time:

```bash
cat > ~/.local/share/applications/sofa-shortcuts.desktop <<EOF
[Desktop Entry]
Type=Application
Name=Sofa Shortcuts
Comment=Manage Coding Mode shortcuts for the Sofa Echo Show app
Exec=python3 $(pwd)/companion/sofa_shortcut_manager.py
Icon=preferences-desktop-keyboard-shortcuts
Categories=Settings;
Terminal=false
EOF
```

After saving a shortcut this way, use "Add hotkey" in Sofa's Settings >
Coding to place it on the grid - that picker now fetches the daemon's live
shortcut list (GET `/shortcuts`, including the icon) instead of only
knowing about the built-ins, so anything added via the GUI shows up there
with a label and icon already filled in.

The built-in set (52 tiles) covers apps (terminal, editor, browser, files,
launcher, Discord, Spotify), system (lock/launcher/power menu — all via
quickshell's own IPC globals, each falling back to a bare tool if
quickshell/qs isn't running; screenshot, screen recording toggle, clipboard
history, emoji picker, sleep, a power *menu*), build/test, Hyprland
workspaces 1-10, window/config/shell reload control, media transport,
volume/mic/brightness, quickshell UI toggles (overview, sidebars,
cheatsheet, on-screen keyboard, bar, wallpaper selector, dark/light,
widget overlay), and capture tools (OCR, Google Lens, screen translate,
color picker). Deliberately **not** included: one-tap shutdown or
reboot — `power_menu` opens the session confirmation overlay instead, so a
stray tap on the touch panel can't kill an active session outright. Also
no git shortcuts (dropped — too tied to *which* project at any given
moment to be a reliable single button; use `open_terminal` + your own
aliases, or add a project-specific one via `shortcuts.json`).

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
