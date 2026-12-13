#!/usr/bin/env bash
# Unsigned arm64 IPA. No provisioning profile, no signing identity.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"

if [[ "${SKIP_XCFRAMEWORK:-}" != "1" ]]; then
  ./gradlew :uhabits-core:assembleLoopCoreReleaseXCFramework
fi
if [[ ! -d uhabits-core/build/XCFrameworks/release/LoopCore.xcframework ]]; then
  echo "LoopCore.xcframework is missing" >&2
  exit 1
fi
cd uhabits-ios
if ! command -v xcodegen >/dev/null; then
  echo "xcodegen is required (brew install xcodegen)" >&2
  exit 1
fi
xcodegen generate
SHA=$(git -C "$ROOT" rev-parse --short HEAD)
xcodebuild archive \
  -project LoopHabits.xcodeproj \
  -scheme LoopHabits \
  -sdk iphoneos \
  -destination 'generic/platform=iOS' \
  -archivePath "$ROOT/uhabits-ios/build/LoopHabits.xcarchive" \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  LOOP_BUILD_SHA="$SHA"

APP="$ROOT/uhabits-ios/build/LoopHabits.xcarchive/Products/Applications/LoopHabits.app"
STAGE="$ROOT/uhabits-ios/build/Payload"
rm -rf "$STAGE"
mkdir -p "$STAGE"
cp -R "$APP" "$STAGE/"
IPA="$ROOT/uhabits-ios/build/LoopHabits.ipa"
rm -f "$IPA"
(cd "$ROOT/uhabits-ios/build" && zip -r -y -q LoopHabits.ipa Payload)

python3 - "$IPA" "$STAGE/LoopHabits.app" <<'PY'
import os
import subprocess
import sys
import zipfile

ipa, app = sys.argv[1:]
with zipfile.ZipFile(ipa) as zf:
    names = zf.namelist()
if not any(n.startswith("Payload/LoopHabits.app/") for n in names):
    sys.exit("IPA is missing Payload/LoopHabits.app")
lipo = subprocess.check_output(["lipo", "-info", f"{app}/LoopHabits"], text=True)
print(lipo.strip())
if "arm64" not in lipo:
    sys.exit("binary is not arm64")
ident = subprocess.check_output(
    ["/usr/libexec/PlistBuddy", "-c", "Print :CFBundleIdentifier", f"{app}/Info.plist"],
    text=True,
).strip()
minimum = subprocess.check_output(
    ["/usr/libexec/PlistBuddy", "-c", "Print :MinimumOSVersion", f"{app}/Info.plist"],
    text=True,
).strip()
print(f"CFBundleIdentifier={ident}")
print(f"MinimumOSVersion={minimum}")
if ident != "io.github.nitzan83.loophabits":
    sys.exit(f"unexpected bundle id {ident}")
if not minimum.startswith("17"):
    sys.exit(f"unexpected MinimumOSVersion {minimum}")
prov = f"{app}/embedded.mobileprovision"
if os.path.exists(prov):
    sys.exit("unsigned IPA must not contain a provisioning profile")
print(f"IPA ok {ipa}")
PY
