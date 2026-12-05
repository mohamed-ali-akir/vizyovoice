"""VizyoVoice speech server: turns French text into speech with Piper, for the projector.

Runs on the family PC next to Ollama. The projector sends ``POST /speak`` with ``{"text": "..."}`` and gets a WAV
back; ``GET /health`` answers ``ok``. Standard library only.

One Piper process stays loaded (``--json-input``): each request costs about 0.1 s instead of reloading the model.
Only private-network clients are served, texts are capped, and requests are handled one at a time.

Usage: pythonw voice_server.py [--piper DIR] [--port 5002]
"""

from __future__ import annotations

import argparse
import ipaddress
import json
import logging
import subprocess
import tempfile
import threading
import uuid
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

DEFAULT_PIPER_DIR = Path.home() / "VizyoVoice" / "piper"
DEFAULT_PORT = 5002
MAX_TEXT = 500
MAX_BODY = 4 * 1024
SYNTHESIS_TIMEOUT_S = 20

log = logging.getLogger("vizyo-voice")


def is_private(host: str) -> bool:
    """Loopback, RFC 1918 and IPv6 unique-local or link-local addresses only."""
    try:
        address = ipaddress.ip_address(host)
    except ValueError:
        return False
    if isinstance(address, ipaddress.IPv6Address) and address.ipv4_mapped:
        address = address.ipv4_mapped
    return address.is_loopback or address.is_private or address.is_link_local


def clean_text(raw: object) -> str | None:
    """The text to say: a non-blank string, whitespace collapsed, at most MAX_TEXT characters."""
    if not isinstance(raw, str):
        return None
    text = " ".join(raw.split())
    if not text or len(text) > MAX_TEXT:
        return None
    return text


class Piper:
    """A long-lived Piper process fed one JSON line per sentence."""

    def __init__(self, piper_dir: Path) -> None:
        self.exe = piper_dir / "piper" / "piper.exe"
        self.model = piper_dir / "fr_FR-siwis-medium.onnx"
        self.out_dir = Path(tempfile.mkdtemp(prefix="vizyo-voice-"))
        self.lock = threading.Lock()
        self.process: subprocess.Popen[str] | None = None

    def _start(self) -> subprocess.Popen[str]:
        if self.process is None or self.process.poll() is not None:
            self.process = subprocess.Popen(
                [str(self.exe), "--model", str(self.model), "--json-input", "--quiet"],
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.DEVNULL,
                text=True,
                encoding="utf-8",
                creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0),
            )
        return self.process

    def say(self, text: str) -> bytes | None:
        with self.lock:
            target = self.out_dir / f"{uuid.uuid4().hex}.wav"
            process = self._start()
            result: list[str] = []

            def read_line() -> None:
                assert process.stdout is not None
                result.append(process.stdout.readline())

            try:
                assert process.stdin is not None
                process.stdin.write(json.dumps({"text": text, "output_file": str(target)}, ensure_ascii=False) + "\n")
                process.stdin.flush()
                reader = threading.Thread(target=read_line, daemon=True)
                reader.start()
                reader.join(SYNTHESIS_TIMEOUT_S)
                if reader.is_alive() or not target.exists():
                    log.warning("Piper did not answer: restarting it")
                    process.kill()
                    self.process = None
                    return None
                return target.read_bytes()
            except OSError:
                log.exception("Piper failed")
                self.process = None
                return None
            finally:
                target.unlink(missing_ok=True)


def make_handler(piper: Piper) -> type[BaseHTTPRequestHandler]:
    class Handler(BaseHTTPRequestHandler):
        server_version = "VizyoVoice/1"

        def log_message(self, format: str, *args: object) -> None:  # noqa: A002 - signature from the base class
            log.info("%s %s", self.client_address[0], format % args)

        def _refuse(self, status: int, message: str) -> None:
            body = json.dumps({"error": message}).encode()
            self.send_response(status)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def _allowed(self) -> bool:
            if is_private(self.client_address[0]):
                return True
            self._refuse(403, "forbidden")
            return False

        def do_GET(self) -> None:  # noqa: N802 - http.server naming
            if not self._allowed():
                return
            if self.path != "/health":
                self._refuse(404, "not_found")
                return
            body = b"ok"
            self.send_response(200)
            self.send_header("Content-Type", "text/plain")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        def do_POST(self) -> None:  # noqa: N802 - http.server naming
            if not self._allowed():
                return
            if self.path != "/speak":
                self._refuse(404, "not_found")
                return
            try:
                length = int(self.headers.get("Content-Length", "-1"))
            except ValueError:
                length = -1
            if length < 0 or length > MAX_BODY:
                self._refuse(413, "body_too_large")
                return
            try:
                text = clean_text(json.loads(self.rfile.read(length).decode("utf-8")).get("text"))
            except (ValueError, AttributeError, UnicodeDecodeError):
                text = None
            if text is None:
                self._refuse(400, "bad_text")
                return
            wav = piper.say(text)
            if wav is None:
                self._refuse(503, "synthesis_failed")
                return
            self.send_response(200)
            self.send_header("Content-Type", "audio/wav")
            self.send_header("Content-Length", str(len(wav)))
            self.end_headers()
            self.wfile.write(wav)

    return Handler


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--piper", type=Path, default=DEFAULT_PIPER_DIR, help="folder with piper/piper.exe and the voice")
    parser.add_argument("--port", type=int, default=DEFAULT_PORT)
    args = parser.parse_args()
    logging.basicConfig(
        filename=str(args.piper / "voice_server.log"),
        level=logging.INFO,
        format="%(asctime)s %(levelname)s %(message)s",
    )
    piper = Piper(args.piper)
    server = ThreadingHTTPServer(("0.0.0.0", args.port), make_handler(piper))
    log.info("Listening on port %d", args.port)
    server.serve_forever()


if __name__ == "__main__":
    main()
