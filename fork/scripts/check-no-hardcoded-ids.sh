#!/usr/bin/env bash
# Swift must not hard-code the frozen bundle id or app group. Read them from Info.plist.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"

if ! git ls-files '*.swift' | grep -q .; then
  echo "check-no-hardcoded-ids.sh: no Swift files"
  exit 0
fi

if git grep -n -E 'io\.github\.nitzan83\.loophabits|group\.io\.github\.nitzan83\.loophabits' -- '*.swift'; then
  echo "Hard-coded bundle id or app group in Swift. Use AppGroup.resolve()." >&2
  exit 1
fi
echo "check-no-hardcoded-ids.sh: ok"
