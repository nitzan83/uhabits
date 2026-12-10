#!/usr/bin/env bash
# Fail if a new Kotlin/Java/Swift file (vs dev) or any iOS source file lacks the GPL-3.0 header.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"

if git rev-parse --verify dev >/dev/null 2>&1; then
  BASE=dev
elif git rev-parse --verify origin/dev >/dev/null 2>&1; then
  BASE=origin/dev
else
  echo "dev ref not found" >&2
  exit 1
fi

marker="GNU General Public License"
fail=0

check_file() {
  local f="$1"
  if [[ ! -f "$f" ]]; then
    return 0
  fi
  if ! head -n 40 "$f" | grep -q "$marker"; then
    echo "MISSING GPL header: $f"
    fail=1
  fi
}

# Files added since dev.
while IFS= read -r f; do
  [[ -z "$f" ]] && continue
  check_file "$f"
done < <(git diff --name-only --diff-filter=A "$BASE"...HEAD -- '*.kt' '*.java' '*.swift' || true)

# iOS source sets and the Swift app, even if the diff filter missed them.
while IFS= read -r f; do
  [[ -z "$f" ]] && continue
  check_file "$f"
done < <(git ls-files \
  'uhabits-core/src/iosMain/**/*.kt' \
  'uhabits-core/src/iosTest/**/*.kt' \
  'uhabits-ios/**/*.kt' \
  'uhabits-ios/**/*.swift' || true)

if [[ "$fail" -ne 0 ]]; then
  exit 1
fi
echo "check-license.sh: ok"
