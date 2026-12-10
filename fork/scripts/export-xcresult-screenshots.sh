#!/usr/bin/env bash
# Export PNG attachments from an xcresult bundle.
# Usage: export-xcresult-screenshots.sh Result.xcresult out-dir
set -euo pipefail

XCRESULT="${1:?xcresult}"
OUT="${2:?output directory}"
mkdir -p "$OUT"

exported=0
if xcrun xcresulttool export attachments --path "$XCRESULT" --output-path "$OUT"; then
  exported=1
elif xcrun xcresulttool --legacy export attachments --path "$XCRESULT" --output-path "$OUT"; then
  exported=1
elif xcrun xcresulttool --legacy export --type attachments --path "$XCRESULT" --output-path "$OUT"; then
  exported=1
fi
if [[ "$exported" -ne 1 ]]; then
  echo "xcresulttool could not export attachments" >&2
  xcrun xcresulttool version || true
  xcrun xcresulttool help || true
  exit 1
fi

count=$(find "$OUT" -name '*.png' | wc -l | tr -d ' ')
echo "png_count=${count}"
if [[ "$count" -lt 1 ]]; then
  echo "expected at least one PNG" >&2
  find "$OUT" -type f | head
  exit 1
fi
