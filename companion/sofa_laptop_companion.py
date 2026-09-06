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
import secrets
import subprocess
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

CONFIG_DIR = Path.home() / ".config" / "sofa-laptop-companion"
TOKEN_FILE = CONFIG_DIR / "token"
DEFAULT_PORT = 8765


def run(cmd: list[str]) -> tuple[bool, str]:
    try:
        result = subprocess.run(cmd, capture_output=True, text=True, timeout=5)
        return result.returncode == 0, (result.stdout or result.stderr).strip()
    except FileNotFoundError:
        return False, f"{cmd[0]} not installed"
    except subprocess.TimeoutExpired:
        return False, "timed out"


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
    return False, f"unknown command: {command}"


def load_or_create_token() -> str:
    CONFIG_DIR.mkdir(parents=True, exist_ok=True)
    if TOKEN_FILE.exists():
        return TOKEN_FILE.read_text().strip()
    token = secrets.token_urlsafe(24)
    TOKEN_FILE.write_text(token)
    TOKEN_FILE.chmod(0o600)
    return token


class Handler(BaseHTTPRequestHandler):
    token: str = ""

    def _authorized(self) -> bool:
        expected = f"Bearer {Handler.token}"
        return self.headers.get("Authorization") == expected

    def _send_json(self, status: int, payload: dict):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path != "/status":
            self._send_json(404, {"error": "not found"})
            return
        if not self._authorized():
            self._send_json(401, {"error": "unauthorized"})
            return
        self._send_json(200, {
            "online": True,
            "volumePercent": get_volume_percent(),
            "muted": is_muted(),
            "media": get_media(),
            "hostname": subprocess.run(["hostname"], capture_output=True, text=True).stdout.strip(),
        })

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


def push_to_sofa(sofa_host: str, sofa_port: int, token: str, kind: str, **fields):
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
    except Exception as exc:  # noqa: BLE001 - best-effort push, never fatal
        print(f"push failed: {exc}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--pair", action="store_true", help="generate/print the pairing token and exit")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    parser.add_argument("--push-media", action="store_true", help="one-shot: push current media to Sofa and exit")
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

    Handler.token = token
    server = ThreadingHTTPServer(("0.0.0.0", args.port), Handler)
    print(f"Sofa laptop companion listening on :{args.port} (token in {TOKEN_FILE})")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
