#!/usr/bin/env python3
"""Sofa Shortcut Manager - a small desktop GUI with three pages:

Shortcuts page - manages Coding Mode's laptop-side shortcuts
(shortcuts.json) instead of hand-editing JSON. Two ways to add a tile:
  - App Shortcut: pick any installed application (via Gio.AppInfo, the same
    mechanism GNOME/KDE app launchers use) - name, command, and a guessed
    icon are filled in automatically.
  - Custom Tile: type a name and a shell command yourself; the icon is
    still guessed from keywords in the name/command.
Every shortcut gets an icon assigned from Sofa's fixed icon vocabulary
(see the Android app's CodingIcons.kt) - guessed automatically, editable
via the dropdown if the guess is wrong. Saves straight into
~/.config/sofa-laptop-companion/shortcuts.json, which
sofa_laptop_companion.py already reads on every request (no restart
needed) and now also serves over GET /shortcuts including the icon, so
Sofa's own "Add hotkey" picker on the Echo Show shows the right icon too.

Automation page - builds/edits/deletes Sofa's own automation rules
(trigger + one or more actions) from this laptop instead of tapping
through a picker on the Echo Show's touchscreen. Talks directly to Sofa
over the LAN via LaptopListenerService (network/laptop/
LaptopListenerService.kt), reusing the same pairing token already in the
daemon's own token file - set Sofa's IP once via the connection icon in
the header, no separate secret to manage.

Notifications page - per-app control over which of this laptop's desktop
notifications the daemon forwards to Sofa (writes notifications.json, which
the daemon re-reads on every notification; app names come from the ones it
has actually seen, kept in notification_apps.json).

Requires PyGObject + GTK4 + libadwaita (already present on a typical
GNOME/KDE/Hyprland-with-portals Linux desktop - this is an interactively
launched tool, not the always-running daemon, so it doesn't need to stay
stdlib-only the way sofa_laptop_companion.py does).

Usage:
    python3 sofa_shortcut_manager.py
"""
from __future__ import annotations

import json
import re
import shlex
import sys
import urllib.error
import urllib.request
from pathlib import Path

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Adw, Gio, Gtk  # noqa: E402

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sofa_laptop_companion as companion  # noqa: E402

CONFIG_DIR = companion.CONFIG_DIR
SHORTCUTS_FILE = companion.SHORTCUTS_FILE
GUI_CONFIG_FILE = CONFIG_DIR / "gui_config.json"
SOFA_PUSH_PORT = 8766  # LaptopListenerService.DEFAULT_PORT on the Android side

# Sofa's fixed icon vocabulary (see app/src/main/java/com/rusty/sofa/ui/coding/CodingIcons.kt) -
# any icon key outside this list just falls back to a generic "apps" tile on
# the Android side, so the picker only ever offers these.
SOFA_ICONS: list[str] = [
    "terminal", "code", "web", "folder", "apps", "chat", "music", "lock",
    "camera", "record", "clipboard", "emoji", "playlist", "git", "build",
    "test", "close", "refresh", "workspace", "play", "next", "previous",
    "volume_off", "volume_down", "volume_up", "mic_off", "brightness_down",
    "brightness_up", "power", "overview", "sidebar", "cheatsheet", "keyboard",
    "bar", "wallpaper", "dark_light", "overlay", "ocr", "lens", "translate",
    "color_picker",
]

# A representative icon-theme name per Sofa icon key, purely so the picker's
# preview looks like something recognizable - unrelated to what actually
# renders on the Echo Show (that's Sofa's own Material icon per key).
PREVIEW_ICON_NAMES: dict[str, str] = {
    "terminal": "utilities-terminal", "code": "text-editor", "web": "web-browser",
    "folder": "folder", "apps": "applications-other", "chat": "user-available",
    "music": "audio-x-generic", "lock": "system-lock-screen", "camera": "camera-photo",
    "record": "media-record", "clipboard": "edit-paste", "emoji": "face-smile",
    "playlist": "view-list-symbolic", "git": "folder-remote", "build": "applications-engineering",
    "test": "edit-find", "close": "window-close", "refresh": "view-refresh",
    "workspace": "view-grid-symbolic", "play": "media-playback-start",
    "next": "media-skip-forward", "previous": "media-skip-backward",
    "volume_off": "audio-volume-muted", "volume_down": "audio-volume-low",
    "volume_up": "audio-volume-high", "mic_off": "microphone-sensitivity-muted",
    "brightness_down": "display-brightness-low", "brightness_up": "display-brightness-high",
    "power": "system-shutdown", "overview": "view-grid-symbolic", "sidebar": "sidebar-show",
    "cheatsheet": "help-contents", "keyboard": "input-keyboard", "bar": "view-continuous-symbolic",
    "wallpaper": "preferences-desktop-wallpaper", "dark_light": "weather-clear-night",
    "overlay": "view-layers-symbolic", "ocr": "insert-text", "lens": "system-search",
    "translate": "accessories-dictionary", "color_picker": "gtk-color-picker",
}

# Ordered (specific -> generic) keyword -> icon-key rules, checked against
# the lowercased name + command + categories + icon-name of a shortcut.
# "Smart" here means keyword heuristics, not ML - good enough for launcher
# metadata, and fully transparent/overridable via the dropdown if it guesses
# wrong.
_KEYWORD_RULES: list[tuple[str, str]] = [
    ("terminal", "terminal"), ("console", "terminal"), ("kitty", "terminal"),
    ("alacritty", "terminal"), ("konsole", "terminal"),
    ("browser", "web"), ("chrome", "web"), ("firefox", "web"), ("chromium", "web"),
    ("vivaldi", "web"), ("brave", "web"),
    ("code", "code"), ("editor", "code"), ("ide", "code"),
    ("sublime", "code"), ("vim", "code"), ("emacs", "code"), ("pycharm", "code"),
    # Specific IDE names rather than a bare "studio" - that generic a
    # keyword would swallow "OBS Studio" too (found live testing this).
    ("android studio", "code"), ("intellij", "code"), ("webstorm", "code"),
    ("clion", "code"), ("rider", "code"), ("rubymine", "code"), ("goland", "code"),
    ("datagrip", "code"),
    ("nautilus", "folder"), ("dolphin", "folder"), ("thunar", "folder"),
    ("file manager", "folder"), ("files", "folder"),
    ("discord", "chat"), ("telegram", "chat"), ("signal", "chat"), ("slack", "chat"),
    ("thunderbird", "chat"), ("mail", "chat"), ("chat", "chat"), ("messag", "chat"),
    ("spotify", "music"), ("rhythmbox", "music"), ("music", "music"),
    ("lock", "lock"),
    ("gimp", "camera"), ("krita", "camera"), ("inkscape", "camera"),
    ("screenshot", "camera"), ("photo", "camera"), ("camera", "camera"),
    ("obs", "record"), ("record", "record"), ("capture", "record"),
    ("clipboard", "clipboard"),
    ("emoji", "emoji"),
    ("playlist", "playlist"),
    # Deliberately NOT matching bare "github"/"gitlab" - reverse-DNS app IDs
    # (io.github.<author>.<app>, io.gitlab.<author>.<app>) are the standard
    # Flatpak/AppImage naming convention and have nothing to do with the app
    # being a git client - found live: Easy Effects, Fan Control, and
    # Switcheroo all got misguessed as "git" purely from their icon ID.
    ("git", "git"), ("lazygit", "git"), ("gitkraken", "git"), ("gitg", "git"),
    ("build", "build"), ("compile", "build"),
    ("test", "test"),
    ("vlc", "play"), ("media player", "play"), ("video", "play"),
    ("volume", "volume_up"), ("pavucontrol", "volume_up"), ("audio", "volume_up"),
    ("mic", "mic_off"), ("microphone", "mic_off"),
    ("bright", "brightness_up"),
    ("power", "power"), ("shutdown", "power"),
    ("keyboard", "keyboard"),
    ("wallpaper", "wallpaper"),
    ("dark", "dark_light"), ("theme", "dark_light"),
    ("translate", "translate"), ("dictionary", "translate"),
    ("color", "color_picker"), ("palette", "color_picker"),
    ("calculator", "apps"),
]

_CATEGORY_RULES: list[tuple[str, str]] = [
    ("TerminalEmulator", "terminal"),
    ("WebBrowser", "web"),
    ("IDE", "code"), ("TextEditor", "code"), ("Development", "code"),
    ("FileManager", "folder"),
    # Deliberately NOT mapping the broad "Network" category to chat - it
    # covers VPNs, torrent clients, remote-desktop and LAN-transfer tools
    # too (found live: Proton VPN, qBittorrent, LocalSend, RustDesk all
    # got misguessed as "chat" this way) - only the specific messaging
    # categories below are reliably chat apps.
    ("InstantMessaging", "chat"), ("Chat", "chat"), ("Email", "chat"),
    ("Player", "music"), ("Audio", "music"),
    ("Video", "play"), ("AudioVideo", "play"),
    ("Photography", "camera"), ("Graphics", "camera"),
    ("Recorder", "record"),
    ("Calculator", "apps"),
]


def guess_icon(name: str, command: str, categories: str = "", icon_name: str = "") -> str:
    # Word-boundary matching, not plain substring - a naive `"obs" in haystack`
    # matches inside "obsidian" too (found live: Obsidian got guessed as
    # "record", meant for OBS Studio). \b treats non-alphanumeric runs
    # (including the spaces in multi-word keywords like "file manager") as
    # boundaries, so this still matches phrases correctly.
    haystack = f"{name} {command} {categories} {icon_name}".lower()
    for keyword, icon in _KEYWORD_RULES:
        if re.search(rf"\b{re.escape(keyword)}\b", haystack):
            return icon
    for category, icon in _CATEGORY_RULES:
        if re.search(rf"\b{re.escape(category.lower())}\b", haystack):
            return icon
    return "apps"


def slugify(name: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "_", name.strip().lower()).strip("_")
    return slug or "shortcut"


# ---------------------------------------------------------------------------
# Automation rule builder - talks to Sofa's own local HTTP listener
# (LaptopListenerService, network/laptop/LaptopListenerService.kt) over the
# LAN, using the same pairing token already sitting in the daemon's own
# token file. Mirrors app/src/main/java/com/rusty/sofa/automation/
# AutomationModels.kt's TriggerType/ActionType enums and Trigger/Action/
# AutomationRule shapes exactly - keep both in sync if either changes.
# ---------------------------------------------------------------------------

TRIGGER_TYPES: list[tuple[str, str]] = [
    ("TIME_OF_DAY", "At a specific time"),
    ("ENTER_SCHOOL_MODE", "Entering School Mode"),
    ("ENTER_TV_MODE", "Entering TV Mode"),
    ("ENTER_CODING_MODE", "Entering Coding Mode"),
    ("POMODORO_FINISHED", "A Pomodoro finishes"),
    ("STUDY_STARTED", "A study session starts"),
    ("STUDY_FINISHED", "A study session finishes"),
    ("WATCH_TIMER_FINISHED", "The watch timer finishes"),
    ("INACTIVITY", "Inactive for a while"),
    ("ASSIGNMENT_DUE_SOON", "An assignment is due soon"),
    ("MANUAL", "Manual only (run from Settings)"),
]
TRIGGER_LABELS = dict(TRIGGER_TYPES)

ROKU_KEYS: list[str] = [
    "Home", "Back", "Up", "Down", "Left", "Right", "Select", "Backspace",
    "Enter", "Play", "Rev", "Fwd", "VolumeUp", "VolumeDown", "VolumeMute",
    "Power", "Info",
]

SOFA_MODES: list[str] = ["HOME", "SCHOOL", "TV", "CODING"]

MUSIC_COMMANDS: list[str] = ["play_pause", "next", "previous"]

# Laptop commands usable from an automation rule - limited to the ones that
# work with zero or int-only args, since Action only carries stringParam
# (used here as the command name itself) + intParam (forwarded as intArg) -
# AutomationEngine.runAction() never threads a stringArg through
# LAPTOP_COMMAND, so RUN_SHORTCUT/OPEN_APP/LOAD_LM_MODEL etc (which need
# one) aren't offered here even though they exist on the Android side.
LAPTOP_COMMANDS: list[str] = [
    "LOCK", "SLEEP", "MUTE", "UNMUTE", "PLAY_PAUSE", "PREVIOUS", "NEXT",
    "VOLUME_UP", "VOLUME_DOWN", "SET_VOLUME", "OPEN_CALCULATOR",
]

# kind values: "none", "string_dropdown", "string_text", "int_percent",
# "timer" (intParam=minutes + stringParam=label), "laptop_command"
# (stringParam=command + optional intParam for SET_VOLUME).
ACTION_SPECS: dict[str, dict] = {
    "SWITCH_MODE": {"label": "Switch Sofa's mode", "kind": "string_dropdown", "choices": SOFA_MODES},
    "START_TIMER": {"label": "Start a timer", "kind": "timer"},
    "STOP_TIMER": {"label": "Stop the timer", "kind": "none"},
    "CHANGE_BRIGHTNESS": {"label": "Change screen brightness", "kind": "int_percent"},
    "CHANGE_VOLUME": {"label": "Change volume", "kind": "int_percent"},
    "ROKU_COMMAND": {"label": "Send a Roku remote key", "kind": "string_dropdown", "choices": ROKU_KEYS},
    "LAUNCH_ROKU_CHANNEL": {"label": "Launch a Roku channel (app ID)", "kind": "string_text", "placeholder": "e.g. 12"},
    "LAPTOP_COMMAND": {"label": "Send a laptop command", "kind": "laptop_command"},
    "SEND_LAPTOP_MESSAGE": {"label": "Notify the laptop", "kind": "string_text", "placeholder": "Message text"},
    "DISPLAY_MESSAGE": {"label": "Show a message on Sofa", "kind": "string_text", "placeholder": "Message text"},
    "NOTIFICATION": {"label": "Show a notification on Sofa", "kind": "string_text", "placeholder": "Message text"},
    "SMART_HOME_ACTION": {"label": "Activate a smart home scene", "kind": "string_text", "placeholder": "Scene name"},
    "MUSIC_CONTROL": {"label": "Control music playback", "kind": "string_dropdown", "choices": MUSIC_COMMANDS},
}
ACTION_TYPES: list[str] = list(ACTION_SPECS)


def load_gui_config() -> dict:
    if not GUI_CONFIG_FILE.exists():
        return {"sofa_host": ""}
    try:
        return json.loads(GUI_CONFIG_FILE.read_text())
    except json.JSONDecodeError:
        return {"sofa_host": ""}


def save_gui_config(data: dict) -> None:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    GUI_CONFIG_FILE.write_text(json.dumps(data, indent=2))


def sofa_token() -> str:
    """The daemon's own pairing token - the same value Rusty already copies
    into Sofa's Settings > Laptop, reused here rather than asking for a
    second secret."""
    return companion.load_or_create_token()


def _sofa_request(host: str, path: str, method: str = "GET", payload: dict | None = None) -> tuple[bool, object]:
    url = f"http://{host}:{SOFA_PUSH_PORT}{path}"
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request(url, data=data, method=method, headers={
        "Authorization": f"Bearer {sofa_token()}",
        "Content-Type": "application/json",
    })
    try:
        with urllib.request.urlopen(req, timeout=4) as resp:
            body = resp.read().decode()
            return True, (json.loads(body) if body else None)
    except urllib.error.HTTPError as exc:
        message = exc.read().decode(errors="replace")
        return False, message
    except (urllib.error.URLError, TimeoutError, ConnectionError) as exc:
        return False, str(exc)


def fetch_rules(host: str) -> tuple[bool, object]:
    return _sofa_request(host, "/automation/rules")


def save_rule(host: str, rule: dict) -> tuple[bool, object]:
    return _sofa_request(host, "/automation/rules", method="POST", payload=rule)


def delete_rule(host: str, rule_id: str) -> tuple[bool, object]:
    return _sofa_request(host, "/automation/rules/delete", method="POST", payload={"id": rule_id})


def load_config() -> dict:
    if not SHORTCUTS_FILE.exists():
        # Let the daemon create its own starter file with the real
        # DEFAULT_SHORTCUTS baked in, rather than re-deriving that here.
        companion.load_shortcuts()
    try:
        return json.loads(SHORTCUTS_FILE.read_text())
    except json.JSONDecodeError:
        return {"shortcuts": {}, "labels": {}, "icons": {}, "env": {}}


def save_config(data: dict) -> None:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    SHORTCUTS_FILE.write_text(json.dumps(data, indent=2))


def strip_exec_field_codes(exec_line: str) -> list[str]:
    """Drops desktop-entry field codes (%f, %U, %c, ...) - Sofa never passes Coding Mode tiles a file/URL argument."""
    cleaned = re.sub(r"%[a-zA-Z]", "", exec_line).strip()
    try:
        return shlex.split(cleaned)
    except ValueError:
        return cleaned.split()


class ShortcutRow(Gtk.ListBoxRow):
    def __init__(self, key: str, label: str, icon: str, on_edit, on_delete):
        super().__init__()
        box = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=12, margin_top=8, margin_bottom=8, margin_start=12, margin_end=12)
        icon_widget = Gtk.Image.new_from_icon_name(PREVIEW_ICON_NAMES.get(icon, "applications-other"))
        icon_widget.set_pixel_size(28)
        box.append(icon_widget)
        text_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, hexpand=True)
        text_box.append(Gtk.Label(label=label, xalign=0, css_classes=["heading"]))
        text_box.append(Gtk.Label(label=f"{key}  ·  {icon}", xalign=0, css_classes=["dim-label", "caption"]))
        box.append(text_box)
        edit_btn = Gtk.Button(icon_name="document-edit-symbolic", css_classes=["flat"])
        edit_btn.connect("clicked", lambda *_: on_edit(key))
        box.append(edit_btn)
        delete_btn = Gtk.Button(icon_name="user-trash-symbolic", css_classes=["flat"])
        delete_btn.connect("clicked", lambda *_: on_delete(key))
        box.append(delete_btn)
        self.set_child(box)


class AddShortcutDialog(Adw.Dialog):
    """Two modes - App Shortcut (browse installed apps) and Custom Tile (free-form command) - sharing one name/command/icon form."""

    def __init__(self, window: "MainWindow", existing_key: str | None = None):
        super().__init__(title="Edit Shortcut" if existing_key else "Add Shortcut", content_width=480, content_height=560)
        self.window = window
        self.existing_key = existing_key
        self.selected_icon = "apps"

        toolbar_view = Adw.ToolbarView()
        header = Adw.HeaderBar(show_end_title_buttons=False, show_start_title_buttons=False)
        cancel_btn = Gtk.Button(label="Cancel")
        cancel_btn.connect("clicked", lambda *_: self.close())
        header.pack_start(cancel_btn)
        self.save_btn = Gtk.Button(label="Save", css_classes=["suggested-action"])
        self.save_btn.connect("clicked", self._on_save)
        header.pack_end(self.save_btn)
        toolbar_view.add_top_bar(header)

        root = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=16, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)

        if existing_key is None:
            self.mode_stack = Gtk.StackSwitcher()
            self.stack = Gtk.Stack(transition_type=Gtk.StackTransitionType.CROSSFADE)
            self.mode_stack.set_stack(self.stack)
            root.append(self.mode_stack)

            self.app_search = Gtk.SearchEntry(placeholder_text="Search installed apps…")
            self.app_search.connect("search-changed", self._filter_apps)
            app_scroller = Gtk.ScrolledWindow(vexpand=True, min_content_height=220)
            self.app_list = Gtk.ListBox(css_classes=["boxed-list"], selection_mode=Gtk.SelectionMode.SINGLE)
            self.app_list.connect("row-selected", self._on_app_selected)
            app_scroller.set_child(self.app_list)
            app_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=8)
            app_box.append(self.app_search)
            app_box.append(app_scroller)
            self.stack.add_titled(app_box, "app", "App Shortcut")

            custom_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=4)
            custom_box.append(Gtk.Label(label="Enter a name and a command below.", xalign=0, css_classes=["dim-label"]))
            self.stack.add_titled(custom_box, "custom", "Custom Tile")

            root.append(self.stack)
            self._all_apps = self._load_apps()
            self._populate_apps(self._all_apps)

        form = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=8)
        self.name_entry = Adw.EntryRow(title="Name")
        self.name_entry.connect("changed", lambda *_: self._maybe_guess_icon())
        form.append(self.name_entry)
        self.command_entry = Adw.EntryRow(title="Command")
        self.command_entry.connect("changed", lambda *_: self._maybe_guess_icon())
        form.append(self.command_entry)

        icon_row = Adw.ComboRow(title="Icon")
        icon_model = Gtk.StringList.new(SOFA_ICONS)
        icon_row.set_model(icon_model)
        icon_row.connect("notify::selected", self._on_icon_row_changed)
        self.icon_row = icon_row
        form.append(icon_row)
        root.append(form)

        if existing_key:
            data = load_config()
            self.name_entry.set_text(data.get("labels", {}).get(existing_key, existing_key))
            self.command_entry.set_text(" ".join(data.get("shortcuts", {}).get(existing_key, [])))
            self._set_icon(data.get("icons", {}).get(existing_key, "apps"), user_chose=True)

        toolbar_view.set_content(root)
        self.set_child(toolbar_view)

    def _load_apps(self):
        apps = [a for a in Gio.AppInfo.get_all() if a.should_show()]
        apps.sort(key=lambda a: a.get_display_name().lower())
        return apps

    def _populate_apps(self, apps):
        child = self.app_list.get_first_child()
        while child:
            nxt = child.get_next_sibling()
            self.app_list.remove(child)
            child = nxt
        for app in apps:
            row = Adw.ActionRow(title=app.get_display_name(), subtitle=app.get_commandline() or "")
            icon = Gio.ThemedIcon.new("application-x-executable") if app.get_icon() is None else app.get_icon()
            image = Gtk.Image.new_from_gicon(icon)
            image.set_pixel_size(28)
            row.add_prefix(image)
            row.sofa_app_info = app  # type: ignore[attr-defined]
            self.app_list.append(row)

    def _filter_apps(self, entry: Gtk.SearchEntry):
        query = entry.get_text().lower()
        filtered = [a for a in self._all_apps if query in a.get_display_name().lower()]
        self._populate_apps(filtered)

    def _on_app_selected(self, _list, row):
        if row is None:
            return
        app: Gio.AppInfo = row.sofa_app_info
        self.name_entry.set_text(app.get_display_name())
        argv = strip_exec_field_codes(app.get_commandline() or "")
        self.command_entry.set_text(" ".join(argv))
        icon_obj = app.get_icon()
        icon_name = icon_obj.to_string() if icon_obj else ""
        guessed = guess_icon(app.get_display_name(), app.get_commandline() or "", app.get_categories() or "", icon_name)
        self._set_icon(guessed, user_chose=False)

    def _maybe_guess_icon(self):
        # Only auto-guess while the user hasn't manually overridden the
        # dropdown - once they touch it directly, typing more text in
        # name/command shouldn't silently yank their choice back.
        if getattr(self, "_icon_user_chosen", False):
            return
        guessed = guess_icon(self.name_entry.get_text(), self.command_entry.get_text())
        self._set_icon(guessed, user_chose=False)

    def _set_icon(self, icon: str, user_chose: bool):
        self.selected_icon = icon
        self._icon_user_chosen = user_chose
        try:
            index = SOFA_ICONS.index(icon)
        except ValueError:
            index = SOFA_ICONS.index("apps")
        self.icon_row.set_selected(index)

    def _on_icon_row_changed(self, row: Adw.ComboRow, _pspec):
        index = row.get_selected()
        if 0 <= index < len(SOFA_ICONS):
            self.selected_icon = SOFA_ICONS[index]
            self._icon_user_chosen = True

    def _on_save(self, _btn):
        name = self.name_entry.get_text().strip()
        command_text = self.command_entry.get_text().strip()
        if not name or not command_text:
            toast = Adw.Toast(title="Name and command are both required")
            self.window.toast_overlay.add_toast(toast)
            return
        argv = shlex.split(command_text)
        data = load_config()
        data.setdefault("shortcuts", {})
        data.setdefault("labels", {})
        data.setdefault("icons", {})

        key = self.existing_key
        if key is None:
            key = slugify(name)
            existing_keys = set(data["shortcuts"]) | set(companion.DEFAULT_SHORTCUTS)
            base_key = key
            n = 2
            while key in existing_keys:
                key = f"{base_key}_{n}"
                n += 1

        data["shortcuts"][key] = argv
        data["labels"][key] = name
        data["icons"][key] = self.selected_icon
        save_config(data)

        self.window.refresh_list()
        self.window.toast_overlay.add_toast(Adw.Toast(title=f"Saved “{name}”"))
        self.close()


class SofaHostDialog(Adw.Dialog):
    """One-time setup: where Sofa is on the LAN. The pairing token itself
    isn't editable here - it's read straight from the daemon's own token
    file, the same value already sitting in Sofa's Settings > Laptop."""

    def __init__(self, window: "MainWindow"):
        super().__init__(title="Sofa Connection", content_width=420, content_height=220)
        self.window = window

        toolbar_view = Adw.ToolbarView()
        header = Adw.HeaderBar(show_end_title_buttons=False, show_start_title_buttons=False)
        cancel_btn = Gtk.Button(label="Cancel")
        cancel_btn.connect("clicked", lambda *_: self.close())
        header.pack_start(cancel_btn)
        save_btn = Gtk.Button(label="Save", css_classes=["suggested-action"])
        save_btn.connect("clicked", self._on_save)
        header.pack_end(save_btn)
        toolbar_view.add_top_bar(header)

        root = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)
        root.append(Gtk.Label(
            label="The Echo Show's IP address on your LAN (Settings > Wifi on the device, or check your router).",
            wrap=True, xalign=0, css_classes=["dim-label"],
        ))
        self.host_entry = Adw.EntryRow(title="Sofa host / IP")
        self.host_entry.set_text(load_gui_config().get("sofa_host", ""))
        root.append(self.host_entry)
        self.status_label = Gtk.Label(label="", wrap=True, xalign=0, css_classes=["dim-label"])
        root.append(self.status_label)
        test_btn = Gtk.Button(label="Test connection")
        test_btn.connect("clicked", self._on_test)
        root.append(test_btn)

        toolbar_view.set_content(root)
        self.set_child(toolbar_view)

    def _on_test(self, _btn):
        host = self.host_entry.get_text().strip()
        if not host:
            self.status_label.set_text("Enter a host first.")
            return
        ok, result = fetch_rules(host)
        self.status_label.set_text(f"Connected - {len(result)} rules found." if ok else f"Failed: {result}")

    def _on_save(self, _btn):
        save_gui_config({"sofa_host": self.host_entry.get_text().strip()})
        self.window.refresh_rules()
        self.close()


class ActionEditorRow(Gtk.Box):
    """One action within the rule editor - a type dropdown plus whatever
    param widgets that type needs (see ACTION_SPECS), with a remove button."""

    def __init__(self, on_remove, action: dict | None = None):
        super().__init__(orientation=Gtk.Orientation.VERTICAL, spacing=6, css_classes=["card"], margin_top=4, margin_bottom=4)
        action = action or {"type": ACTION_TYPES[0], "stringParam": "", "intParam": 0}

        header = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=8, margin_top=8, margin_start=8, margin_end=8)
        self.type_combo = Gtk.DropDown.new_from_strings([ACTION_SPECS[t]["label"] for t in ACTION_TYPES])
        self.type_combo.set_hexpand(True)
        try:
            self.type_combo.set_selected(ACTION_TYPES.index(action["type"]))
        except ValueError:
            self.type_combo.set_selected(0)
        self.type_combo.connect("notify::selected", lambda *_: self._rebuild_params())
        header.append(self.type_combo)
        remove_btn = Gtk.Button(icon_name="user-trash-symbolic", css_classes=["flat"])
        remove_btn.connect("clicked", lambda *_: on_remove(self))
        header.append(remove_btn)
        self.append(header)

        self.params_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=6, margin_bottom=8, margin_start=8, margin_end=8)
        self.append(self.params_box)

        self._string_param = action.get("stringParam", "")
        self._int_param = action.get("intParam", 0)
        self._label_param = ""  # START_TIMER's label lives in stringParam too, split out for its own entry
        self._rebuild_params()

    def _current_type(self) -> str:
        return ACTION_TYPES[self.type_combo.get_selected()]

    def _clear_params(self):
        child = self.params_box.get_first_child()
        while child:
            nxt = child.get_next_sibling()
            self.params_box.remove(child)
            child = nxt

    def _rebuild_params(self):
        self._clear_params()
        spec = ACTION_SPECS[self._current_type()]
        kind = spec["kind"]

        if kind == "none":
            return

        if kind == "string_dropdown":
            choices = spec["choices"]
            dropdown = Gtk.DropDown.new_from_strings(choices)
            if self._string_param in choices:
                dropdown.set_selected(choices.index(self._string_param))
            dropdown.connect("notify::selected", lambda dd, *_: setattr(self, "_string_param", choices[dd.get_selected()]))
            self.params_box.append(dropdown)
            return

        if kind == "string_text":
            entry = Gtk.Entry(text=self._string_param, placeholder_text=spec.get("placeholder", ""))
            entry.connect("changed", lambda e: setattr(self, "_string_param", e.get_text()))
            self.params_box.append(entry)
            return

        if kind == "int_percent":
            adjustment = Gtk.Adjustment(value=self._int_param or 50, lower=0, upper=100, step_increment=5)
            scale = Gtk.Scale(orientation=Gtk.Orientation.HORIZONTAL, adjustment=adjustment, digits=0, draw_value=True, hexpand=True)
            scale.connect("value-changed", lambda s: setattr(self, "_int_param", int(s.get_value())))
            self.params_box.append(Gtk.Label(label="Percent", xalign=0, css_classes=["dim-label", "caption"]))
            self.params_box.append(scale)
            return

        if kind == "timer":
            minutes_adj = Gtk.Adjustment(value=self._int_param or 25, lower=1, upper=180, step_increment=1)
            minutes_spin = Gtk.SpinButton(adjustment=minutes_adj, climb_rate=1, digits=0)
            minutes_spin.connect("value-changed", lambda s: setattr(self, "_int_param", int(s.get_value())))
            self.params_box.append(Gtk.Label(label="Minutes", xalign=0, css_classes=["dim-label", "caption"]))
            self.params_box.append(minutes_spin)
            label_entry = Gtk.Entry(text=self._string_param, placeholder_text="Timer label (optional)")
            label_entry.connect("changed", lambda e: setattr(self, "_string_param", e.get_text()))
            self.params_box.append(label_entry)
            return

        if kind == "laptop_command":
            dropdown = Gtk.DropDown.new_from_strings(LAPTOP_COMMANDS)
            if self._string_param in LAPTOP_COMMANDS:
                dropdown.set_selected(LAPTOP_COMMANDS.index(self._string_param))
            dropdown.connect("notify::selected", lambda dd, *_: setattr(self, "_string_param", LAPTOP_COMMANDS[dd.get_selected()]))
            self.params_box.append(dropdown)
            int_adj = Gtk.Adjustment(value=self._int_param, lower=0, upper=100, step_increment=5)
            int_spin = Gtk.SpinButton(adjustment=int_adj, climb_rate=1, digits=0)
            int_spin.connect("value-changed", lambda s: setattr(self, "_int_param", int(s.get_value())))
            self.params_box.append(Gtk.Label(label="Value (only used by Set Volume)", xalign=0, css_classes=["dim-label", "caption"]))
            self.params_box.append(int_spin)
            return

    def to_action(self) -> dict:
        return {"type": self._current_type(), "stringParam": self._string_param, "intParam": self._int_param}


class AutomationRuleRow(Gtk.ListBoxRow):
    def __init__(self, rule: dict, on_edit, on_delete, on_toggle):
        super().__init__()
        box = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=12, margin_top=8, margin_bottom=8, margin_start=12, margin_end=12)
        text_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, hexpand=True)
        text_box.append(Gtk.Label(label=rule.get("name", rule.get("id", "")), xalign=0, css_classes=["heading"]))
        trigger_label = TRIGGER_LABELS.get(rule.get("trigger", {}).get("type", ""), "?")
        action_labels = ", ".join(ACTION_SPECS.get(a.get("type", ""), {}).get("label", a.get("type", "?")) for a in rule.get("actions", []))
        text_box.append(Gtk.Label(label=f"{trigger_label} → {action_labels or '(no actions)'}", xalign=0, css_classes=["dim-label", "caption"], wrap=True))
        box.append(text_box)
        switch = Gtk.Switch(active=rule.get("enabled", True), valign=Gtk.Align.CENTER)
        switch.connect("state-set", lambda _s, state: on_toggle(rule, state) or False)
        box.append(switch)
        edit_btn = Gtk.Button(icon_name="document-edit-symbolic", css_classes=["flat"], valign=Gtk.Align.CENTER)
        edit_btn.connect("clicked", lambda *_: on_edit(rule))
        box.append(edit_btn)
        delete_btn = Gtk.Button(icon_name="user-trash-symbolic", css_classes=["flat"], valign=Gtk.Align.CENTER)
        delete_btn.connect("clicked", lambda *_: on_delete(rule))
        box.append(delete_btn)
        self.set_child(box)


class AddRuleDialog(Adw.Dialog):
    def __init__(self, window: "MainWindow", existing: dict | None = None):
        super().__init__(title="Edit Automation" if existing else "New Automation", content_width=520, content_height=640)
        self.window = window
        self.existing = existing
        self.action_rows: list[ActionEditorRow] = []

        toolbar_view = Adw.ToolbarView()
        header = Adw.HeaderBar(show_end_title_buttons=False, show_start_title_buttons=False)
        cancel_btn = Gtk.Button(label="Cancel")
        cancel_btn.connect("clicked", lambda *_: self.close())
        header.pack_start(cancel_btn)
        self.save_btn = Gtk.Button(label="Save", css_classes=["suggested-action"])
        self.save_btn.connect("clicked", self._on_save)
        header.pack_end(self.save_btn)
        toolbar_view.add_top_bar(header)

        scroller = Gtk.ScrolledWindow(vexpand=True)
        root = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=16, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)

        self.name_entry = Adw.EntryRow(title="Name")
        self.name_entry.set_text(existing.get("name", "") if existing else "")
        root.append(self.name_entry)

        trigger_names = [label for _, label in TRIGGER_TYPES]
        self.trigger_combo = Gtk.DropDown.new_from_strings(trigger_names)
        trigger_ids = [t for t, _ in TRIGGER_TYPES]
        existing_trigger = existing.get("trigger", {}).get("type") if existing else None
        if existing_trigger in trigger_ids:
            self.trigger_combo.set_selected(trigger_ids.index(existing_trigger))
        self.trigger_combo.connect("notify::selected", lambda *_: self._update_time_visibility())
        trigger_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=4)
        trigger_box.append(Gtk.Label(label="When", xalign=0, css_classes=["dim-label", "caption"]))
        trigger_box.append(self.trigger_combo)
        root.append(trigger_box)

        existing_minute = existing.get("trigger", {}).get("minuteOfDay") if existing else None
        existing_minute = existing_minute if existing_minute is not None else 8 * 60
        self.time_box = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=8)
        hour_adj = Gtk.Adjustment(value=existing_minute // 60, lower=0, upper=23, step_increment=1)
        self.hour_spin = Gtk.SpinButton(adjustment=hour_adj, climb_rate=1, digits=0)
        minute_adj = Gtk.Adjustment(value=existing_minute % 60, lower=0, upper=59, step_increment=5)
        self.minute_spin = Gtk.SpinButton(adjustment=minute_adj, climb_rate=1, digits=0)
        self.time_box.append(Gtk.Label(label="Hour"))
        self.time_box.append(self.hour_spin)
        self.time_box.append(Gtk.Label(label="Minute"))
        self.time_box.append(self.minute_spin)
        root.append(self.time_box)
        self._update_time_visibility()

        root.append(Gtk.Separator())
        actions_header = Gtk.Box(orientation=Gtk.Orientation.HORIZONTAL, spacing=8)
        actions_header.append(Gtk.Label(label="Actions", xalign=0, css_classes=["heading"], hexpand=True))
        add_action_btn = Gtk.Button(icon_name="list-add-symbolic", tooltip_text="Add action")
        add_action_btn.connect("clicked", lambda *_: self._add_action_row())
        actions_header.append(add_action_btn)
        root.append(actions_header)

        self.actions_box = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=4)
        root.append(self.actions_box)

        if existing and existing.get("actions"):
            for action in existing["actions"]:
                self._add_action_row(action)
        else:
            self._add_action_row()

        scroller.set_child(root)
        toolbar_view.set_content(scroller)
        self.set_child(toolbar_view)

    def _update_time_visibility(self):
        trigger_ids = [t for t, _ in TRIGGER_TYPES]
        self.time_box.set_visible(trigger_ids[self.trigger_combo.get_selected()] == "TIME_OF_DAY")

    def _add_action_row(self, action: dict | None = None):
        row = ActionEditorRow(self._remove_action_row, action)
        self.action_rows.append(row)
        self.actions_box.append(row)

    def _remove_action_row(self, row: ActionEditorRow):
        if len(self.action_rows) <= 1:
            return  # a rule needs at least one action
        self.action_rows.remove(row)
        self.actions_box.remove(row)

    def _on_save(self, _btn):
        name = self.name_entry.get_text().strip()
        if not name:
            self.window.toast_overlay.add_toast(Adw.Toast(title="Name is required"))
            return
        host = load_gui_config().get("sofa_host", "").strip()
        if not host:
            self.window.toast_overlay.add_toast(Adw.Toast(title="Set Sofa's host first (gear icon)"))
            return

        trigger_ids = [t for t, _ in TRIGGER_TYPES]
        trigger_type = trigger_ids[self.trigger_combo.get_selected()]
        minute_of_day = None
        if trigger_type == "TIME_OF_DAY":
            minute_of_day = int(self.hour_spin.get_value()) * 60 + int(self.minute_spin.get_value())

        rule_id = self.existing["id"] if self.existing else f"custom_{slugify(name)}_{id(self) % 10000}"
        rule = {
            "id": rule_id,
            "name": name,
            "enabled": self.existing.get("enabled", True) if self.existing else True,
            "trigger": {"type": trigger_type, "minuteOfDay": minute_of_day},
            "actions": [row.to_action() for row in self.action_rows],
        }

        self.save_btn.set_sensitive(False)
        ok, result = save_rule(host, rule)
        self.save_btn.set_sensitive(True)
        if not ok:
            self.window.toast_overlay.add_toast(Adw.Toast(title=f"Save failed: {result}"))
            return
        self.window.refresh_rules()
        self.window.toast_overlay.add_toast(Adw.Toast(title=f"Saved “{name}”"))
        self.close()


class MainWindow(Adw.ApplicationWindow):
    def __init__(self, app: Adw.Application):
        super().__init__(application=app, title="Sofa Shortcuts", default_width=560, default_height=680)

        self.stack = Gtk.Stack(transition_type=Gtk.StackTransitionType.CROSSFADE)
        switcher = Gtk.StackSwitcher(stack=self.stack)

        toolbar_view = Adw.ToolbarView()
        header = Adw.HeaderBar(title_widget=switcher)
        self.add_btn = Gtk.Button(icon_name="list-add-symbolic", tooltip_text="Add shortcut")
        self.add_btn.connect("clicked", self._on_add_clicked)
        header.pack_end(self.add_btn)
        host_btn = Gtk.Button(icon_name="network-wired-symbolic", tooltip_text="Sofa connection")
        host_btn.connect("clicked", lambda *_: SofaHostDialog(self).present(self))
        header.pack_end(host_btn)
        toolbar_view.add_top_bar(header)

        self.toast_overlay = Adw.ToastOverlay()

        # --- Shortcuts page (unchanged) ---
        shortcuts_page = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)
        shortcuts_page.append(Gtk.Label(
            label="Custom shortcuts you add here run on this laptop when tapped from Sofa's Coding Mode grid on the Echo Show. "
                  "After adding one, use \"Add hotkey\" in Sofa's Settings > Coding to place it on the grid.",
            wrap=True, xalign=0, css_classes=["dim-label"],
        ))
        shortcuts_scroller = Gtk.ScrolledWindow(vexpand=True)
        self.list_box = Gtk.ListBox(css_classes=["boxed-list"], selection_mode=Gtk.SelectionMode.NONE)
        shortcuts_scroller.set_child(self.list_box)
        shortcuts_page.append(shortcuts_scroller)
        self.stack.add_titled(shortcuts_page, "shortcuts", "Shortcuts")

        # --- Automation page (new) ---
        automation_page = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)
        automation_page.append(Gtk.Label(
            label="Rules that run on Sofa itself (mode switches, timers, brightness, Roku, laptop commands...). "
                  "Set Sofa's LAN address once via the connection icon above, then build/edit rules here instead "
                  "of tapping through them on the Echo Show.",
            wrap=True, xalign=0, css_classes=["dim-label"],
        ))
        automation_scroller = Gtk.ScrolledWindow(vexpand=True)
        self.rules_box = Gtk.ListBox(css_classes=["boxed-list"], selection_mode=Gtk.SelectionMode.NONE)
        automation_scroller.set_child(self.rules_box)
        automation_page.append(automation_scroller)
        self.stack.add_titled(automation_page, "automation", "Automation")

        # --- Notifications page ---
        notif_page = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)
        notif_page.append(Gtk.Label(
            label="Choose which of this laptop's desktop notifications are forwarded to Sofa's Home card, banner and "
                  "Ambient screen. Changes apply to the next notification - no restart needed.",
            wrap=True, xalign=0, css_classes=["dim-label"],
        ))
        notif_scroller = Gtk.ScrolledWindow(vexpand=True)
        notif_content = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=18)

        general_group = Adw.PreferencesGroup()
        self.notif_enabled = Adw.SwitchRow(title="Forward laptop notifications to Sofa")
        self.notif_enabled.connect("notify::active", lambda r, _p: self._save_notif(lambda c: c.__setitem__("enabled", r.get_active())))
        general_group.add(self.notif_enabled)
        self.notif_body = Adw.SwitchRow(title="Include the message text", subtitle="Off sends just the title and app name")
        self.notif_body.connect("notify::active", lambda r, _p: self._save_notif(lambda c: c.__setitem__("show_body", r.get_active())))
        general_group.add(self.notif_body)
        self.notif_mode = Adw.ComboRow(title="Which apps")
        self.notif_mode.set_model(Gtk.StringList.new(["All apps except the ones switched off", "Only the apps switched on"]))
        self.notif_mode.connect("notify::selected", lambda *_: self._on_notif_mode_changed())
        general_group.add(self.notif_mode)
        notif_content.append(general_group)

        self.apps_group = Adw.PreferencesGroup(title="Apps")
        self._app_rows: list[Adw.SwitchRow] = []
        notif_content.append(self.apps_group)

        add_group = Adw.PreferencesGroup()
        self.add_app_entry = Adw.EntryRow(title="Add an app by name", show_apply_button=True)
        self.add_app_entry.connect("apply", self._on_add_app)
        add_group.add(self.add_app_entry)
        notif_content.append(add_group)

        notif_scroller.set_child(notif_content)
        notif_page.append(notif_scroller)
        self.stack.add_titled(notif_page, "notifications", "Notifications")
        self._notif_loading = False

        self.stack.connect("notify::visible-child-name", lambda *_: self._on_page_changed())

        self.toast_overlay.set_child(self.stack)
        toolbar_view.set_content(self.toast_overlay)
        self.set_content(toolbar_view)

        self.refresh_list()

    def _on_page_changed(self):
        page = self.stack.get_visible_child_name()
        self.add_btn.set_tooltip_text("Add shortcut" if page == "shortcuts" else "New automation")
        self.add_btn.set_icon_name("list-add-symbolic")
        # The + button means "add shortcut" / "new automation" - it has no
        # meaning on the Notifications page (that page adds apps inline).
        self.add_btn.set_visible(page != "notifications")
        if page == "automation":
            self.refresh_rules()
        elif page == "notifications":
            self.refresh_notifications()

    def _on_add_clicked(self, _btn):
        if self.stack.get_visible_child_name() == "automation":
            if not load_gui_config().get("sofa_host", "").strip():
                self.toast_overlay.add_toast(Adw.Toast(title="Set Sofa's host first (connection icon)"))
                return
            AddRuleDialog(self).present(self)
        else:
            AddShortcutDialog(self).present(self)

    # --- Shortcuts page ---

    def refresh_list(self):
        child = self.list_box.get_first_child()
        while child:
            nxt = child.get_next_sibling()
            self.list_box.remove(child)
            child = nxt

        data = load_config()
        labels = data.get("labels", {})
        icons = data.get("icons", {})
        shortcuts = data.get("shortcuts", {})
        # Only shortcuts NOT already among Sofa's 39+ baked-in defaults are
        # "yours" to manage here - the built-ins already have correct icons
        # and tiles on the Android side, and editing their underlying
        # command is a power-user move better done by hand in shortcuts.json.
        custom_keys = [k for k in shortcuts if k not in companion.DEFAULT_SHORTCUTS]
        if not custom_keys:
            placeholder = Gtk.Label(
                label="No custom shortcuts yet - tap + to add an app or a custom command.",
                wrap=True, margin_top=24, margin_bottom=24, css_classes=["dim-label"],
            )
            self.list_box.append(placeholder)
            return
        for key in sorted(custom_keys, key=lambda k: labels.get(k, k).lower()):
            row = ShortcutRow(key, labels.get(key, key), icons.get(key, "apps"), self._edit_shortcut, self._delete_shortcut)
            self.list_box.append(row)

    def _edit_shortcut(self, key: str):
        AddShortcutDialog(self, existing_key=key).present(self)

    def _delete_shortcut(self, key: str):
        data = load_config()
        label = data.get("labels", {}).get(key, key)
        data.get("shortcuts", {}).pop(key, None)
        data.get("labels", {}).pop(key, None)
        data.get("icons", {}).pop(key, None)
        save_config(data)
        self.refresh_list()
        self.toast_overlay.add_toast(Adw.Toast(title=f"Deleted “{label}”"))

    # --- Notifications page ---

    @staticmethod
    def _app_forwarded(name: str, cfg: dict) -> bool:
        lower = name.lower()
        if cfg.get("mode") == "allowlist":
            return lower in {a.lower() for a in cfg.get("allow", [])}
        return lower not in {a.lower() for a in cfg.get("block", [])}

    def _save_notif(self, mutate) -> None:
        if self._notif_loading:
            return
        cfg = companion.load_notification_config()
        mutate(cfg)
        CONFIG_DIR.mkdir(parents=True, exist_ok=True)
        companion.NOTIFICATIONS_FILE.write_text(json.dumps(cfg, indent=2))

    def _on_notif_mode_changed(self) -> None:
        if self._notif_loading:
            return
        allowlist = self.notif_mode.get_selected() == 1
        self._save_notif(lambda c: c.__setitem__("mode", "allowlist" if allowlist else "all"))
        # A switch means "forwarded" either way, but which list backs it just
        # changed, so re-read every row from the saved config.
        self.refresh_notifications()

    def _on_app_toggled(self, name: str, forwarded: bool) -> None:
        def mutate(cfg: dict) -> None:
            key = "allow" if cfg.get("mode") == "allowlist" else "block"
            names = [a for a in cfg.get(key, []) if a.lower() != name.lower()]
            # allowlist: on = listed; blocklist: off = listed.
            listed = forwarded if key == "allow" else not forwarded
            if listed:
                names.append(name)
            cfg[key] = names
        self._save_notif(mutate)

    def _on_add_app(self, entry) -> None:
        name = entry.get_text().strip()
        if name:
            companion.record_seen_notification_app(name)
            entry.set_text("")
            self.refresh_notifications()

    def refresh_notifications(self) -> None:
        self._notif_loading = True
        try:
            cfg = companion.load_notification_config()
            self.notif_enabled.set_active(bool(cfg.get("enabled", True)))
            self.notif_body.set_active(bool(cfg.get("show_body", True)))
            self.notif_mode.set_selected(1 if cfg.get("mode") == "allowlist" else 0)

            for row in self._app_rows:
                self.apps_group.remove(row)
            self._app_rows = []

            merged: dict[str, str] = {}
            for name in [*companion.load_seen_notification_apps(), *cfg.get("block", []), *cfg.get("allow", [])]:
                merged.setdefault(name.lower(), name)
            for name in sorted(merged.values(), key=str.lower):
                row = Adw.SwitchRow(title=name)
                row.set_active(self._app_forwarded(name, cfg))
                row.connect("notify::active", lambda r, _p, n=name: self._on_app_toggled(n, r.get_active()))
                self.apps_group.add(row)
                self._app_rows.append(row)
            self.apps_group.set_description(
                "" if self._app_rows else
                "No app has sent a notification since the daemon started watching - they'll appear here as they do, or add one by name below."
            )
        finally:
            self._notif_loading = False

    # --- Automation page ---

    def refresh_rules(self):
        child = self.rules_box.get_first_child()
        while child:
            nxt = child.get_next_sibling()
            self.rules_box.remove(child)
            child = nxt

        host = load_gui_config().get("sofa_host", "").strip()
        if not host:
            self.rules_box.append(Gtk.Label(
                label="Set Sofa's LAN address via the connection icon above to manage automation rules.",
                wrap=True, margin_top=24, margin_bottom=24, css_classes=["dim-label"],
            ))
            return

        ok, result = fetch_rules(host)
        if not ok:
            self.rules_box.append(Gtk.Label(
                label=f"Couldn't reach Sofa at {host}: {result}",
                wrap=True, margin_top=24, margin_bottom=24, css_classes=["dim-label"],
            ))
            return
        rules = result or []
        if not rules:
            self.rules_box.append(Gtk.Label(
                label="No automation rules yet - tap + to build one.",
                wrap=True, margin_top=24, margin_bottom=24, css_classes=["dim-label"],
            ))
            return
        for rule in sorted(rules, key=lambda r: r.get("name", "").lower()):
            row = AutomationRuleRow(rule, self._edit_rule, self._delete_rule, self._toggle_rule)
            self.rules_box.append(row)

    def _edit_rule(self, rule: dict):
        AddRuleDialog(self, existing=rule).present(self)

    def _delete_rule(self, rule: dict):
        host = load_gui_config().get("sofa_host", "").strip()
        ok, result = delete_rule(host, rule["id"])
        if not ok:
            self.toast_overlay.add_toast(Adw.Toast(title=f"Delete failed: {result}"))
            return
        self.refresh_rules()
        self.toast_overlay.add_toast(Adw.Toast(title=f"Deleted “{rule.get('name', rule['id'])}”"))

    def _toggle_rule(self, rule: dict, enabled: bool):
        host = load_gui_config().get("sofa_host", "").strip()
        updated = {**rule, "enabled": enabled}
        ok, result = save_rule(host, updated)
        if not ok:
            self.toast_overlay.add_toast(Adw.Toast(title=f"Update failed: {result}"))


class SofaShortcutManagerApp(Adw.Application):
    def __init__(self):
        super().__init__(application_id="com.rusty.sofa.ShortcutManager")

    def do_activate(self):
        win = self.props.active_window or MainWindow(self)
        win.present()


if __name__ == "__main__":
    app = SofaShortcutManagerApp()
    app.run(sys.argv)
