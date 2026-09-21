# Sofa

Sofa is an Android control-panel app built for a jailbroken Amazon Echo Show 5
(960x480 landscape touchscreen). It turns the Echo Show into a small bedside
and desk console: a clock and weather screen that doubles as a screensaver, a
study timer and task list, a Roku remote, and a Stream Deck-style grid of
hotkeys that run things on your Linux laptop.

It runs alongside Fully Kiosk Browser and a bedside dashboard rather than
replacing them. Launch it like any other app.

Everything stays on your local network. There is no account, no cloud service,
and no telemetry. The only outside request the app makes is a weather lookup to
Open-Meteo, which needs no API key.

## What it does

Sofa opens to **Home**, and everything else is reachable from there.

| Area | What it's for |
|---|---|
| **Home** | Clock, status, now playing, mode buttons, quick controls, laptop notifications, weather |
| **School Mode** | Pomodoro, countdown and stopwatch timers, assignments, tasks, notes, study stats |
| **TV Mode** | A local-network Roku remote, multi-Roku discovery, Movie Mode, a clock and weather |
| **Coding Mode** | A Stream Deck-style grid of hotkeys for the paired laptop, plus an LM Studio model panel |
| **Ambient Mode** | A quiet, always-on screensaver clock, with album art while music plays |

A small automation engine and a laptop companion tie these together.

### Home

Home is a set of cards you can resize, rearrange and hide (tap **Layout** in
Quick Controls): Clock, Status, Now playing, Modes, Quick Controls and Notices.

- **Weather** comes from Open-Meteo, with an hourly forecast. It keeps retrying
  and degrades to "no weather data" instead of crashing when offline.
- **Now playing** shows whatever the Echo Show's own media session is playing,
  with album art.
- **Notices** shows notifications forwarded from your laptop (see
  [Notifications](#notifications)).
- **Wi-Fi QR code**: enter your SSID and password once in Settings and Home can
  show a standard `WIFI:` QR code that any phone camera can scan to join the
  network. (Android has not let apps read the current network's password since
  API 26, so it has to be entered by hand.)
- **Stay on** in Quick Controls tells Sofa that someone is just sitting with
  Home up, so the idle behaviours (the Ambient screensaver, idle automations
  like dimming) don't kick in. It lives in memory only, so a restart clears it
  and a forgotten hold can't outlast the app.

### Ambient Mode

The screensaver. Tap anywhere to leave. It is built to sit lit for hours:

- The content drifts a few dp every minute to protect the panel from burn-in.
- It dims itself during the night hours you configure.
- The clock crossfades on the minute instead of snapping.
- While music plays, the album art fills the background. After a long stretch
  with no touches (25 minutes by default) the art fades back to the plain clock,
  leaving just a faint hint of what's playing, so a bright static cover doesn't
  wear one spot of the panel for hours.

Auto-entry from Home can be turned off in Settings.

### School Mode

Pomodoro, countdown and stopwatch timers, assignments with due dates, tasks,
notes and study stats. Timers are wall-clock based (see
[Architecture](#architecture)), so they keep counting through screen sleep and
restarts, and a foreground service keeps a running timer alive and visible.

### TV Mode

A remote for Rokus on your network: real SSDP discovery, multi-Roku
selection, transport controls and app launching, and a Movie Mode. It also has
a quick-launch list of your Roku's installed apps (choose which ones appear in
Settings, or show them all) and a clock and weather strip.

### Coding Mode

A Stream Deck-style grid of hotkeys that run named shortcuts on the paired
laptop. Tap the pencil icon to rearrange tiles by tapping two to swap them,
hide a tile with its ✕, or tap an empty slot to bring a hidden one back.

The grid density is selectable in Settings > Coding: Compact (4x2, 8 per page,
5 pages), Medium (4x3, 12 per page, 4 pages), or Dense (6x3, 18 per page, 3
pages, the default). Switching re-flows existing tiles into the new grid in the
same order. If there isn't room for all of them in a sparser layout, the extras
get hidden (reversible from Settings) instead of being left on a page you can't
reach.

Coding Mode also has an **LM Studio panel** for loading and unloading local
language models on the laptop. See [LM Studio](#lm-studio).

### Automation

A flat trigger to actions rule engine.

- **Triggers:** time of day, entering School, TV or Coding Mode, a Pomodoro or
  study session starting or finishing, a watch timer finishing, inactivity, an
  assignment coming due soon, or a manual run.
- **Actions:** switch mode, start or stop a timer, change brightness or volume,
  send a Roku command or launch a Roku channel, run a laptop command, send the
  laptop a message, show a message or notification on Sofa, control music, and a
  smart-home hook (currently a no-op).

Settings > Automation offers one-tap "Suggested automations" as starter rules,
plus toggle and delete for any rule. Full rule building happens from a proper
GUI on your laptop (see [Desktop GUI](#desktop-gui)) instead of on the
touchscreen.

Sofa's inactivity automation deliberately stays quiet while Fully Kiosk is in
front. Sofa only sees touches inside itself, so when it is backgrounded it has
no way to tell whether someone is present, and it won't act on shared device
state like brightness on a guess.

## Hardware and requirements

- An Amazon Echo Show 5 that has been jailbroken so it can run ordinary Android
  apps. That process is out of scope here. Sofa targets its 960x480 landscape
  display and hides the status and navigation bars for a full-screen kiosk look.
- Android 8.0 or newer (`minSdk` 26).
- For Roku control: a Roku on the same network.
- For Coding Mode and laptop notifications: a Linux laptop on the same network
  running the companion daemon. It has been built and tested against a Hyprland
  desktop, and many of the built-in shortcuts assume one (see the notes on
  shortcuts below).
- To build: an Android SDK with platform `android-36` and build-tools `36.0.0`
  (they match `compileSdk`), a JDK 17 or newer, and network access the first
  time for Gradle and dependency downloads.

## Build and install

```bash
./gradlew assembleDebug
```

The APK lands at `app/build/outputs/apk/debug/app-debug.apk`. Install it with:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Run the test suite (JVM and Robolectric, no device needed):

```bash
./gradlew testDebugUnitTest
```

### First run

1. Open Sofa and grant the one-time `WRITE_SETTINGS` permission if you want it
   to change screen brightness. Without it, Sofa no-ops brightness changes
   instead of crashing, and Settings warns you.
2. In TV Mode, let it discover your Roku (or pick one if you have several).
3. Optionally enter your Wi-Fi details in Settings for the QR code on Home.
4. To use Coding Mode, pair the laptop (next section).

## Laptop companion

The laptop side is `companion/sofa_laptop_companion.py`, a stdlib-only Python
daemon. Sofa talks to it over a small paired REST API, and it can push things
back to Sofa.

```bash
python3 companion/sofa_laptop_companion.py --pair   # prints a pairing token
python3 companion/sofa_laptop_companion.py          # runs the daemon on :8765
```

Enter the laptop's IP, port and the printed token in Sofa's Settings > Laptop,
then tap "Test connection". Commands run through whatever the desktop already
has (`loginctl`, `systemctl`, `pactl`, `playerctl`, `notify-send`) and degrade
to a clear error instead of crashing if a tool isn't installed.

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

If a firewall (ufw, firewalld and so on) is active on the laptop, open the
port: `sudo ufw allow 8765/tcp comment 'Sofa laptop companion'`. Otherwise
Sofa's requests will silently time out even though `curl localhost:8765` works
fine locally.

### How it's secured

- Every request needs the pairing token as a bearer token, and the daemon
  rejects anything without a match.
- Sofa's own listener (which lets the laptop push things to it) is bound to the
  pairing token as well and only listens on the LAN interface the Echo Show is
  already on.
- Coding Mode tiles never send raw shell text. Each one sends a *name*
  (`open_terminal`, `screenshot`, `workspace_1`, and so on) and the daemon looks
  it up in its own server-side safelist.
- One-tap shutdown and reboot are deliberately not included. `power_menu` opens
  the session confirmation overlay instead, so a stray tap on the touch panel
  can't kill an active session.

### Coding Mode hotkeys

The built-in set has 52 tiles: apps (terminal, editor, browser, files,
launcher, Discord, Spotify), system (lock, launcher, power menu, screenshot,
screen recording toggle, clipboard history, emoji picker, sleep), build and
test, Hyprland workspaces 1 to 10, window, config and shell reload control,
media transport, volume, mic and brightness, quickshell UI toggles (overview,
sidebars, cheatsheet, on-screen keyboard, bar, wallpaper selector, dark and
light, widget overlay), and capture tools (OCR, Google Lens, screen translate,
color picker).

The system shortcuts go through quickshell's own IPC globals, each falling back
to a bare tool if quickshell isn't running. There are no git shortcuts on
purpose: they are too tied to *which* project you're in to make a reliable
single button. Use `open_terminal` with your own aliases, or add a
project-specific one yourself.

The defaults live in `DEFAULT_SHORTCUTS` in `sofa_laptop_companion.py`. Override
or add to them without touching the script by editing
`~/.config/sofa-laptop-companion/shortcuts.json` (created on first run):

```json
{
  "shortcuts": { "deploy": ["kitty", "-e", "sh", "-c", "cd ~/Projects/myapp && ./deploy.sh"] },
  "labels": { "deploy": "Deploy" },
  "env": { "SOFA_PROJECT_DIR": "/home/you/Projects/myapp", "SOFA_BUILD_CMD": "./gradlew build" }
}
```

`SOFA_PROJECT_DIR`, `SOFA_BUILD_CMD` and `SOFA_TEST_CMD` feed the built-in
build and test shortcuts. Add the matching tile in Sofa's Settings > Coding
(label plus the shortcut name above) so it shows up in the grid. The "Add
hotkey" picker fetches the daemon's live shortcut list (`GET /shortcuts`,
including icons), so anything you add appears with a label and icon already
filled in.

### LM Studio

Coding Mode has a panel for loading and unloading local models in LM Studio on
the laptop. The daemon runs the `lms` command line tool and waits for it to
finish, so Sofa reports the real success or failure instead of assuming. It
strips the CLI's ANSI and progress-bar noise from the output, and the panel
polls the daemon every few seconds (`GET /lmstudio/status`), so the loaded model
shown stays accurate even if you change it from LM Studio directly. Each model
row has an editable note.

The model presets are defined in `LMSTUDIO_MODELS` in the companion script. Sofa
matches them by key against `LmStudioModels.kt`, so if you add, rename or remove
one, update both.

### Notifications

The daemon can forward the laptop's desktop notifications to Sofa. They show up
in Home's Notices card as a banner and in Ambient Mode. It watches the session
bus for `org.freedesktop.Notifications` calls. Which apps are forwarded, and whether the message text is included or
only the title and app name, is controlled from the desktop GUI.

## Desktop GUI

`companion/sofa_shortcut_manager.py` is a small GTK4 and libadwaita app for
managing all of this from the laptop instead of the touchscreen:

```bash
python3 companion/sofa_shortcut_manager.py
```

It needs GTK4, libadwaita and PyGObject. It has three pages:

- **Shortcuts:** add a tile either as an **App Shortcut** (search any installed
  application and the name and command fill in automatically) or a **Custom
  Tile** (your own name and command). An icon from Sofa's fixed set is guessed
  from keywords and categories and can be changed from the dropdown. It saves
  straight into `shortcuts.json`, and the daemon re-reads that file on every
  request, so no restart is needed.
- **Automation:** a real rule builder. Rules are created, edited and deleted on
  Sofa over the LAN, so you don't have to tap through a trigger and action
  picker on the touchscreen. Set Sofa's host once from the gear icon.
- **Notifications:** turn forwarding on or off, choose whether to include the
  message text, and pick which apps to forward. App names come from the ones the
  daemon has actually seen.

To get it into your app menu, install a launcher once:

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

Settings live in `~/.config/sofa-laptop-companion/`: `shortcuts.json`,
`notifications.json`, `notification_apps.json`, `gui_config.json` and the pairing
`token`.

## Architecture

- **Kotlin and Jetpack Compose**, a single Activity, with Navigation-Compose
  between Home, School, TV, Coding, Ambient and Settings.
- **Persistence:** DataStore (Preferences) plus kotlinx.serialization JSON blobs
  per collection (assignments, tasks, notes, known Rokus, automation rules,
  settings). This was chosen over Room and KSP for this scale; see the comment
  in `app/build.gradle.kts`. Saved layouts survive cards being added or removed
  in later versions, and a card added later arrives hidden in an already
  arranged layout instead of squeezing everything you sized.
- **Timers:** `TimerManager` is wall-clock based (persisted start and end
  timestamps, not an in-memory countdown), so Pomodoro, countdown and stopwatch
  state survives backgrounding, screen sleep and a process restart. A foreground
  service (`TimerForegroundService`) keeps a running timer alive and visible via
  notification.
- **Roku:** `RokuDiscoveryService` does real SSDP discovery (multicast M-SEARCH
  for `roku:ecp`) and `RokuEcpClient` talks Roku's documented External Control
  Protocol (`/query/device-info`, `/query/apps`, `/query/active-app`,
  `/keypress/*`, `/launch/*`) over HTTP on port 8060. Only commands Roku
  documents are implemented, with no invented functionality.
- **Laptop link:** `LaptopController` is a small paired REST client, and
  `LaptopListenerService` is a local NanoHTTPD listener so the laptop can push
  "now playing", temporary messages, status, forwarded notifications and
  automation rule changes back to Sofa. `LaptopPushBus` and `NoticeBoard` carry
  those pushes to the screens that show them.
- **Automation:** `AutomationEngine` is driven by mode changes,
  Pomodoro, study and watch-timer events, time of day, and
  `UserActivityTracker` (which feeds inactivity and Stay on).
- **Weather:** `WeatherStore` fetches from Open-Meteo once for the whole app and
  retries, so screens don't each make their own one-shot request.
- **Interfaces for future work:** `SmartHomeController` (currently a no-op),
  `MusicController` and `WeatherProvider`. Swap in real backends without
  touching UI or automation code.

```
app/src/main/java/com/rusty/sofa/
  automation/     rule engine, models, storage
  data/           models, repositories, DataStore
  network/        laptop client and listener, Roku discovery and ECP
  notifications/  forwarded-notification board
  system/         brightness/volume/battery, activity tracking, boot receiver
  timer/          wall-clock timers and the foreground service
  ui/             home, ambient, school, tv, coding, lmstudio, settings, theme
companion/        laptop daemon and the desktop GUI
```

## Known limitations

These are by design, not oversight.

- Roku volume and mute keypresses are sent per the ECP spec, but many Roku
  **players** (as opposed to Roku TVs and soundbars) don't act on them since
  their audio routes through the TV. That is a Roku hardware limitation, not a
  bug here.
- Roku's ECP has no "previous" or "next" media-track command, so TV Mode's
  transport controls stop at rewind, play-pause and fast-forward.
- Smart home has a clean interface but no real ecosystem wired up yet
  (`NoOpSmartHomeController`). Weather uses Open-Meteo because it needs no API
  key.
- `WRITE_SETTINGS` (for brightness) needs a one-time grant on the device. Sofa
  no-ops brightness changes instead of crashing if it isn't granted.
- Wi-Fi credentials for the QR code have to be typed in once, because Android
  gives apps no way to read them.
- The laptop companion and its shortcuts are written for a Linux desktop,
  Hyprland with quickshell in particular. Other setups work through custom
  entries in `shortcuts.json`.

## License

Sofa is licensed under the GNU Affero General Public License v3.0 or later. See
[LICENSE](LICENSE).
