#!/usr/bin/env bash
# Print an xcodebuild destination for a simulator name, creating it if needed.
# Usage: resolve-simulator.sh "iPhone 16"
set -euo pipefail

NAME="${1:?simulator name}"
python3 - "$NAME" <<'PY'
import json
import subprocess
import sys

name = sys.argv[1]
raw = subprocess.check_output(["xcrun", "simctl", "list", "devices", "available", "-j"])
data = json.loads(raw)
best = None
for runtime, devices in data.get("devices", {}).items():
    if "iOS" not in runtime:
        continue
    for device in devices:
        if device.get("name") == name and device.get("isAvailable", True):
            best = device["udid"]
if best:
    print(f"platform=iOS Simulator,id={best}")
    sys.exit(0)

types = subprocess.check_output(["xcrun", "simctl", "list", "devicetypes", "-j"])
runtimes = subprocess.check_output(["xcrun", "simctl", "list", "runtimes", "available", "-j"])
type_id = None
for item in json.loads(types).get("devicetypes", []):
    if item.get("name") == name:
        type_id = item["identifier"]
        break
if not type_id:
    sys.exit(f"no device type named {name}")
ios = [
    r for r in json.loads(runtimes).get("runtimes", [])
    if r.get("isAvailable") and "iOS" in r.get("name", "")
]
if not ios:
    sys.exit("no iOS runtime")
ios.sort(key=lambda r: r.get("version", ""))
runtime_id = ios[-1]["identifier"]
udid = subprocess.check_output(
    ["xcrun", "simctl", "create", name, type_id, runtime_id], text=True
).strip()
print(f"platform=iOS Simulator,id={udid}")
PY
