# PLAN — Loop for iOS (draft 3: share upstream's architecture, tests and conventions)

Rules: one task per agent run; tasks in dependency order; a task is done only when its **Verify** step has produced evidence
(CI run URL, artifact, test count, screenshot). "Mac" never appears in a Verify step except where marked HUMAN.
Paths are relative to the fork root. CI = GitHub Actions: `ubuntu-latest` (Linux) and `macos-15` arm64, public repo, no secrets.
Tags: **[U]** upstreamable (commit trailer `Upstream: <topic>`, lands on `up/<topic>`, ≤ 500 changed lines, additive, ktlint clean,
no fork-only paths); **[F]** fork-only; **[H]** human step (Nitzan); **[G1]** only if the on-device widget gate passes.
Every [U] task ends with: `scripts/extract-upstream.sh <topic>` applied to current `dev` → `./gradlew :uhabits-core:jvmTest ktlintCheck` green on Linux.
Time-box: T11–T13 two runs each; if still red, STOP and report; fallback = approach (b) for the blocking piece (RISKS R2).
Upstream-facing posting/opening of anything is never done by an agent: T00 and T42 are [H].

## Phase 0 — fork, pipeline, install path, widget gate (T10 stays early)

**T00 Maintainer proposal [H, OPTIONAL, HUMAN-APPROVAL]** — deps: none
- Draft already prepared in `plan/maintainer-proposal.md` (GitHub Discussions › Technical Discussion, or a code-free draft PR, per GUIDELINES.md).
  Agent task is only to refresh the numbers in it from the repo before Nitzan decides. Nothing is posted by an agent.
- Accept: Nitzan answers post / edit / skip. Skipping does not block T01–T39. Opening any `up/*` PR (T42) requires the maintainer's reply or Nitzan's explicit go.
- Verify: HUMAN — his decision recorded in `fork/feature_list.json` note.

**T01 Fork bootstrap and branch model [F]** — deps: Nitzan confirms repo creation (D1)
- Fork isoron/uhabits → nitzan83/loop-ios (public). Branches: `dev` (mirror), `ios` from `82c1ff28`. Add `fork/` (AGENTS.md, feature_list.json, plan/,
  sidestore/, scripts/), root `AGENTS.md` pointer, `NOTICE.md` addendum, `fork/scripts/check-license.sh`, `fork/scripts/extract-upstream.sh`,
  `fork/scripts/check-upstream-paths.sh` (fails if an `Upstream:` commit touches `fork/**`, `sidestore/**`, `.github/workflows/fork-*`, root `AGENTS.md`). Also `fork/scripts/check-mirror-names.sh` (checks that each Android screen in SPEC section 7 has its Swift counterpart; used from T23).
- Accept: `LICENSE.txt` sha256 equals upstream; scripts pass on a sample `up/test` branch.
- Verify: CI log of `fork-hygiene.yml`.

**T02 Linux CI and upstream sync [F]** — deps: T01
- `.github/workflows/fork-core.yml`: JDK 17, Gradle cache, `./gradlew :uhabits-core:jvmTest ktlintCheck` (no Android SDK; upstream TEST.md command unchanged).
  `fork-upstream-sync.yml` (weekly + dispatch): fast-forward `dev`, merge into `sync/<date>`, run Linux jobs, PR into `ios` if green else issue; also rebases `up/*` and reports conflicts.
- Accept: ≥ 299 tests, 0 failures (box baseline 2026-12-09: 59 suites / 299 tests); a dry-run sync is a no-op and green.
- Verify: CI summary prints totals from JUnit XML; sync run URL.

**T03 [U] docs/ARCHITECTURE.md and docs additions** — deps: T01 — topic `docs-architecture`
- Add `docs/ARCHITECTURE.md` from `plan/upstream/ARCHITECTURE.md` **minus the iOS rows** (iOS is added in T04); link it from `docs/GUIDELINES.md` ("Building and Testing") and `README` docs list. Docs only, no code.
- Accept: every path, class name and count in the file is true at current `dev` (script `fork/scripts/check-architecture-doc.sh` greps each backticked path/class).
- Verify: script output + rendered Markdown review.

**T04 [U] iOS targets + trivial actuals** — deps: T02 — topic `ios-targets`
- `uhabits-core/build.gradle.kts`: `iosArm64()`, `iosSimulatorArm64()` (not x64: runner is arm64), static framework `LoopCore` (`binaries.framework`), `iosMain` actuals: `format` (NSString), `computeToday`, `getFirstWeekdayNumberAccordingToLocale` (NSCalendar), `ZipReader/ZipWriter` (`platform.zlib`, ~100 lines); `iosTest`: `TestPlatformHelper`/`TestDatabaseHelper` actuals (TODO() until T11/T12); one-line fix: drop `@Throws` in `WidgetBehaviorTest.setUp` (see `plan/ios-compile-probe.patch`, verified to compile on Linux).
  Docs: add iOS rows to `docs/ARCHITECTURE.md`, BUILD/TEST sections from `plan/upstream/docs-additions.md`.
- Accept: macOS job: `compileKotlinIosSimulatorArm64`, `compileTestKotlinIosSimulatorArm64`, `assembleLoopCoreReleaseXCFramework` succeed; filtered `iosSimulatorArm64Test --tests` for ZipTest, StringsTest, StringUtilsTest, DatesTest (non-formatter ones) green; **Linux: `jvmTest` still 299 and `ktlintCheck` green; `iosSimulatorArm64Test` SKIPPED, not failed** (A13).
- Verify: macOS + Linux CI run URLs; XCFramework artifact.

**T05 App shell (XcodeGen) [F]** — deps: T04
- `uhabits-ios/project.yml` (no hand-edited pbxproj): `LoopHabits` app, `LoopHabitsTests`, `LoopHabitsUITests`; `LoopWidgets` reserved. iOS 17, Swift 6. Embeds `LoopCore.xcframework`. Freeze bundle ID `io.github.nitzan83.loophabits` and group `group.io.github.nitzan83.loophabits`.
  Screen shows "Loop core OK — N habits" using upstream `MemoryModelFactory`/`HabitList` in memory (no DB yet).
- Accept: `xcodebuild build -destination 'platform=iOS Simulator,name=iPhone 16'` succeeds in CI. Verify: CI green, log shows LoopCore linked.

**T06 Unsigned IPA job [F]** — deps: T05
- `fork/scripts/build-ipa.sh`: `xcodebuild archive -sdk iphoneos CODE_SIGNING_ALLOWED=NO`, zip `Payload/` to `LoopHabits.ipa`.
- Accept: IPA has Payload/LoopHabits.app, arm64 (`lipo -info`), frozen bundle ID, MinimumOSVersion 17.0, no provisioning profile. Verify: self-check step + artifact in `fork-ios-app.yml`.

**T07 Simulator UI smoke + screenshots [F]** — deps: T05
- XCUITest launches the app, asserts the shell text, attaches screenshots; CI exports PNGs from `.xcresult`.
- Accept: ≥ 1 PNG per test; green on iPhone 16 and iPhone SE (3rd gen). Verify: artifact listing.

**T08 Release + SideStore source [F]** — deps: T06
- On tag `ios-v*`: GitHub Release with IPA; generate `fork/sidestore/source.json` (name, bundleIdentifier, versions[] newest first with version/date/downloadURL/size/minOSVersion) published to gh-pages. Format: https://github.com/altstoreio/AltStore-Docs/blob/master/sources.md
- Accept: JSON validates (schema test in CI); `curl -I` on downloadURL → 200; size matches. Verify: CI output + public URLs.

**T09 INSTALL.md + first install [H]** — deps: T08
- Finalize `INSTALL.md` with real URLs. Nitzan installs SideStore (Mac once, iloader) and the shell IPA.
- Accept: app opens on his iPhone showing "Loop core OK". Verify: HUMAN — his screenshot.

**T10 On-device probe = widget gate G1 [H]** — deps: T09
- Add `LoopWidgets` (1 static widget), `AppGroup.swift` (Info.plist `ALTAppGroups` → entitlement → nil), a notification category with Check/Skip/Snooze test action, and the Diagnostics screen (group container path or "none", writable?, widget-read echo, pending notification count, profile expiry date, build SHA). Release `ios-v0.0.2`.
- Accept (G1 pass): Diagnostics shows group resolved AND widget displays a value the app wrote; notification action handled with app closed.
- Verify: HUMAN — 2 screenshots (Diagnostics, home-screen widget). Record in `fork/plan/G1.md`. G1 fail → delete widget target (frees an App ID), mark T34–T36 "later", continue.

## Phase 1 — make upstream's own test suite run on iOS (the main correctness proof)

**T11 [U] sqlite3 Database + FileOpener actuals** — deps: T04 — topic `ios-database`
- `uhabits-core/src/nativeInterop/cinterop/sqlite3.def` (`headers = sqlite3.h`, `linkerOpts = -lsqlite3`) and `iosMain` `IosDatabase`/`IosDatabaseOpener` implementing upstream's `Database`/`PreparedStatement` (revive ideas from `git show 3330014f^:uhabits-core-legacy/src/main/ios/org/isoron/platform/io/IosDatabase.kt`, port to the current API), `IosFileOpener` (resources from a root path/bundle; user files via NSFileManager). `iosTest`: `TestDatabaseHelper`, file/db `TestPlatformHelper` actuals; assets root passed through a Gradle test environment variable (`UHABITS_ASSETS`), fallback documented.
  Alternative if cinterop is rejected upstream or blocks: `androidx.sqlite:sqlite-bundled` (decide in this run, record in `docs/ARCHITECTURE.md`).
- Accept: iOS simulator runs green every test that needs a database or file opener: the 35 `BaseUnitTest` subclasses (195 tests: models, commands, repositories, importers, behaviors) plus DatabaseTest, DatabaseQueryHelpersTest, FilesTest, MigrationTest, i.e. **everything except the 18 canvas/formatter tests that T12 turns on** (CanvasTest 1, LocalDateFormatterTest 5, BarChartTest 4, HistoryChartTest 8).
- Verify: macOS CI JUnit XML counts.

**T12 [U] Canvas, Image, fonts, date formatter actuals** — deps: T11 — topic `ios-canvas`
- `IosCanvas` (CoreGraphics + CoreText; fonts from `assets/main/fonts` via `CTFontManagerRegisterFontsForURL`), `IosImage` (ImageIO PNG decode/export, `diff`, `averageLuminosity`), `IosLocalDateFormatter` (NSDateFormatter, en_US test locale); `iosTest` canvas/formatter helpers.
- Accept: green: CanvasTest (1), LocalDateFormatterTest (5), BarChartTest (4), HistoryChartTest (8) against the **unmodified** reference PNGs (1% tolerance). If text anti-aliasing exceeds tolerance, tune the actual (font smoothing/subpixel flags); only as last resort raise tolerance in `iosTest` helper — never replace reference images.
- Verify: JUnit XML + failed-diff PNG artifacts (none expected).

**T13 [U] Full commonTest on iOS + macOS CI + docs** — deps: T12 — topic `ios-tests`
- `iosSimulatorArm64Test` runs everything; macOS job in `fork-core.yml` and in sync workflow; TEST.md/BUILD.md iOS sections finalized (upstream style).
- Accept: **JUnit test count on iOS equals the `@Test` count in `commonTest` (274 at `82c1ff28`), 0 failures, 0 skipped** (script `fork/scripts/compare-test-counts.sh`); `jvmTest` still 299; ktlint green.
- Verify: macOS CI URL + script output. This is gate A1; if blocked after 2 runs → R2 fallback.

**T14 [U] Preferences storage + IosAppComponent (composition root)** — deps: T13 — topic `ios-app-component`
- `IosPreferencesStorage` (NSUserDefaults, optional suite name) implementing `Preferences.Storage`, with iosTest; `IosAppComponent` in `iosMain`: opens the DB (App Group dir or Documents) with migrations, builds `HabitList` (SQLite models), `CommandRunner`, `Preferences`, `CoroutineTaskRunner` (`Dispatchers.Main`), importers/exporter — a hand-wired mirror of Android's `HabitsApplicationComponent` (148 lines); exposes the **real upstream classes** to Swift (no DTO facade). Golden test: JVM test writes `golden/loop-db.json` (names, entry counts, scores), iosTest imports `assets/test/loop.db` and matches (1e-6).
- Accept: green on macOS; Swift can call `ListHabitsPresenter.shared.buildState(...)` (compiles in XCTest).
- Verify: CI + test counts. Evaluate kotlin-inject KSP for native later; note in docs.

## Phase 2 — shared logic additions in commonMain (all additive, tested in commonTest, not Swift)

**T15 [U] EditHabitPresenter** — deps: T13 — topic `edit-habit-presenter`
- From `EditHabitActivity` (`validate()` lines ~310–323, `save()` ~264–305): `EditHabitState` + `EditHabitPresenter.validate/buildHabit` in `core/ui/screens/habits/edit`. **Android code unchanged** in this PR.
- Accept: ≥ 12 commonTest cases (blank name, numeric target missing/zero, frequency, reminder days, color, type switch) run on JVM and iOS. Verify: CI counts.

**T16 [U] ReminderPlanner** — deps: T13 — topic `reminder-planner`
- Pure function in `core/reminders`: habits + budget (default 64) → `ReminderSlot(habitId, weekday, hour, minute)` list + `dropped` list (archived skipped; order = list position). No timezone/DateUtils dependency (wall-clock slots).
- Accept: ≥ 10 tests: none, all weekdays, subset, archived, exactly 64, 65+ (dropped list), DST-free determinism. Verify: CI counts (JVM + iOS).

**T17 [U] BackupPolicy** — deps: T13 — topic `backup-policy`
- Pure logic from `AutoBackup` + `DatabaseUtils.saveDatabaseCopy`: file name `Loop Habits Backup <yyyy-MM-dd HHmmss>.db` (read the real format from `getBackupDateFormat`), regex `^Loop Habits Backup .+\.db$`, `shouldBackup(newest, now)` (> 24 h), `filesToDelete(files, keep)`. Android unchanged.
- Accept: ≥ 8 tests incl. boundary at exactly 24 h and keep=5. Verify: CI counts.

**T18 [U] ScoreChart as shared Canvas view** — deps: T13 — topic `score-chart`
- Port `uhabits-android/.../common/views/ScoreChart.kt` (360 lines, android.graphics) to `core/ui/views/ScoreChart.kt` on `Canvas`, fed by `ScoreCardState`; scroll via a `dataOffset` property like `HistoryChart`. Android unchanged (switch-over is T41).
- Accept: `ScoreChartTest` in commonTest with new reference PNGs (base, dark, scroll, small, bucket sizes) generated on JVM, passing on JVM and iOS; PNGs visually compared with Android's `androidTest/assets/views/common/ScoreChart` in the PR description.
- Verify: CI + side-by-side images.

**T19 [U] StreakChart** — deps: T18 — topic `streak-chart` — same pattern; source 248 lines; `StreakCardState`. Accept/Verify as T18.
**T20 [U] FrequencyChart** — deps: T18 — topic `frequency-chart` — source 306 lines; `FrequencyCardState` (weekday grid). Accept/Verify as T18.
**T21 [U] TargetChart** — deps: T18 — topic `target-chart` — source 192 lines; `TargetCardState`. Accept/Verify as T18.
- If a chart port fails its time-box (2 runs), draw that chart natively in SwiftUI from the same `*State` and record it in `docs/ARCHITECTURE.md` under "not shared".

**T22 [U] Strings pipeline** — deps: T01 — topic `xcstrings-tool`
- `tools/android-strings-to-xcstrings.py` (upstream already ships `tools/parseInstrument.py`): generates `Localizable.xcstrings` from `uhabits-android/src/main/res/values*/strings.xml` (190 strings, 7 plurals/arrays, 48 locales; `%1$s`→`%1$@`, escapes, `xliff:g`) so Android stays the single source of truth and Crowdin keeps working; keys = Android resource names. Python unittest + CI "no missing key" check; generated file is never committed.
- Accept: 190/190 keys in en; each locale count equals its Android file; plural/array handling tested. Verify: CI output.

## Phase 3 — SwiftUI view layer (mirrors Android screen names, see SPEC section 7); each task adds XCUITest + screenshots

**T23 Habit list** — deps: T14, T12, T22. `ListHabitsView` + `ListHabitsScreen: ListHabitsBehavior.Screen`; cells use shared Ring/CheckmarkButton/NumberButton/HabitListHeader through a `CanvasView` (`UIViewRepresentable`). Sections for categories, hint. Accept: A4 partial (imported fixture, sort modes reorder); toggle uses `behavior.onToggle`. Verify: XCUITest + screenshots.
**T24 List menus and selection** — deps: T23. Sort/filter/archive/delete/reorder/category rename via `ListHabitsMenuBehavior`, `…SelectionMenuBehavior`, `reorderHabit`, `onRenameCategory`. Accept: commands persist across relaunch. Verify: XCUITest.
**T25 Edit habit** — deps: T15, T23. `EditHabitView` + pickers (frequency, weekdays, color, reminder time). Accept: create/edit round-trip; validation messages equal `EditHabitPresenter` results. Verify: XCUITest + unit tests.
**T26 Show habit** — deps: T23, T18–T21 (or fallback). `ShowHabitView` + cards from `ShowHabitState`; History/Bar/Score/Streak/Frequency/Target through `CanvasView`. Accept: A5; values equal presenter output for the fixture. Verify: unit + screenshots.
**T27 History editor and dialogs** — deps: T26. `HistoryEditorView` (`HistoryCardPresenter`), `CheckmarkSheet`, `NumberSheet`, notes, skip. Accept: A6. Verify: XCUITest.
**T28 Settings** — deps: T14. `SettingsView` bound to `Preferences` properties (same keys). Accept: offset test (01:30 with 03:00 offset checks yesterday). Verify: unit + XCUITest.

## Phase 4 — data safety

**T29 Import and export** — deps: T23, T28. Files picker + "Open in Loop" (UTType .db/.csv/.zip) calling core importers; export `.db` and CSV zip (`HabitsCSVExporter`, `ZipWriter`) via share sheet. Accept: A2 via UI; newer-version DB rejected with a message; idempotent re-import; A3 round-trip. Verify: XCUITest with fixture + unit round-trip.
**T30 Auto-backup and expiry banner** — deps: T17, T29. `BackupPolicy`-driven daily backup in Documents (UIFileSharingEnabled, LSSupportsOpeningDocumentsInPlace), optional bookmarked folder, banner when signing expiry < 48 h. Accept: backup created on day change (injected clock); banner logic unit-tested. Verify: XCTest.

## Phase 5 — iOS integration

**T31 Reminders** — deps: T16, T25, T28. `ReminderCenter` turns `ReminderPlanner` slots into repeating `UNCalendarNotificationTrigger`s (weekday/hour/minute), reschedules on edit/launch/foreground; cancels today's pending when the habit is checked; Settings warning for dropped habits. Accept: A7 Swift part (fake center). Verify: unit tests.
**T32 Notification actions** — deps: T31. `IosSystemTray` implements `NotificationTray.SystemTray`; Check / Skip / Snooze 15 min handled without opening the app. Accept: A8. Verify: unit tests on handler; on-device in T39.
**T33 App Intents and Shortcuts** — deps: T14. HabitEntity, CheckHabitIntent, OpenHabitIntent, HabitsLeftIntent. Accept: intents unit-tested via direct `perform()`. Verify: XCTest; on-device in T39.
**T34 [G1] Widget snapshot and toggle queue** — deps: T10 pass, T26. App writes `widget.json` after each command; queue drained on launch/foreground. Accept: queue merge unit tests (dup taps, day rollover). Verify: XCTest.
**T35 [G1] Home widgets** — deps: T34. Checkmark (S), Habit list (M/L), Score/History (M); History may be a PNG rendered by the app with the shared `HistoryChart`. Accept: previews render in snapshot tests. Verify: widget snapshot PNGs.
**T36 [G1] Lock screen and interactive toggles** — deps: T35. accessoryCircular ring, accessoryRectangular; `Button(intent:)` toggles. Accept: intent writes queue + optimistic snapshot. Verify: unit + HUMAN in T39.

## Phase 6 — polish and release

**T37 Onboarding and About** — deps: T29. Intro cards with "Import Android backup"; About shows GPL-3.0, upstream credit, link to exact commit. Accept: XCUITest; `check-license.sh` passes.
**T38 Accessibility, Dynamic Type, dark mode, performance** — deps: T23–T28. 200-habit/10-year fixture: list scroll ≥ 55 fps and detail open < 500 ms (XCTMetric); if shared Canvas cells miss the gate, replace cell chrome with SwiftUI shapes driven by the same `HabitCardState` (record in ARCHITECTURE). No clipped text at AX5. Verify: metrics + screenshot matrix.
**T39 v1.0 release + on-device acceptance [H]** — deps: all non-conditional (+ T34–T36 if G1 passed). Accept: A1–A9, A12, A13 green in CI; A10 (and A11) checked by Nitzan via INSTALL.md checklist. Verify: Release URL + his checklist reply.

## Phase 7 — offering it upstream (all optional, all [H]-gated)

**T40 [U] Move DateUtils + ReminderScheduler to commonMain** — deps: T13 — topic `reminders-common`
- `DateUtils` (98) with an `expect` time-zone provider, `ReminderScheduler` (137, uses only DateUtils + core types), tests `DateUtilsTest` (13) and `ReminderSchedulerTest` (6) move to commonTest. `MidnightTimer` (JVM executors) stays in `jvmMain`. **Android behavior identical**: only package-internal moves; Android call sites unchanged. iOS then reuses `snoozeReminder`.
- Accept: JVM tests still 299 + iOS runs +19; ktlint green; Android module compiles (`./gradlew :uhabits-android:compileDebugKotlin` if an SDK is available, else flagged "needs maintainer CI"). Verify: CI counts.
**T41 [U] Android adopts shared pieces (needs emulator)** — deps: T15, T18–T21 — separate small PRs: Android `EditHabitActivity` → `EditHabitPresenter`; Android chart views → shared Canvas views (via `AndroidDataView`). Only drafted: **cannot be verified on this box** (instrumented tests); mark draft PRs "needs maintainer emulator run".
**T42 Upstream packaging [H, HUMAN-APPROVAL]** — deps: T39. Rebase all `up/*` on latest `dev`, one PR description each (problem, solution, tests, "AI-assisted"), order: docs → targets → database → canvas → tests → additive logic → charts → (optional) Android adoption → (optional, if the maintainer wants it) `uhabits-ios/`. Accept: A12 for each; Nitzan approves each PR before it is opened.

## Counts
43 tasks (T00–T42; draft 2 had 33). [H]: T00, T09, T10, T39, T42. [G1]: T34–T36. Upstreamable ([U]): T03, T04, T11–T22, T40, T41 = 16.
Critical path to the widget gate: T01→T02→T04→T05→T06→T08→T09→T10 (T03, T00 are off-path). T11–T13 are the go/no-go for sharing upstream's tests.
