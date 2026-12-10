#!/usr/bin/env python3
"""Schema checks for the SideStore source document."""

import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from sidestore_source import build_source, version_entry  # noqa: E402


class SideStoreSourceTest(unittest.TestCase):
    def test_required_fields_and_newest_first(self):
        older = version_entry(
            "0.0.1",
            "2026-12-01",
            "https://example.com/old.ipa",
            10,
            "17.0",
            "old",
        )
        newer = version_entry(
            "0.0.2",
            "2026-12-10",
            "https://example.com/new.ipa",
            20,
            "17.0",
            "new",
        )
        source = build_source([older, newer], "https://example.com/icon.png", "https://example.com")
        app = source["apps"][0]
        self.assertEqual(source["name"], "Loop Habits (iOS port)")
        self.assertEqual(app["bundleIdentifier"], "io.github.nitzan83.loophabits")
        self.assertEqual(app["developerName"], "Nitzan Shulman")
        versions = app["versions"]
        self.assertEqual([item["version"] for item in versions], ["0.0.2", "0.0.1"])
        for item in versions:
            for key in ("version", "date", "localizedDescription", "downloadURL", "size", "minOSVersion"):
                self.assertIn(key, item)
            self.assertIsInstance(item["size"], int)
            self.assertTrue(item["downloadURL"].startswith("https://"))
            self.assertEqual(item["minOSVersion"], "17.0")
            self.assertRegex(item["date"], r"^\d{4}-\d{2}-\d{2}$")

    def test_cli_size_matches(self):
        with tempfile.TemporaryDirectory() as tmp:
            out = Path(tmp) / "source.json"
            subprocess.check_call(
                [
                    sys.executable,
                    str(ROOT / "fork/scripts/sidestore_source.py"),
                    "--version",
                    "0.0.1",
                    "--date",
                    "2026-12-10",
                    "--download-url",
                    "https://example.com/LoopHabits.ipa",
                    "--size",
                    "1234",
                    "--icon-url",
                    "https://example.com/icon.png",
                    "--website",
                    "https://github.com/nitzan83/uhabits",
                    "--output",
                    str(out),
                ]
            )
            data = json.loads(out.read_text())
            self.assertEqual(data["apps"][0]["versions"][0]["size"], 1234)


if __name__ == "__main__":
    unittest.main()
