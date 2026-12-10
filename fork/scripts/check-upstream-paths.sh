#!/usr/bin/env bash
# Fail if a commit whose message has an Upstream: trailer touches a fork-only path.
# Usage: check-upstream-paths.sh [rev-range]
# Default range is dev..HEAD.
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
cd "$ROOT"

if [[ $# -ge 1 ]]; then
  RANGE="$1"
else
  if git rev-parse --verify dev >/dev/null 2>&1; then
    RANGE="dev..HEAD"
  elif git rev-parse --verify origin/dev >/dev/null 2>&1; then
    RANGE="origin/dev..HEAD"
  else
    echo "dev ref not found" >&2
    exit 1
  fi
fi

fail=0
while IFS= read -r sha; do
  [[ -z "$sha" ]] && continue
  if ! git log -1 --format=%B "$sha" | grep -q '^Upstream: '; then
    continue
  fi
  while IFS= read -r f; do
    [[ -z "$f" ]] && continue
    case "$f" in
      fork/*|sidestore/*|.github/workflows/fork-*|AGENTS.md)
        echo "FAIL ${sha} Upstream commit touches ${f}"
        git log -1 --format='%s' "$sha"
        fail=1
        ;;
    esac
  done < <(git diff-tree --no-commit-id --name-only -r "$sha")
done < <(git rev-list "$RANGE")

if [[ "$fail" -ne 0 ]]; then
  exit 1
fi
echo "check-upstream-paths.sh: ok (${RANGE})"
