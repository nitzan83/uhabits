# RISKS — skeptical senior-engineer review of SPEC/PLAN draft 3 (share upstream's architecture)

Reviewer stance: assume every "should work" is false until a device or CI log proves it.
Draft 3 changes the plan so the iOS app drives upstream's own presenters/views/tests and can be maintained from one repo. That reduces
duplicated logic but adds *coupling to upstream* and *upstream-process* risks, listed in R4–R12. Evidence marked (probe) was measured on
the box on 2026-12-09 in a scratch clone (`plan/ios-compile-probe.patch`); the real clone is untouched.

## Top 3 riskiest assumptions

### R1. "Widgets work on a free Apple ID through SideStore" — HIGH, unproven
A widget is a separate process; it can only see the app's data through an **App Group** shared container.
Evidence, as of Dec 2026:
- Apple says App Groups **are** available to free accounts ("Apple Developer" column ✔ for App groups,
  Keychain sharing, Background modes, Data protection; ✘ for Push, iCloud, Siri, Time Sensitive).
  https://developer.apple.com/help/account/reference/supported-capabilities-ios/
- AltStore (SideStore is its fork) re-signs by rewriting group IDs under your team and recording them in
  Info.plist as `ALTAppGroups`; extension bundle IDs are re-prefixed with the new app ID. So the app must
  read the group name at runtime, never hard-code it.
  https://deepwiki.com/altstoreio/AltStore/3.2-app-resigning-process
  https://esignreborn.com/blog/ios-app-groups-and-shared-containers/
- **Counter-evidence:** SideStore issue #1437 (Aug–Sep 2026): a widget can't read the App Group on
  SideStore 0.6.3, iOS 26.6.1, free account; maintainer says "fixed", reporter supplied a repro, closed
  without a confirmed fix. https://github.com/SideStore/SideStore/issues/1437
- Sideloadly does not add the App Group entitlement (WQFiles #33, Nov 2026), so a Sideloadly-only
  install will have broken widgets. https://github.com/kolbicz/WQFiles/issues/33
- Each extension costs an App ID; free accounts get 10 per 7 days. https://faq.altstore.io/altstore-classic/app-ids ,
  https://docs.sidestore.io/docs/faq
- LiveContainer (way around the 3-app limit) runs guest apps **without extensions**, so no widgets there.
  https://github.com/LiveContainer/LiveContainer
**Verdict:** it may work, but nobody can prove it except on Nitzan's phone. **Mitigation:** a tiny
"probe" build (app + widget + notification actions + diagnostics) goes to his phone in the first week
(T10), before any widget work. Widgets become v1-conditional. The app reads `ALTAppGroups` first and
falls back to Documents; the widget shows "Open Loop to finish setup" if it can't see the group.

### R2. "Loop's Kotlin core compiles, links and passes its tests on iOS" — MEDIUM (was MEDIUM-HIGH)
Now partly proven (probe, Linux box, Kotlin 2.3.20): with `iosArm64()`/`iosSimulatorArm64()` declared, **all 102 `commonMain` files (8,888 lines)
compile for Kotlin/Native with exactly 7 missing actuals**, and **all 56 `commonTest` files (274 tests) compile for iOS after a one-line `@Throws` fix**.
Linux workflows are unaffected: `jvmTest` 299/299, `ktlintCheck` runs on iosMain/iosTest, Apple test/link tasks are SKIPPED.
Still unproven (needs macOS CI): runtime behavior on the simulator, sqlite3 cinterop (no `sqlite3` platform lib in K/N: only zlib, iconv, posix, CoreGraphics,
CoreText, Foundation, UserNotifications...), CoreGraphics text vs reference PNGs (1% luminosity tolerance), Mokkery 3.3.0 at runtime on Native,
test-asset path inside the simulator test runner, `suspend`/Dispatchers.Main on Apple, Xcode drift on `macos-15` (pin via `maxim-lobanov/setup-xcode`).
cinterop also means the iOS klibs can only be built on macOS, so Linux contributors can't compile iosMain (they just skip it).
**Mitigation:** T04 (targets), T11 (sqlite3), T12 (canvas), T13 (full suite) each end with a green macOS job showing JUnit counts; time-box 2 runs each.
Fallback if K/N is a dead end after T13: translate only the blocking pieces to Swift (approach b), using `commonTest` fixtures as golden data; the
upstream-facing Kotlin work (T15–T22) is still valid on JVM/JS.

### R3. "Agents can verify an iOS app with no Mac and no phone in the loop" — MEDIUM
CI simulators can't exercise SideStore re-signing, App Group rewriting, real notification delivery on a
locked phone, widget refresh budgets, or background refresh. Screenshots prove layout, not behavior.
**Mitigation:** (1) logic lives in Kotlin and is tested on Linux + iOS simulator; (2) Swift view-models
unit-tested; (3) XCUITests drive the main flows and attach screenshots as artifacts; (4) a hidden
Diagnostics screen reports App Group status, pending notifications, last backup and build SHA so a single
screenshot from Nitzan answers "does it work on device"; (5) a 10-minute on-device checklist per release.
Agents must not mark A10/A11 as passing; only Nitzan can.

## Other risks (shorter)
- **Expiry & refresh:** SideStore refresh needs LocalDevVPN and a valid pairing file; the pairing file can
  break after an iOS update and then needs the Mac again (SideStore docs, Install page:
  https://docs.sidestore.io/docs/installation/install). Expired app = data intact; deleted app = data
  gone. Mitigations: daily auto-backup, optional iCloud Drive folder via user-picked bookmark, big
  "never delete, just refresh" warning in INSTALL.md, in-app banner when the signing profile expires in < 2 days
  (read `embedded.mobileprovision` ExpirationDate).
- **64 pending local notifications cap** with many weekday-specific reminders → scheduler budget + top-up.
- **App ID burn:** changing bundle ID or adding extensions casually burns IDs (10/week). Freeze bundle ID
  `io.github.nitzan83.loophabits` and the extension list in T05; never rename.
- **3 active apps:** SideStore + Loop = 2 of 3. If Nitzan sideloads other apps, one slot left.
- **GPL compliance:** IPA must have matching public source; About screen links to the commit. Don't use the
  name "Loop Habit Tracker" as if official — display name "Loop Habits (iOS port)", credit upstream.
- **Upstream churn:** see R4: handled by the weekly sync job, not by pinning.
- **Widget memory (~30 MB):** keep Kotlin out of the widget; it reads `widget.json` only.
- **Widget toggle while app closed:** widget intent can't run core logic → append to a queue and update the
  snapshot optimistically; app drains queue on launch/foreground/notification. Possible drift for scores
  shown in the widget until the app opens. Acceptable for v1-conditional.

## New risks from sharing more of upstream (draft 3)

### R4. Upstream API churn breaks the Swift layer — MEDIUM
Swift implements `ListHabitsBehavior.Screen` and reads `ListHabitsState`/`ShowHabitState` directly. The maintainer refactors often (2026-10-20 "Refactor habits list screen"; April 2026 DI/mocking/JS migration).
A renamed method or new `Screen` member fails the Swift build, and may add behavior iOS must implement.
**Mitigation:** weekly sync job (T02/T13) merges upstream `dev` into a branch and builds *both* suites (jvmTest, iosSimulatorArm64Test) **and the Swift app**; a red run opens an issue naming the upstream commit. Fixing is a small Swift change; the tests tell what moved. Pinning is only used between milestones.

### R5. Kotlin→Swift interop awkwardness — MEDIUM
Exported types lose some Kotlin features: `List<Double>`→`[KotlinDouble]`, `Long?`→`KotlinLong?`, default arguments and interface default methods invisible, `object`/`companion` via `.shared`/`.companion`, `Float` x/y in `onToggle`, `suspend` becomes completion handlers/async (cancellation caveats), generics partially erased.
**Mitigation:** Swift implements only non-suspend `Screen`-style interfaces; all `suspend` stays in Kotlin (`CoroutineTaskRunner`); one `IosAppComponent` (T14) builds the graph; a compile-only XCTest in T14 proves the calls Swift needs. If a specific upstream API is hostile to Swift, add a *tiny* adapter in `iosMain` rather than changing upstream.

### R6. Cross-platform pixel parity of Canvas views — MEDIUM
Upstream compares renders to one set of reference PNGs with 1% average-luminosity tolerance (JVM and JS already pass). CoreGraphics/CoreText anti-aliasing and font metrics may exceed it.
**Mitigation:** tune the iOS actual first (font smoothing, subpixel positioning, `measureText` via CTLine); only then raise tolerance inside `iosTest` helpers; never regenerate upstream references. New chart tests (T18–T21) generate references on JVM and must pass on JVM + iOS.

### R7. Moving Android code can regress Android — HIGH if done carelessly, LOW with the chosen policy
Android has 116 instrumented tests (`androidTest`) that need an emulator; the box can't run them. Moving chart views or the edit-habit logic into `commonMain` could subtly change pixels or behavior.
**Mitigation:** additive-first: new shared classes + commonTest in [U] PRs, Android untouched. Switching Android (T41) is drafted only and labeled "needs maintainer emulator run". `DateUtils`/`ReminderScheduler` (T40) move without signature changes and keep their 19 tests (now common).

### R8. Notification semantics differ from Android — MEDIUM
Android fires code at alarm time (`ReminderController.onShowReminder` → `NotificationTray.shouldShowReminderToday` filters weekday/"already done"). iOS can't run code at local-notification delivery.
**Mitigation:** weekly repeating triggers per (habit, weekday) planned by shared `ReminderPlanner` (T16, ≤ 64 budget, dropped list shown in Settings); cancel today's pending request when the habit is checked in-app/widget/intent; accept that a reminder for a habit done via another route may still show. Documented in SPEC section 3.

### R9. Maintainer doesn't respond or declines — MEDIUM, tolerable
The fork must not depend on upstream acceptance. **Mitigation:** the `Upstream:` trailer + path guard keep `up/*` branches clean at all times, but nothing blocks T01–T39 on a reply. Without upstream buy-in the `ios` branch still merges upstream weekly. If isoron wants something else (Compose UI, different dir layout), only T23–T38 or file locations change.

### R10. Upstream's contribution rules — MEDIUM
GUIDELINES: large AI-assisted PRs (500+ lines) from first-time contributors without prior discussion are closed; UI changes want mockups first; refactoring separate; ktlint enforced.
**Mitigation:** T00 discussion first (draft in `plan/maintainer-proposal.md`, never posted by an agent); every [U] PR ≤ 500 lines, additive, ktlint-clean, says it is AI-assisted; the iOS UI mirrors Android so mockups = Android screenshots plus simulator screenshots from CI.

### R11. Duplicated strings drift — LOW-MEDIUM
Android `strings.xml` (190 strings × 48 locales via Crowdin) is the source of truth; iOS generates a String Catalog (T22). Plurals/arrays (7) and `%1$s` placeholders are the tricky part; a missing key must fail CI, not show an English fallback silently.

### R12. Scope creep / PR order — LOW
Phase 2 (T15–T22) is ≈ 12 small upstreamable PRs *before* most UI work. If time is short, T18–T21 can be replaced by native SwiftUI charts (fallback in PLAN) without blocking v1; T15–T17 are small and pay off in tests.

## What to cut from v1 (unchanged unless noted)
- Widgets → conditional on T10. Localization only if T22 lands early. Categories editing → display plus rename (core supports `onRenameCategory`). Themes beyond system/light/dark. Tasker-style automation → App Intents. iPad, Watch, Live Activity, Control Center → later. Rewire/Tickmate/HabitBull importers stay (free in core, smoke-tested by upstream's ImportTest).

## Tasks that were too big for one run (split in draft 2; kept)
Targets/actuals (T04/T11/T12/T13), list screen (T23/T24), detail (T26/T27), notifications (T31/T32), widgets (T34–T36).

## Revisions applied in draft 3 (this file's version of PLAN.md)
- Dropped the bespoke `IosFacade` + DTOs + Swift view-models: Swift now drives upstream behaviors/presenters directly (`IosAppComponent` composition root only).
- Canvas-drawn views are shared for all charts: Score/Streak/Frequency/Target are ported from Android into `commonMain` (additive) instead of being re-translated into SwiftUI.
- Added shared logic with commonTest tests: `EditHabitPresenter`, `ReminderPlanner`, `BackupPolicy`; moved `DateUtils`/`ReminderScheduler` (optional).
- Test strategy: upstream's 274 `commonTest` tests are the iOS correctness proof (count-equality check); jvmTest stays 299.
- Conventions: branch model (`dev` mirror, `ios` integration, `up/*` PR branches), commit trailers, path guard, weekly upstream-sync CI with both suites and the Swift build, docs in upstream style (`docs/ARCHITECTURE.md`, BUILD/TEST additions).
- Fork-only files moved under `fork/`; maintainer proposal drafted (T00, human-gated); Compose Multiplatform re-evaluated (SPEC section 4): stay with SwiftUI.
- Auto-backup keep count aligned with Android (5, was 7). Task count 33 → 43; T10 (widget gate) stays the 10th task on the critical path.
