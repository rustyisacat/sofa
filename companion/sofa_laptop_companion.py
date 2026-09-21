#!/usr/bin/env python3
"""Sofa laptop companion daemon.

Runs on the Linux laptop and exposes the small LAN-only REST API Sofa's
LaptopController talks to (see app/src/main/java/com/rusty/sofa/network/laptop/).
Stdlib-only on purpose: no extra install step on a machine someone just
wants to pair once and forget about.

Usage:
    python3 sofa_laptop_companion.py --pair          # generate a pairing token
    python3 sofa_laptop_companion.py                 # run the daemon (port 8765)
    python3 sofa_laptop_companion.py --push-media     # push current media once (for a cron/hook)
    python3 sofa_laptop_companion.py --push-message "Build done"   # banner on Sofa (host learned automatically)

Commands are executed via whatever the desktop already has:
  lock/sleep   -> loginctl / systemctl
  volume/mute  -> pactl (PulseAudio/PipeWire)
  media        -> playerctl
  messages     -> notify-send
Anything missing on the system degrades to a JSON error rather than a crash.
"""
from __future__ import annotations

import argparse
import json
import re
import secrets
import subprocess
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

CONFIG_DIR = Path.home() / ".config" / "sofa-laptop-companion"
TOKEN_FILE = CONFIG_DIR / "token"
SHORTCUTS_FILE = CONFIG_DIR / "shortcuts.json"
DEFAULT_PORT = 8765

# Coding Mode's hotkeys all resolve through RUN_SHORTCUT by *name* - Sofa
# never sends raw shell text over the network. This is the server-side
# safelist: each entry is an argv list (no shell=True, so no injection risk
# even if a name maps to something with user-supplied-looking text) run via
# subprocess.Popen for fire-and-forget GUI launches. Editable at
# ~/.config/sofa-laptop-companion/shortcuts.json without touching this file -
# see load_shortcuts() below for the on-disk format.
DEFAULT_SHORTCUTS: dict[str, list[str]] = {
    "open_terminal": ["kitty"],
    "open_editor": ["codium"],
    "open_browser": ["vivaldi-stable"],
    "open_files": ["dolphin"],
    # illogical-impulse's own lock screen is a quickshell overlay, not plain
    # hyprlock - this mirrors hypridle.conf's $lock_cmd exactly (trigger
    # quickshell's lock via its IPC global, falling back to bare hyprlock
    # only if quickshell/qs isn't actually running).
    "lock": ["sh", "-c", 'hyprctl dispatch \'hl.dsp.global("quickshell:lock")\' & pidof qs quickshell hyprlock || hyprlock'],
    "screenshot": ["hyprshot", "-m", "output"],
    "run_build": ["kitty", "-e", "sh", "-c", "cd \"$SOFA_PROJECT_DIR\" && ${SOFA_BUILD_CMD:-echo 'set SOFA_BUILD_CMD in shortcuts.json'}; read -p 'Press enter to close'"],
    "run_test": ["kitty", "-e", "sh", "-c", "cd \"$SOFA_PROJECT_DIR\" && ${SOFA_TEST_CMD:-echo 'set SOFA_TEST_CMD in shortcuts.json'}; read -p 'Press enter to close'"],
    # This Hyprland build's `hyprctl dispatch` takes a single Lua dispatcher
    # expression (e.g. `hl.dsp.focus({...})`), not the classic
    # `dispatch <name> <args>` form - the latter parses as broken Lua and
    # errors ("')' expected near '1'"). Confirmed directly on this laptop:
    # `hyprctl dispatch workspace 1` fails, `hyprctl dispatch 'hl.dsp.focus({ workspace = 1 })'`
    # works. See ~/.config/hypr/hyprland/keybinds.lua for the dispatcher names.
    "workspace_1": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 1 })"],
    "workspace_2": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 2 })"],
    "workspace_3": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 3 })"],
    "workspace_4": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 4 })"],
    "workspace_5": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 5 })"],
    "workspace_6": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 6 })"],
    "workspace_7": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 7 })"],
    "workspace_8": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 8 })"],
    "workspace_9": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 9 })"],
    "workspace_10": ["hyprctl", "dispatch", "hl.dsp.focus({ workspace = 10 })"],
    # ii's real app launcher is quickshell's search bar (bound to a bare tap
    # of Super in keybinds.lua) - falls back to fuzzel if quickshell/qs isn't
    # actually running, same pidof-fallback shape as "lock" above.
    "app_launcher": ["sh", "-c", 'hyprctl dispatch \'hl.dsp.global("quickshell:searchToggleRelease")\' & pidof qs quickshell fuzzel || fuzzel'],
    "kill_window": ["hyprctl", "dispatch", "hl.dsp.window.close()"],
    # Same pipeline as ii's own clipboard-history keybind (keybinds.lua),
    # minus its quickshell-toggle branch - this always just opens the picker.
    "clipboard_history": ["sh", "-c", "cliphist list | fuzzel --match-mode fzf --dmenu | cliphist decode | wl-copy"],
    "emoji_picker": [str(Path.home() / ".config/hypr/hyprland/scripts/fuzzel-emoji.sh"), "copy"],
    "reload_hypr": ["hyprctl", "reload"],
    # Matches ii's own CTRL+SUPER+R keybind exactly (keybinds.lua).
    "reload_quickshell": ["sh", "-c", "killall ydotool qs quickshell; qs -c ii &"],
    "sleep": ["systemctl", "suspend"],
    # ii's real power menu is quickshell's session overlay (CTRL+ALT+Delete
    # in keybinds.lua), not bare wlogout - wlogout is only its own fallback
    # for when quickshell/qs isn't running.
    "power_menu": ["sh", "-c", 'hyprctl dispatch \'hl.dsp.global("quickshell:sessionToggle")\' & pidof qs quickshell wlogout || wlogout -p layer-shell'],
    "play_pause": ["playerctl", "play-pause"],
    "next_track": ["playerctl", "next"],
    "previous_track": ["playerctl", "previous"],
    "mic_mute": ["pactl", "set-source-mute", "@DEFAULT_SOURCE@", "toggle"],
    "volume_up": ["pactl", "set-sink-volume", "@DEFAULT_SINK@", "+5%"],
    "volume_down": ["pactl", "set-sink-volume", "@DEFAULT_SINK@", "-5%"],
    "mute": ["pactl", "set-sink-mute", "@DEFAULT_SINK@", "toggle"],
    "brightness_up": ["brightnessctl", "set", "+10%"],
    "brightness_down": ["brightnessctl", "set", "10%-"],
    "open_discord": ["vesktop"],
    "open_spotify": ["spotify"],
    # Waiting on an actual playlist link/URI to fill in SOFA_SPOTIFY_PLAYLIST_URI;
    # until then this just notifies instead of guessing at one.
    "play_playlist": [
        "sh", "-c",
        # `spotify --uri=...` only reliably works when the client isn't
        # already running - with an existing instance it just raises the
        # window instead of switching context (confirmed live: it left
        # Liked Songs playing and only toggled play/pause). MPRIS's OpenUri,
        # via `playerctl open`, is what actually swaps the playing context.
        '[ -z "$SOFA_SPOTIFY_PLAYLIST_URI" ] && notify-send Sofa "Set SOFA_SPOTIFY_PLAYLIST_URI in shortcuts.json" && exit 0; '
        'playerctl -p spotify open "$SOFA_SPOTIFY_PLAYLIST_URI" 2>/dev/null || { '
        "spotify & "
        "for i in 1 2 3 4 5 6 7 8; do "
        'sleep 1; playerctl -p spotify open "$SOFA_SPOTIFY_PLAYLIST_URI" 2>/dev/null && break; '
        "done; }; "
        "for i in 1 2 3 4 5; do "
        'sleep 1; playerctl -p spotify shuffle On 2>/dev/null && break; '
        "done; "
        "playerctl -p spotify play 2>/dev/null",
    ],
    "record_toggle": [
        "sh", "-c",
        "pkill -INT -f 'wf-recorder' || "
        "(mkdir -p \"$HOME/Videos\" && wf-recorder -f \"$HOME/Videos/sofa-$(date +%Y%m%d-%H%M%S).mp4\" &)",
    ],
    # ii quickshell UI toggles - all real IPC globals from keybinds.lua
    # (SUPER+Tab, SUPER+A, SUPER+N, SUPER+Slash, SUPER+K, SUPER+J,
    # CTRL+SUPER+T, CTRL+SUPER+SHIFT+D, SUPER+G respectively). No
    # standalone-binary fallback exists for these - they're quickshell-only,
    # unlike lock/search/session which have a bare-tool fallback.
    "overview_toggle": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:overviewWorkspacesToggle")'],
    "sidebar_left_toggle": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:sidebarLeftToggle")'],
    "sidebar_right_toggle": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:sidebarRightToggle")'],
    "cheatsheet_toggle": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:cheatsheetToggle")'],
    "osk_toggle": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:oskToggle")'],
    "bar_toggle": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:barToggle")'],
    "wallpaper_selector": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:wallpaperSelectorToggle")'],
    "toggle_dark_light": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:toggleLightDark")'],
    "widget_overlay": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:overlayToggle")'],
    # Capture/utility tools - same quickshell globals as SUPER+SHIFT+X/A/T
    # in keybinds.lua (region OCR, Google Lens search, screen translate).
    "region_ocr": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:regionOcr")'],
    "google_lens": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:regionSearch")'],
    "screen_translate": ["hyprctl", "dispatch", 'hl.dsp.global("quickshell:screenTranslate")'],
    # Not a quickshell toggle - hyprpicker is its own standalone tool (SUPER+SHIFT+C).
    "color_picker": ["hyprpicker", "-a"],
}

# LM Studio model loads - handled through their own dedicated LOAD_LM_MODEL /
# UNLOAD_ALL_LM_MODELS commands (not RUN_SHORTCUT) because these need to
# actually block until `lms` finishes and report the real result, not the
# fire-and-forget Popen every other shortcut uses. Keys are matched by
# Sofa's LmStudioModels.kt on the Android side - if you rename/add/remove a
# model here, update that list too.
LMSTUDIO_MODELS: dict[str, list[str]] = {
    "lmstudio_load_qwen3_4b_2507": ["lms", "load", "qwen/qwen3-4b-2507", "--gpu", "1", "--context-length", "4096"],
    "lmstudio_load_qwen3_vl_4b": ["lms", "load", "qwen/qwen3-vl-4b", "--gpu", "1", "--context-length", "4096"],
    "lmstudio_load_qwen35_4b_uncensored": ["lms", "load", "qwen3.5-4b-uncensored-hauhaucs-aggressive", "--gpu", "1", "--context-length", "8192"],
    "lmstudio_load_gemma_4_e4b": ["lms", "load", "google/gemma-4-e4b", "--gpu", "1", "--context-length", "8192"],
    "lmstudio_load_qwen35_9b": ["lms", "load", "qwen/qwen3.5-9b", "--gpu", "1", "--context-length", "8192"],
    "lmstudio_load_lfm2_700m": ["lms", "load", "liquid/lfm2-700m", "--gpu", "1", "--context-length", "4096"],
    "lmstudio_load_lfm2_5_1_2b": ["lms", "load", "liquid/lfm2.5-1.2b", "--gpu", "1", "--context-length", "4096"],
}
LMSTUDIO_UNLOAD_ALL_CMD = ["lms", "unload", "--all"]

# Values substituted into DEFAULT_SHORTCUTS' git/build/test commands above,
# themselves editable via shortcuts.json's "env" object.
DEFAULT_SHORTCUT_ENV = {
    "SOFA_PROJECT_DIR": str(Path.home() / "Projects"),
    "SOFA_BUILD_CMD": "",
    "SOFA_TEST_CMD": "",
    "SOFA_SPOTIFY_PLAYLIST_URI": "",
}


def run(cmd: list[str], timeout: int = 5) -> tuple[bool, str]:
    try:
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=timeout)
        return result.returncode == 0, (result.stdout or result.stderr).strip()
    except FileNotFoundError:
        return False, f"{cmd[0]} not installed"
    except subprocess.TimeoutExpired:
        return False, "timed out"


def notify(title: str, message: str) -> None:
    run(["notify-send", title, message])


_ANSI_RE = re.compile(r"\x1b\[[0-9;?]*[a-zA-Z]")


def clean_cli_output(text: str, max_lines: int = 2) -> str:
    """`lms` prints its progress bar as many ANSI-coded, repeatedly-refreshed
    lines - captured verbatim by subprocess.run that's a wall of escape
    codes and duplicate progress frames, useless in a notification or on
    Sofa's screen (confirmed live: a real load's raw message was ~300 lines
    of "Loading ... NN% <spinner>"). Strip the escapes and keep just the
    last couple of real lines, which is where the actual outcome or error
    text ends up once the animation stops."""
    stripped = _ANSI_RE.sub("", text)
    lines = [line.strip() for line in stripped.replace("\r", "\n").split("\n") if line.strip()]
    return " / ".join(lines[-max_lines:])


def run_lmstudio_load(key: str) -> tuple[bool, str]:
    """Blocks until `lms load` actually finishes (up to 3 minutes - a big
    model's first load can be slow) so both the desktop notification and the
    HTTP response Sofa is waiting on reflect what really happened, not just
    that the request was received."""
    argv = LMSTUDIO_MODELS.get(key)
    if argv is None:
        message = f"unknown model: {key}"
        notify("Sofa — Load Failed", message)
        return False, message
    label = key.removeprefix("lmstudio_load_").replace("_", " ")
    ok, raw_message = run(argv, timeout=180)
    message = clean_cli_output(raw_message)
    notify(
        "Sofa" if ok else "Sofa — Load Failed",
        f"Loaded {label}" if ok else f"Failed to load {label}: {message[:200]}",
    )
    return ok, message


def run_lmstudio_unload_all() -> tuple[bool, str]:
    ok, raw_message = run(LMSTUDIO_UNLOAD_ALL_CMD, timeout=30)
    message = clean_cli_output(raw_message)
    notify(
        "Sofa" if ok else "Sofa — Unload Failed",
        "All models unloaded" if ok else f"Unload failed: {message[:200]}",
    )
    return ok, message


def list_loaded_lmstudio_keys() -> list[str]:
    """Which of Sofa's known model keys `lms` currently reports loaded, so
    the LM Studio screen can show real status instead of only reacting at
    the moment you tap Load/Unload. `lms ps --json` can print a one-time
    "Waking up LM Studio service..." line before the JSON on a cold call
    (confirmed live) - find the JSON array by its opening bracket rather
    than assuming stdout is pure JSON.
    """
    ok, out = run(["lms", "ps", "--json"], timeout=15)
    if not ok:
        return []
    start = out.find("[")
    if start == -1:
        return []
    try:
        loaded = json.loads(out[start:])
    except json.JSONDecodeError:
        return []
    loaded_paths = {entry.get("path") or entry.get("identifier") for entry in loaded}
    return [key for key, argv in LMSTUDIO_MODELS.items() if argv[2] in loaded_paths]


def get_volume_percent() -> int:
    ok, out = run(["pactl", "get-sink-volume", "@DEFAULT_SINK@"])
    if not ok:
        return 0
    for token in out.split():
        if token.endswith("%"):
            return int(token[:-1])
    return 0


def is_muted() -> bool:
    ok, out = run(["pactl", "get-sink-mute", "@DEFAULT_SINK@"])
    return ok and "yes" in out.lower()


def get_media() -> dict:
    ok, title = run(["playerctl", "metadata", "title"])
    if not ok:
        return {"track": "", "artist": "", "album": "", "isPlaying": False}
    _, artist = run(["playerctl", "metadata", "artist"])
    _, album = run(["playerctl", "metadata", "album"])
    _, status = run(["playerctl", "status"])
    return {
        "track": title,
        "artist": artist,
        "album": album,
        "isPlaying": status.strip().lower() == "playing",
    }


def load_shortcuts() -> tuple[dict[str, list[str]], dict[str, str], dict[str, str], dict[str, str]]:
    """Returns (shortcuts, env, labels, icons), creating a starter shortcuts.json on first run.

    `icons` is a shortcut key -> Sofa icon-key map (see the Android app's
    `codingIconFor` in CodingIcons.kt for the fixed vocabulary of valid
    values) - only shortcuts created through the desktop manager GUI
    (sofa_shortcut_manager.py) carry one; anything else defaults to
    "terminal" on the Android side when fetched live via GET /shortcuts,
    same as before this field existed. The 39+ built-in defaults already
    have correct icons baked into the Android app's own DefaultCodingShortcuts
    list, so this only matters for shortcuts that aren't already known there.
    """
    if not SHORTCUTS_FILE.exists():
        CONFIG_DIR.mkdir(parents=True, exist_ok=True)
        starter = {
            "shortcuts": DEFAULT_SHORTCUTS,
            "env": DEFAULT_SHORTCUT_ENV,
            "labels": {k: k.replace("_", " ").title() for k in DEFAULT_SHORTCUTS},
            "icons": {},
        }
        SHORTCUTS_FILE.write_text(json.dumps(starter, indent=2))
        return DEFAULT_SHORTCUTS, DEFAULT_SHORTCUT_ENV, starter["labels"], {}
    try:
        data = json.loads(SHORTCUTS_FILE.read_text())
    except json.JSONDecodeError:
        return DEFAULT_SHORTCUTS, DEFAULT_SHORTCUT_ENV, {k: k for k in DEFAULT_SHORTCUTS}, {}
    shortcuts = {**DEFAULT_SHORTCUTS, **data.get("shortcuts", {})}
    env = {**DEFAULT_SHORTCUT_ENV, **data.get("env", {})}
    labels = data.get("labels", {})
    labels = {**{k: k.replace("_", " ").title() for k in shortcuts}, **labels}
    icons = data.get("icons", {})
    return shortcuts, env, labels, icons


def run_shortcut(key: str, shortcuts: dict[str, list[str]], env_overrides: dict[str, str]) -> tuple[bool, str]:
    argv = shortcuts.get(key)
    if argv is None:
        return False, f"unknown shortcut: {key}"
    import os

    env = {**os.environ, **env_overrides}
    try:
        # sh -c entries carry their own inner shell for the git/build/test
        # one-liners above; everything else launches directly. Either way
        # this is argv-based (no shell=True on the outer call), so a
        # shortcut *name* from the network can't inject extra commands.
        subprocess.Popen(argv, env=env)
        return True, f"ran {key}"
    except FileNotFoundError as exc:
        return False, f"{exc.filename or argv[0]} not installed"
    except Exception as exc:  # noqa: BLE001 - report, don't crash the daemon
        return False, str(exc)


def handle_command(command: str, int_arg: int, string_arg: str) -> tuple[bool, str]:
    if command == "LOCK":
        return run(["loginctl", "lock-session"])
    if command == "SLEEP":
        return run(["systemctl", "suspend"])
    if command == "VOLUME_UP":
        return run(["pactl", "set-sink-volume", "@DEFAULT_SINK@", "+5%"])
    if command == "VOLUME_DOWN":
        return run(["pactl", "set-sink-volume", "@DEFAULT_SINK@", "-5%"])
    if command == "SET_VOLUME":
        return run(["pactl", "set-sink-volume", "@DEFAULT_SINK@", f"{int_arg}%"])
    if command == "MUTE":
        return run(["pactl", "set-sink-mute", "@DEFAULT_SINK@", "1"])
    if command == "UNMUTE":
        return run(["pactl", "set-sink-mute", "@DEFAULT_SINK@", "0"])
    if command == "PLAY_PAUSE":
        return run(["playerctl", "play-pause"])
    if command == "PREVIOUS":
        return run(["playerctl", "previous"])
    if command == "NEXT":
        return run(["playerctl", "next"])
    if command == "OPEN_CALCULATOR":
        for candidate in ("gnome-calculator", "kcalc", "qalculate-gtk", "xcalc"):
            ok, _ = run(["which", candidate])
            if ok:
                subprocess.Popen([candidate])
                return True, f"launched {candidate}"
        return False, "no calculator app found"
    if command == "OPEN_APP":
        subprocess.Popen([string_arg])
        return True, f"launched {string_arg}"
    if command == "DISPLAY_MESSAGE":
        return run(["notify-send", "Sofa", string_arg])
    if command == "RUN_SHORTCUT":
        shortcuts, env, _, _ = load_shortcuts()
        return run_shortcut(string_arg, shortcuts, env)
    if command == "LOAD_LM_MODEL":
        return run_lmstudio_load(string_arg)
    if command == "UNLOAD_ALL_LM_MODELS":
        return run_lmstudio_unload_all()
    return False, f"unknown command: {command}"


def load_or_create_token() -> str:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    if TOKEN_FILE.exists():
        return TOKEN_FILE.read_text().strip()
    token = secrets.token_urlsafe(24)
    TOKEN_FILE.write_text(token)
    TOKEN_FILE.chmod(0o600)
    return token


SOFA_PUSH_PORT = 8766  # LaptopListenerService.DEFAULT_PORT on the Android side
_sofa_host: str = ""


def remember_sofa_host(host: str) -> None:
    """Sofa polls this daemon (Home every 30s, Coding Mode every 10s) with
    its pairing token, so the source address of an authorized non-local
    request *is* the Echo Show's LAN address - no separate config needed for
    the daemon to know where to push to."""
    global _sofa_host
    if host and host not in ("127.0.0.1", "::1") and host != _sofa_host:
        _sofa_host = host


def known_sofa_host() -> str:
    if _sofa_host:
        return _sofa_host
    # Fall back to what the desktop GUI has saved for its automation page.
    try:
        return json.loads((CONFIG_DIR / "gui_config.json").read_text()).get("sofa_host", "").strip()
    except (OSError, json.JSONDecodeError):
        return ""


def get_media_fast() -> dict:
    """One playerctl call instead of get_media()'s four - this runs on a
    timer, /status doesn't. Status goes first in the format string because
    run() strips the output: a leading empty field (blank title) would
    otherwise get eaten and shift every later field over.

    Also carries the cover: http(s) URLs (Spotify etc.) pass through for Sofa
    to download itself, but local `file://` art is inlined as base64 since
    the Echo Show can't read this laptop's filesystem (skipped past ~400KB -
    a bigger cover isn't worth stalling a push over)."""
    ok, out = run(
        ["playerctl", "metadata", "--format", "{{status}}\t{{title}}\t{{artist}}\t{{album}}\t{{mpris:artUrl}}"],
        timeout=3,
    )
    empty = {"track": "", "artist": "", "album": "", "isPlaying": False, "artUrl": "", "artData": ""}
    if not ok or "\t" not in out:
        return empty
    status, title, artist, album, art = (out.split("\t") + ["", "", "", "", ""])[:5]
    media = {
        "track": title, "artist": artist, "album": album,
        "isPlaying": status.strip().lower() == "playing",
        "artUrl": "", "artData": "",
    }
    art = art.strip()
    if art.startswith(("http://", "https://")):
        media["artUrl"] = art
    elif art.startswith("file://"):
        try:
            from urllib.parse import unquote, urlparse
            path = Path(unquote(urlparse(art).path))
            if path.is_file() and path.stat().st_size <= 400_000:
                import base64
                media["artData"] = base64.b64encode(path.read_bytes()).decode()
        except OSError:
            pass
    return media


def media_push_loop(token: str, interval: float = 4.0) -> None:
    """Pushes the laptop's now-playing to Sofa whenever it changes (and once
    whenever Sofa's address first becomes known), so Home's Now card shows
    laptop music when nothing's playing on the Echo Show itself."""
    last: dict | None = None
    last_host = ""
    last_push = 0.0
    while True:
        try:
            host = known_sofa_host()
            if host:
                media = get_media_fast()
                # Also re-push every 30s even if nothing changed: Sofa keeps
                # this only in memory, so after an app restart it would show
                # nothing until the track next changed.
                stale = time.monotonic() - last_push > 30
                if media != last or host != last_host or stale:
                    if push_to_sofa(host, SOFA_PUSH_PORT, token, "media", media=media):
                        last, last_host, last_push = media, host, time.monotonic()
        except Exception as exc:  # noqa: BLE001 - never let the watcher die
            print(f"media push loop error: {exc}")
        time.sleep(interval)


NOTIFICATIONS_FILE = CONFIG_DIR / "notifications.json"
DEFAULT_NOTIFICATION_CONFIG = {
    # Desktop notifications are forwarded to Sofa's Home banner / Ambient
    # screen as they arrive. "all" forwards everything except `block`;
    # "allowlist" forwards only apps named in `allow`. App names are matched
    # case-insensitively against the notification's app_name (what
    # `notify-send -a NAME` sets). Spotify is blocked by default - its
    # per-track toasts just duplicate the Now card.
    "enabled": True,
    "mode": "all",
    "allow": [],
    "block": ["Spotify"],
    "show_body": True,
}
NOTIFICATION_APPS_FILE = CONFIG_DIR / "notification_apps.json"
NOTIFICATION_MATCH = "type='method_call',interface='org.freedesktop.Notifications',member='Notify'"

_seen_apps: list[str] | None = None


def load_seen_notification_apps() -> list[str]:
    """Every app name that's ever sent a notification while the daemon was
    watching - recorded *before* filtering, so the desktop GUI can offer
    apps that are currently blocked too (otherwise you could never
    un-block one you'd never see again)."""
    try:
        data = json.loads(NOTIFICATION_APPS_FILE.read_text())
        return [a for a in data if isinstance(a, str)]
    except (OSError, json.JSONDecodeError):
        return []


def record_seen_notification_app(app: str) -> None:
    global _seen_apps
    name = app.strip()
    if not name:
        return
    if _seen_apps is None:
        _seen_apps = load_seen_notification_apps()
    if name.lower() in {a.lower() for a in _seen_apps}:
        return
    _seen_apps = (_seen_apps + [name])[-100:]
    try:
        CONFIG_DIR.mkdir(parents=True, exist_ok=True)
        NOTIFICATION_APPS_FILE.write_text(json.dumps(sorted(_seen_apps, key=str.lower), indent=2))
    except OSError:
        pass


def load_notification_config() -> dict:
    if not NOTIFICATIONS_FILE.exists():
        CONFIG_DIR.mkdir(parents=True, exist_ok=True)
        NOTIFICATIONS_FILE.write_text(json.dumps(DEFAULT_NOTIFICATION_CONFIG, indent=2))
        return dict(DEFAULT_NOTIFICATION_CONFIG)
    try:
        return {**DEFAULT_NOTIFICATION_CONFIG, **json.loads(NOTIFICATIONS_FILE.read_text())}
    except json.JSONDecodeError:
        return dict(DEFAULT_NOTIFICATION_CONFIG)


def should_forward_notification(app: str, summary: str, body: str, cfg: dict) -> bool:
    if not cfg.get("enabled", True):
        return False
    if not (summary or body).strip():
        return False
    # This daemon's own notify() calls (LM Studio load results etc.) use
    # notify-send with a "Sofa..." summary - never echo those back to Sofa.
    if summary.startswith("Sofa"):
        return False
    name = app.strip().lower()
    if name in {a.lower() for a in cfg.get("block", [])}:
        return False
    if cfg.get("mode") == "allowlist":
        return name in {a.lower() for a in cfg.get("allow", [])}
    return True


def notification_watch_loop(token: str) -> None:
    """Watches the session bus for org.freedesktop.Notifications.Notify calls
    (from any app, to whichever daemon serves them) with `busctl monitor`,
    which emits one JSON document per message - no PyGObject/dbus binding
    needed, so this stays stdlib-only. Reconnects if the monitor dies."""
    recent: dict[tuple, float] = {}
    last_per_app: dict[str, float] = {}
    while True:
        try:
            proc = subprocess.Popen(
                ["busctl", "--user", "monitor", "--json=short", "--match", NOTIFICATION_MATCH],
                stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True,
            )
        except FileNotFoundError:
            print("busctl not installed - laptop notifications won't be forwarded")
            return
        try:
            for line in proc.stdout:
                try:
                    data = json.loads(line)["payload"]["data"]
                    app, _replaces, _icon, summary, body = data[0], data[1], data[2], data[3], data[4]
                except (ValueError, KeyError, IndexError, TypeError):
                    continue
                if not summary.startswith("Sofa"):
                    record_seen_notification_app(app)
                cfg = load_notification_config()
                if not should_forward_notification(app, summary, body, cfg):
                    continue
                now = time.monotonic()
                key = (app, summary, body)
                # Same text within 3s (apps re-send on update) or the same app
                # more than once per second is noise, not two notifications.
                if now - recent.get(key, -99) < 3 or now - last_per_app.get(app, -99) < 1:
                    continue
                recent[key] = last_per_app[app] = now
                if len(recent) > 200:
                    recent.clear()
                host = known_sofa_host()
                if not host:
                    continue
                push_to_sofa(
                    host, SOFA_PUSH_PORT, token, "notification",
                    app=app, title=summary[:120], text=(body[:240] if cfg.get("show_body", True) else ""),
                )
        except Exception as exc:  # noqa: BLE001 - never let the watcher die
            print(f"notification watcher error: {exc}")
        finally:
            proc.kill()
        time.sleep(5)


class Handler(BaseHTTPRequestHandler):
    token: str = ""

    def _authorized(self) -> bool:
        expected = f"Bearer {Handler.token}"
        ok = self.headers.get("Authorization") == expected
        if ok:
            remember_sofa_host(self.client_address[0])
        return ok

    def _send_json(self, status: int, payload: dict):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if not self._authorized():
            self._send_json(401, {"error": "unauthorized"})
            return
        if self.path == "/status":
            self._send_json(200, {
                "online": True,
                "volumePercent": get_volume_percent(),
                "muted": is_muted(),
                "media": get_media(),
                "hostname": subprocess.run(["hostname"], capture_output=True, text=True).stdout.strip(),
            })
            return
        if self.path == "/shortcuts":
            _, _, labels, icons = load_shortcuts()
            self._send_json(200, [{"key": k, "label": v, "icon": icons.get(k, "terminal")} for k, v in labels.items()])
            return
        if self.path == "/lmstudio/status":
            self._send_json(200, {"loadedKeys": list_loaded_lmstudio_keys()})
            return
        self._send_json(404, {"error": "not found"})

    def do_POST(self):
        if self.path != "/command":
            self._send_json(404, {"error": "not found"})
            return
        if not self._authorized():
            self._send_json(401, {"error": "unauthorized"})
            return
        length = int(self.headers.get("Content-Length", 0))
        try:
            data = json.loads(self.rfile.read(length) or b"{}")
        except json.JSONDecodeError:
            self._send_json(400, {"error": "bad json"})
            return
        ok, message = handle_command(
            data.get("command", ""),
            int(data.get("intArg", 0)),
            data.get("stringArg", ""),
        )
        self._send_json(200 if ok else 500, {"ok": ok, "message": message})

    def log_message(self, format, *args):  # noqa: A002 - stdlib signature
        pass  # keep it quiet; run under systemd/journald if you want logs


def push_to_sofa(sofa_host: str, sofa_port: int, token: str, kind: str, **fields) -> bool:
    import urllib.request

    payload = json.dumps({"kind": kind, **fields}).encode()
    req = urllib.request.Request(
        f"http://{sofa_host}:{sofa_port}/push",
        data=payload,
        method="POST",
        headers={"Content-Type": "application/json", "Authorization": f"Bearer {token}"},
    )
    try:
        urllib.request.urlopen(req, timeout=3)
        return True
    except Exception as exc:  # noqa: BLE001 - best-effort push, never fatal
        print(f"push failed: {exc}")
        return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pair", action="store_true", help="generate/print the pairing token and exit")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    parser.add_argument("--push-media", action="store_true", help="one-shot: push current media to Sofa and exit")
    parser.add_argument("--push-message", default="", help="one-shot: show this text as a banner on Sofa (e.g. from a build script) and exit")
    parser.add_argument("--sofa-host", default="")
    parser.add_argument("--sofa-push-port", type=int, default=8766)
    args = parser.parse_args()

    token = load_or_create_token()

    if args.pair:
        print("Pairing token (enter this in Sofa > Settings > Laptop):")
        print(token)
        return

    if args.push_media:
        if not args.sofa_host:
            raise SystemExit("--push-media requires --sofa-host")
        push_to_sofa(args.sofa_host, args.sofa_push_port, token, "media", media=get_media())
        return

    if args.push_message:
        host = args.sofa_host or known_sofa_host()
        if not host:
            raise SystemExit("--push-message needs --sofa-host (or a saved host in the desktop GUI's connection settings)")
        if not push_to_sofa(host, args.sofa_push_port, token, "message", text=args.push_message):
            raise SystemExit(1)
        return

    Handler.token = token
    threading.Thread(target=media_push_loop, args=(token,), daemon=True).start()
    threading.Thread(target=notification_watch_loop, args=(token,), daemon=True).start()
    server = ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    print(f"Sofa laptop companion listening on :{args.port} (token in {TOKEN_FILE})")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
