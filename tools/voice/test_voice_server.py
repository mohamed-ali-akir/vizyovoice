"""Tests of voice_server.py without Piper: python -m unittest discover -s tools/voice"""

import json
import threading
import unittest
import urllib.error
import urllib.request
from http.server import ThreadingHTTPServer

import voice_server


class FakePiper:
    def __init__(self, wav: bytes | None = b"RIFF-fake-wav") -> None:
        self.wav = wav
        self.said: list[str] = []

    def say(self, text: str) -> bytes | None:
        self.said.append(text)
        return self.wav


class PureHelpersTest(unittest.TestCase):
    def test_private_addresses_only(self) -> None:
        for host in ["127.0.0.1", "192.168.1.178", "10.0.0.2", "172.16.5.4", "::1", "fd00::1", "::ffff:192.168.1.5"]:
            self.assertTrue(voice_server.is_private(host), host)
        for host in ["8.8.8.8", "2001:4860::1", "::ffff:8.8.8.8", "pas une adresse"]:
            self.assertFalse(voice_server.is_private(host), host)

    def test_text_is_cleaned_and_capped(self) -> None:
        self.assertEqual(voice_server.clean_text("  Bonjour\n  à tous "), "Bonjour à tous")
        self.assertIsNone(voice_server.clean_text("   "))
        self.assertIsNone(voice_server.clean_text(42))
        self.assertIsNone(voice_server.clean_text("a" * (voice_server.MAX_TEXT + 1)))


class ServerTest(unittest.TestCase):
    def setUp(self) -> None:
        self.piper = FakePiper()
        self.server = ThreadingHTTPServer(("127.0.0.1", 0), voice_server.make_handler(self.piper))
        threading.Thread(target=self.server.serve_forever, daemon=True).start()
        self.base = f"http://127.0.0.1:{self.server.server_address[1]}"

    def tearDown(self) -> None:
        self.server.shutdown()
        self.server.server_close()

    def post(self, body: bytes) -> tuple[int, bytes, str]:
        request = urllib.request.Request(f"{self.base}/speak", data=body, headers={"Content-Type": "application/json"})
        try:
            with urllib.request.urlopen(request, timeout=5) as response:
                return response.status, response.read(), response.headers["Content-Type"]
        except urllib.error.HTTPError as error:
            return error.code, error.read(), error.headers["Content-Type"]

    def test_health(self) -> None:
        with urllib.request.urlopen(f"{self.base}/health", timeout=5) as response:
            self.assertEqual(response.read(), b"ok")

    def test_speaks_the_text(self) -> None:
        status, body, kind = self.post(json.dumps({"text": "Prochaine prière : Asr"}).encode())
        self.assertEqual((status, body, kind), (200, b"RIFF-fake-wav", "audio/wav"))
        self.assertEqual(self.piper.said, ["Prochaine prière : Asr"])

    def test_refuses_bad_or_large_bodies(self) -> None:
        self.assertEqual(self.post(b"pas du json")[0], 400)
        self.assertEqual(self.post(json.dumps({"text": ""}).encode())[0], 400)
        self.assertEqual(self.post(json.dumps({"text": "x" * 5000}).encode())[0], 413)
        self.assertEqual(self.piper.said, [])

    def test_synthesis_failure_is_503(self) -> None:
        self.piper.wav = None
        self.assertEqual(self.post(json.dumps({"text": "Bonjour"}).encode())[0], 503)


if __name__ == "__main__":
    unittest.main()
