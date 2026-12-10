#!/usr/bin/env bash
# Cherry-pick commits whose trailer is "Upstream: <topic>" onto a worktree based on dev.
# Usage: extract-upstream.sh <topic>
# Prints WORKTREE=<path> and BRANCH=<name>. Does not push.
set -euo pipefail

TOPIC="${1:?usage: extract-upstream.sh <topic>}"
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

collect() {
  local topic="$1"
  git log --reverse --format=%H "${BASE}..HEAD" | while IFS= read -r sha; do
    if git log -1 --format=%B "$sha" | grep -qx "Upstream: ${topic}"; then
      echo "$sha"
    fi
  done
}

mapfile -t SHAS < <(collect "$TOPIC")
if [[ ${#SHAS[@]} -eq 0 ]]; then
  echo "No commits with trailer 'Upstream: ${TOPIC}' in ${BASE}..HEAD" >&2
  exit 1
fi

# Refuse forbidden paths before touching the worktree.
for sha in "${SHAS[@]}"; do
  while IFS= read -r f; do
    [[ -z "$f" ]] && continue
    case "$f" in
      fork/*|sidestore/*|.github/workflows/fork-*|AGENTS.md)
        echo "Refusing to extract ${sha}: touches ${f}" >&2
        exit 1
        ;;
    esac
  done < <(git diff-tree --no-commit-id --name-only -r "$sha")
done

# ios-targets edits docs/ARCHITECTURE.md, which docs-architecture adds.
PREREQ=()
if [[ "$TOPIC" == "ios-targets" ]]; then
  mapfile -t PREREQ < <(collect "docs-architecture")
fi

DEST="verify/${TOPIC}"
WT=$(mktemp -d "/tmp/uhabits-verify-${TOPIC}.XXXXXX")
git branch -D "$DEST" >/dev/null 2>&1 || true
# Drop a previous worktree registered at this branch, if any.
git worktree prune
git worktree add -b "$DEST" "$WT" "$BASE" >/dev/null

if [[ ${#PREREQ[@]} -gt 0 ]]; then
  echo "Applying prerequisite Upstream: docs-architecture (${#PREREQ[@]} commits) before ${TOPIC}"
  git -C "$WT" cherry-pick "${PREREQ[@]}" >/dev/null
fi

git -C "$WT" cherry-pick "${SHAS[@]}" >/dev/null
echo "Extracted ${#SHAS[@]} commit(s) for ${TOPIC} onto ${BASE}"
echo "BRANCH=${DEST}"
echo "WORKTREE=${WT}"
