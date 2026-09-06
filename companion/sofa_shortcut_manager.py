#!/usr/bin/env python3
"""Sofa Shortcut Manager - a small desktop GUI for managing Coding Mode's
laptop-side shortcuts (shortcuts.json), instead of hand-editing JSON.

Two ways to add a tile:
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
from pathlib import Path

import gi

gi.require_version("Gtk", "4.0")
gi.require_version("Adw", "1")
from gi.repository import Adw, Gio, Gtk  # noqa: E402

sys.path.insert(0, str(Path(__file__).resolve().parent))
import sofa_laptop_companion as companion  # noqa: E402

CONFIG_DIR = companion.CONFIG_DIR
SHORTCUTS_FILE = companion.SHORTCUTS_FILE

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


class MainWindow(Adw.ApplicationWindow):
    def __init__(self, app: Adw.Application):
        super().__init__(application=app, title="Sofa Shortcuts", default_width=520, default_height=640)

        toolbar_view = Adw.ToolbarView()
        header = Adw.HeaderBar()
        add_btn = Gtk.Button(icon_name="list-add-symbolic", tooltip_text="Add shortcut")
        add_btn.connect("clicked", self._on_add_clicked)
        header.pack_end(add_btn)
        toolbar_view.add_top_bar(header)

        self.toast_overlay = Adw.ToastOverlay()

        content = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=12, margin_top=16, margin_bottom=16, margin_start=16, margin_end=16)
        content.append(Gtk.Label(
            label="Custom shortcuts you add here run on this laptop when tapped from Sofa's Coding Mode grid on the Echo Show. "
                  "After adding one, use \"Add hotkey\" in Sofa's Settings > Coding to place it on the grid.",
            wrap=True, xalign=0, css_classes=["dim-label"],
        ))
        scroller = Gtk.ScrolledWindow(vexpand=True)
        self.list_box = Gtk.ListBox(css_classes=["boxed-list"], selection_mode=Gtk.SelectionMode.NONE)
        scroller.set_child(self.list_box)
        content.append(scroller)

        self.toast_overlay.set_child(content)
        toolbar_view.set_content(self.toast_overlay)
        self.set_content(toolbar_view)

        self.refresh_list()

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

    def _on_add_clicked(self, _btn):
        AddShortcutDialog(self).present(self)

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


class SofaShortcutManagerApp(Adw.Application):
    def __init__(self):
        super().__init__(application_id="com.rusty.sofa.ShortcutManager")

    def do_activate(self):
        win = self.props.active_window or MainWindow(self)
        win.present()


if __name__ == "__main__":
    app = SofaShortcutManagerApp()
    app.run(sys.argv)
