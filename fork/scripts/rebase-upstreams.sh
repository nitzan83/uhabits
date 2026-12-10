#!/usr/bin/env bash
# Dry-run: rebase every origin/up/* branch onto dev and report conflicts. Does not push.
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

git fetch origin '+refs/heads/up/*:refs/remotes/origin/up/*' >/dev/null 2>&1 || true

mapfile -t REFS < <(git for-each-ref --format='%(refname:short)' refs/remotes/origin/up || true)
if [[ ${#REFS[@]} -eq 0 ]]; then
  echo "no up/* branches"
  exit 0
fi

fail=0
for ref in "${REFS[@]}"; do
  name="${ref#origin/}"
  echo "rebase ${name} onto ${BASE}"
  branch="rebase-test/${name}"
  wt=$(mktemp -d "/tmp/uhabits-rebase.XXXXXX")
  git branch -D "$branch" >/dev/null 2>&1 || true
  git worktree add -b "$branch" "$wt" "$ref" >/dev/null
  if git -C "$wt" rebase "$BASE"; then
    echo "OK ${name}"
  else
    echo "CONFLICT ${name}"
    git -C "$wt" rebase --abort || true
    fail=1
  fi
  git worktree remove --force "$wt" >/dev/null 2>&1 || rm -rf "$wt"
  git branch -D "$branch" >/dev/null 2>&1 || true
done

if [[ "$fail" -ne 0 ]]; then
  echo "one or more up/* branches conflict with ${BASE}"
  exit 1
fi
echo "rebase-upstreams.sh: ok"
