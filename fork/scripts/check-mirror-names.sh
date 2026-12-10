#!/usr/bin/env bash
# SPEC section 7: each Android screen name has a Swift counterpart under uhabits-ios.
# Default: exit 1 if any are missing. --report always exits 0 (used before T23).
set -euo pipefail

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
REPORT=0
if [[ "${1:-}" == "--report" ]]; then
  REPORT=1
fi

declare -a PAIRS=(
  "ListHabitsActivity|uhabits-ios/Sources/Activities/Habits/List/ListHabitsView.swift"
  "ListHabitsScreen|uhabits-ios/Sources/Activities/Habits/List/ListHabitsScreen.swift"
  "HabitCardView|uhabits-ios/Sources/Activities/Habits/List/Views/HabitCardView.swift"
  "ListHabitsMenu|uhabits-ios/Sources/Activities/Habits/List/ListHabitsMenu.swift"
  "ListHabitsSelectionMenu|uhabits-ios/Sources/Activities/Habits/List/ListHabitsSelectionMenu.swift"
  "ShowHabitActivity|uhabits-ios/Sources/Activities/Habits/Show/ShowHabitView.swift"
  "HistoryEditorDialog|uhabits-ios/Sources/Activities/Common/Dialogs/HistoryEditorView.swift"
  "CheckmarkDialog|uhabits-ios/Sources/Activities/Common/Dialogs/CheckmarkSheet.swift"
  "NumberDialog|uhabits-ios/Sources/Activities/Common/Dialogs/NumberSheet.swift"
  "EditHabitActivity|uhabits-ios/Sources/Activities/Habits/Edit/EditHabitView.swift"
  "SettingsFragment|uhabits-ios/Sources/Activities/Settings/SettingsView.swift"
  "IosSystemTray|uhabits-ios/Sources/Activities/Notifications/IosSystemTray.swift"
  "ReminderCenter|uhabits-ios/Sources/Activities/Notifications/ReminderCenter.swift"
  "AutoBackup|uhabits-ios/Sources/Activities/Backup/AutoBackup.swift"
)

missing=0
for pair in "${PAIRS[@]}"; do
  name="${pair%%|*}"
  path="${pair#*|}"
  if [[ -f "$ROOT/$path" ]]; then
    echo "ok  ${name} -> ${path}"
  else
    echo "missing  ${name} -> ${path}"
    missing=$((missing + 1))
  fi
done

echo "check-mirror-names.sh: ${missing} missing"
if [[ "$missing" -ne 0 && "$REPORT" -eq 0 ]]; then
  exit 1
fi
