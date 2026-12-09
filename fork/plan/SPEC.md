# Loop for iOS — SPEC (v2: share Loop's architecture, tests and conventions)

Status: plan only, nothing built. Owner: Nitzan Shulman. Date: 2026-12-09. Supersedes v1 (backup: `plan-v2-backup/`).
Upstream: https://github.com/isoron/uhabits (GPL-3.0), researched at commit `82c1ff28` ("Implement habit categories", branch `dev`, 2026-10-21).

## 1. Goal
A native iPhone app that *is* Loop Habit Tracker, built so that upstream's maintainer (isoron) could realistically maintain
Android and iOS from one repo, and so the iOS work can be offered upstream in small pieces:
- the iOS app drives upstream's own Kotlin (`uhabits-core`): models, SQLite, commands, importers, preferences, **screen behaviors
  and presenters, and Canvas-drawn views**, not a re-implementation;
- upstream's existing `commonTest` suite runs unchanged on the iOS simulator and is the main correctness proof;
- Swift is a thin view layer whose files and names mirror the Android app's screens;
- everything follows upstream's `docs/GUIDELINES.md` (git-flow on `dev`, small independent PRs, ktlint, semver, discuss first).
Constraints unchanged: public repo `nitzan83/loop-ios`, GPL-3.0, CI on GitHub Actions `macos-15` producing an unsigned IPA, install via
SideStore on a free Apple ID, Nitzan's Mac used once (first install).

## 2. Evidence (measured on the box, commit `82c1ff28`)
| Fact | Number / path |
|---|---|
| `commonMain` has no `java.*`/Android imports | 102 files, 8,888 lines; grep for java/javax/androidx/guava/apache = 0 hits |
| Adding `iosArm64()` + `iosSimulatorArm64()` and **only 7 actuals** makes all of `commonMain` compile for Kotlin/Native | probe on this Linux box: first compile gave exactly 7 errors (`format`×3, `ZipReader`, `ZipWriter`, `getFirstWeekdayNumberAccordingToLocale`, `computeToday`); the two annotation expects are `@OptionalExpectation` and need no actual. Patch: `plan/ios-compile-probe.patch` |
| `commonTest` compiles for iOS after a one-line fix | 56 files, 6,353 lines, **274 tests**; only error: `@Throws` on `WidgetBehaviorTest.setUp` (line 47) conflicts with `BaseUnitTest.setUp`. Needs 7 test actuals (`TestPlatformHelper`×6, `TestDatabaseHelper`) = same as `jsTest` (2 files, 138 lines) |
| Declaring iOS targets does not disturb Linux workflows | with the probe patch: `./gradlew :uhabits-core:jvmTest` = 59 suites, 299 tests, 0 failures; `ktlintCheck` also covers `iosMain`/`iosTest`; `iosSimulatorArm64Test` and `linkDebugTest*` are SKIPPED (not failed) on Linux |
| Test split | 299 = 274 `commonTest` + 25 `jvmTest` (DateUtilsTest 13, JavaLocalDateFormatterTest 5, ReminderSchedulerTest 6, MidnightTimerTest 1). iOS runs the 274 as-is; 20 more become common if `DateUtils`/`ReminderScheduler` move (T40) |
| Upstream already has the screen-logic layer iOS needs | `ListHabitsBehavior` (192) + `ListHabitsPresenter.buildState`→`ListHabitsState` (98), `ListHabitsMenuBehavior` (155), `ListHabitsSelectionMenuBehavior` (121), `ShowHabitPresenter.buildState`→`ShowHabitState` (150) with 9 card presenters/states (843), `HistoryCardPresenter` (216, powers the history editor), `ShowHabitMenuPresenter` (132), `WidgetBehavior` (82), `NotificationTray` (158): all `commonMain`, all non-suspend UI interfaces ("Screen") |
| Upstream already has Canvas-drawn shared views | `ui/views`: Ring, CheckmarkButton, NumberButton, HabitListHeader, HistoryChart (295), BarChart (186), Themes; pixel-tested in `commonTest` (HistoryChartTest 8, BarChartTest 4) against `assets/test/views` PNGs |
| The maintainer is actively making the core multiplatform | 2026-04: Dagger→kotlin-inject, Mockito→Mokkery, "Remove runBlocking from common source sets", repository without reflection, JS target (`jsMain` 700 lines + canvas pixel tests); 2026-10-20 "Refactor habits list screen" (setState pattern) |
| Android UI is Android Views, **not Compose** | `uhabits-android` main: 163 files / 20,591 lines, 44 layout XMLs, ViewBinding, 0 files importing `androidx.compose`, no compose in any `.kts`/`.toml` |
| What lives only in Android/`jvmMain` but iOS also needs | chart views Score (360), Streak (248), Frequency (306), Target (192) = 1,106 lines on `android.graphics.Canvas`; edit-habit validation/mapping in `EditHabitActivity` (385); AutoBackup retention rule (99); `ReminderScheduler` (137) / `DateUtils` (98) / `MidnightTimer` (87) in `jvmMain`; 190 strings + 7 plurals/arrays in `strings.xml` × 48 locales |
| Upstream has no ARCHITECTURE file, no workflows | `docs/` = BUILD.md (88), GUIDELINES.md (56), TEST.md (26); `.github/` = ISSUE_TEMPLATE only |
| Old iOS code (2019) exists for reference only | `3330014f^:uhabits-core-legacy/src/main/ios` (8 files: IosDatabase 3.6 KB over a custom `sqlite3` cinterop, IosCanvas 5.1 KB over CoreGraphics, IosFiles, IosDates...) and `uhabits-ios/` (6 Swift files). It targets the pre-KMP core API, so revive ideas, not files |
| Kotlin/Native platform libs on iOS | `platformDef/ios_arm64` has CoreGraphics, CoreText, Foundation, UserNotifications, `zlib`, `iconv`, `posix`; **no sqlite3** → one small cinterop `.def` is needed (and means iOS targets compile only on macOS) |

## 3. Sharing map (what is shared, what is not)
Line counts: today's upstream = existing; "new shared" = planned additions to `commonMain` (upstreamable, additive).
| Layer | Upstream path | iOS uses | Status |
|---|---|---|---|
| Models, scoring, streaks, frequencies | `core/models` (1,653 + sqlite 426 + memory 295) | directly | existing, 100% shared |
| SQLite repos, migrations (DB v26) | `core/database` (322), `assets/main/migrations` | directly; iOS supplies `Database` via sqlite3 cinterop | shared; iOS actual ≈150 lines |
| Commands (create/edit/archive/delete/reorder/entries/category) | `core/commands` (441) | directly | existing |
| Importers (Loop .db, Rewire, Tickmate, HabitBull) + CSV exporter | `core/io` (795) | directly | existing; Zip actual ≈100 lines |
| Preferences + keys | `core/preferences` (419) | directly; iOS supplies `Storage` over UserDefaults | shared; ≈70 lines |
| Task runner (background work) | `core/tasks` (214) | directly (coroutines, `Dispatchers.Main` exists on Apple) | existing |
| **Screen behaviors and presenters** | `core/ui/screens` (941) + `core/ui/*` | Swift implements the small `Screen` interfaces and renders the `*State` classes | existing; **new: Edit-habit presenter** (T15) |
| **Canvas-drawn views** | `core/ui/views` (880) | via `IosCanvas` in a `UIViewRepresentable` (Ring, buttons, header, History, Bar) | existing; **new: Score/Streak/Frequency/Target charts** (T18–T21, ≈1,000 lines moved from Android as additive common views) |
| Reminders | `jvmMain/ReminderScheduler` + Android alarms | **new `ReminderPlanner` (T16)** decides the weekly slots and the 64-notification budget; Swift only calls UserNotifications | new shared; snooze via `ReminderScheduler` after T40 |
| Backups | Android `AutoBackup` | **new `BackupPolicy` (T17)** (file name `Loop Habits Backup <date>.db`, keep N, ≥24 h) | new shared |
| Strings / translations | `strings.xml` (190) × 48 locales via Crowdin | generated String Catalog from the Android files (T22): one source of truth | shared by generation |
| Test suites | `commonTest` 274 | run unchanged on `iosSimulatorArm64Test` | shared |
| **Not shared (platform code)** | Android activities/views/dialogs (≈8.1k lines), widgets, notifications, alarms, Tasker | SwiftUI views, UserNotifications, App Intents, WidgetKit, signing/SideStore glue | Swift ≈5–6k lines |
Estimate (not measured): of the code that ends up in the iOS app, about **60% of lines are upstream/common Kotlin** (≈10k: 8.9k existing + ≈1.3k new
shared), ≈1k lines iOS Kotlin actuals, ≈5–6k Swift. Essentially **all decision logic** (scores, streaks, commands, import/export, DB, what each tap does,
chart data, reminder slots, backup rules) is shared; Swift only lays out, draws native controls, and talks to the OS.

### Where full sharing is not practical (honest list)
- **Native SwiftUI vs Android Views:** layouts, navigation, dialogs, menus, pickers and Settings are written twice. Canvas views share the *drawing*, not the controls.
- **Interactive charts' gestures** (scroll/fling) are per platform (Android `ScrollableChart` 199 lines; SwiftUI drag gesture).
- **Notifications:** Android runs code when an alarm fires (`ReminderController` → `NotificationTray.shouldShowReminderToday`). iOS cannot run code at delivery for local notifications, so iOS schedules weekly repeating triggers up front and cancels today's when the habit is checked: the *what/when* is shared (`ReminderPlanner`), the delivery semantics differ.
- **Widgets:** Android widgets are Views driven from core; iOS widgets are a separate WidgetKit process (no Kotlin, ≈30 MB limit) fed by a JSON snapshot.
- **DI:** Android uses kotlin-inject components; iOS wires the same classes by hand in one `IosAppComponent` (T14). KSP-for-native is evaluated later, not required.
- **Android regressions can't be checked on this box** (no emulator): instrumented tests (116 in `androidTest`) need the maintainer's setup. Therefore upstream-facing changes are *additive first*; switching Android to a moved piece is a separate, optional PR (T41).
- **Kotlin→Swift interop** (types exported through Objective-C): lists of Double become `KotlinDouble`, `Long?` becomes `KotlinLong?`, companions appear as `.companion`/`.shared`, Kotlin default interface methods and default arguments are not visible in Swift. Rule: Swift implements only non-suspend `Screen`-style interfaces; any `suspend` stays on the Kotlin side.

## 4. Approach and the Compose Multiplatform question
**Decision (default, not silently changed): Kotlin Multiplatform core + SwiftUI view layer** that mirrors Android's structure.
Compose Multiplatform for iOS was reconsidered with evidence:
- CMP iOS is stable (1.8.0, May 2025), but Loop's Android UI is Views + 44 XML layouts with zero Compose, so a Compose iOS UI would share **no UI code with Android** (it would be a second, Kotlin-written UI), unless Android were rewritten in Compose (163 files, 20.6k lines; not something to ask upstream).
- Upstream's own sharing mechanism is *Canvas-drawn views + presenters in `commonMain`* (HistoryChart/BarChart/Ring already moved there; JS target does the same). SwiftUI + this mechanism shares the same things CMP would, and more of it is verifiable on Linux.
- Widgets, notifications, App Intents, SideStore/App-Group handling and the Diagnostics screen are Swift/WidgetKit in either case.
| | SwiftUI thin layer (chosen) | Compose Multiplatform iOS UI |
|---|---|---|
| UI code shared with Android | none (controls), shared drawing via Canvas views | none (Android is Views) |
| Language for maintainer | Swift needed for iOS views (≈5–6k lines) | Kotlin only for the screens (but Swift still needed for widgets/intents/notifications ≈1.5k) |
| Native feel, accessibility, Dynamic Type, widgets | native | Skia-drawn; weaker accessibility; non-native controls |
| New build dependencies for upstream | none beyond K/N targets | Compose compiler plugin + runtime + Skia in the app |
| Verifiable by agents without a Mac | Swift views need macOS CI (simulator screenshots) | same |
| Risk | two UI codebases | binary size and startup cost (not measured here); upstream may reject a Compose dependency |
**Recommendation:** SwiftUI. **Open question for the maintainer (asked in `plan/maintainer-proposal.md`):** if isoron would rather not review Swift, CMP is the alternative; this plan's Kotlin layers (T11–T22) are identical for both, so the choice only changes T23–T38 and nothing earlier is wasted.

## 5. Repository, branches and conventions (GUIDELINES.md compliance)
Fork `nitzan83/loop-ios` (public, GPL-3.0). Fork-only material lives in clearly separated places; everything else must be upstreamable.
- Branches: `dev` = read-only mirror of `isoron/uhabits:dev` (fast-forward only). `ios` = integration branch = `dev` + iOS work (long-lived, **merge-based sync**, never force-pushed). `up/<topic>` = one branch per upstream PR, based on `dev`, containing only upstreamable commits. `task/Txx-name` = agent working branches off `ios`.
- Commit trailers on `ios`: `Upstream: <topic>` (goes into `up/<topic>`) or `Fork-only`. `scripts/extract-upstream.sh <topic>` cherry-picks the `Upstream:` commits onto `dev`; CI runs jvmTest + ktlintCheck on every `up/*` result, so each is independently mergeable and green.
- **Path guard (CI):** commits marked `Upstream:` may not touch `fork/**`, `sidestore/**`, `.github/workflows/fork-*`, root `AGENTS.md`.
- Fork-only files: `fork/AGENTS.md` (root `AGENTS.md` is a one-line pointer), `fork/feature_list.json`, `fork/plan/` (these plan files), `fork/sidestore/` (feed template), `fork/scripts/`, workflows `.github/workflows/fork-*.yml` (upstream has none).
- Upstreamable: `uhabits-core/**` changes, `docs/ARCHITECTURE.md`, `docs/BUILD.md`/`TEST.md` additions, `tools/` scripts; the Swift app `uhabits-ios/**` is *offerable* (T42) but the proposal asks first; if declined it stays fork-only.
- ktlint (default settings) on all Kotlin including `iosMain`/`iosTest` (`./gradlew ktlintCheck` — verified it covers them). Swift: `swift-format --lint` in fork CI only.
- PR size: ≤ 500 changed lines each (upstream closes large AI-assisted first-time PRs without prior discussion); refactoring never mixed with features; every PR description says it is AI-assisted.
- Semver: iOS has its own version in `uhabits-ios/project.yml` (`MARKETING_VERSION`), tags `ios-vX.Y.Z`; the Android `versionName` and `CHANGELOG.md` are never touched (iOS notes in `uhabits-ios/CHANGELOG.md`).
- **Weekly upstream-sync CI** (`fork-upstream-sync.yml`, T02/T13): fetch upstream, fast-forward `dev`, merge `dev` into `sync/YYYY-MM-DD` off `ios`, run Linux (`jvmTest` + `ktlintCheck`) and macOS (`iosSimulatorArm64Test` + app build) jobs; green → PR into `ios`; red → issue listing the breaking upstream commit. The same job rebases every `up/*` on `dev` to keep the PRs ready.
- Documentation in upstream's style: `docs/ARCHITECTURE.md` (draft: `plan/upstream/ARCHITECTURE.md`), BUILD/TEST additions (`plan/upstream/docs-additions.md`).
- Nothing is posted or opened upstream without Nitzan's explicit approval (T00, T42).

## 6. Scope
### v1 (must ship)
1. Habit list (main screen) with score ring, last N days of checkmarks, tap/long press per Loop setting, numeric entry sheet, reorder (drag), sort, filters, categories as sections (all via `ListHabitsPresenter`/`ListHabitsBehavior`).
2. Create/edit habit: name, question, notes, color, yes/no or numeric (unit, target, at-least/at-most), frequency, reminder (via `EditHabitPresenter` after T15).
3. Habit detail: Overview, Subtitle, Target, Score, History, Streaks, Frequency, Bar, Notes cards from `ShowHabitState`; History editor via `HistoryCardPresenter`.
4. Entry states yes / no / skip / unknown / numeric, per-entry notes.
5. Archive, unarchive, delete, multi-select, undo where core supports it.
6. Settings (same preference keys as Android `Preferences`): first weekday, day-change offset, reverse order, question marks, skip, theme, backup, notifications, about/licenses.
7. Import Loop `.db` (primary), Rewire/Tickmate/HabitBull; Files picker and "Open in…".
8. Export `.db` and CSV zip via share sheet / Files.
9. Auto-backup (`BackupPolicy`): daily, keep 5 like Android (Android `AutoBackup.run(keep = 5)`), in Documents (visible in Files); optional user-picked folder.
10. Local reminders with Check/Skip/Snooze actions (`ReminderPlanner` + `NotificationTray.SystemTray`).
11. App Intents / Shortcuts: Check, Open, Habits left today.
12. CI: Linux core tests, macOS iOS core tests (the 274), simulator UI tests + screenshots, unsigned IPA, GitHub Release + SideStore source JSON.
13. About screen + NOTICE: Loop copyright (Álinson Santos Xavier and contributors), GPL-3.0, link to source of this exact build.
### v1-conditional (only if on-device probe T10 passes G1)
14. Home-screen widgets (Checkmark, Habit list, Score/History) and lock-screen accessories. If G1 fails: no widget extension at all (saves an App ID).
### Later
Localization shipped from T22 pipeline is v1 *if cheap*; otherwise English first. Stack/frequency/streak widgets, Control Center, Live Activity, Watch, iPad, Health.
### Non-goals
App Store/TestFlight, push, iCloud/CloudKit sync, sync with Grove, changes to Android behavior, accounts/analytics.

## 7. Screens: Android → iOS naming (Swift mirrors Android's names)
| Android (`uhabits-android/.../activities`) | iOS (`uhabits-ios/Sources/Activities`) | Shared Kotlin it drives |
|---|---|---|
| `habits/list/ListHabitsActivity`, `ListHabitsRootView`, `ListHabitsScreen` (417) | `Habits/List/ListHabitsView.swift`, `ListHabitsScreen.swift` (implements `ListHabitsBehavior.Screen`) | `ListHabitsBehavior`, `ListHabitsPresenter`, `HintList` |
| `list/views/HabitCard`, `CheckmarkButton`, `NumberButton`, `Header` | `Habits/List/Views/HabitCardView.swift`… | `ui/views` Ring, CheckmarkButton, NumberButton, HabitListHeader |
| `ListHabitsMenu`, `ListHabitsSelectionMenu` | `ListHabitsMenu.swift`, `…SelectionMenu.swift` | `ListHabitsMenuBehavior`, `…SelectionMenuBehavior` |
| `habits/show/ShowHabitActivity` + `views/*CardView` | `Habits/Show/ShowHabitView.swift` + `Cards/*CardView.swift` | `ShowHabitPresenter`, card presenters, `HistoryChart`, `BarChart`, charts (T18–21) |
| `common/dialogs/HistoryEditorDialog` | `Common/Dialogs/HistoryEditorView.swift` | `HistoryCardPresenter` |
| `common/dialogs/CheckmarkDialog`, `NumberDialog` | `Dialogs/CheckmarkSheet.swift`, `NumberSheet.swift` | `ListHabitsBehavior.onEdit` callbacks |
| `habits/edit/EditHabitActivity` + pickers | `Habits/Edit/EditHabitView.swift` | `EditHabitPresenter` (T15), `EditHabitCommand` |
| `settings/SettingsFragment` | `Settings/SettingsView.swift` | `Preferences` |
| `about/*`, `intro/IntroActivity` | `About/*`, `Intro/*` | none |
| `notifications/AndroidNotificationTray`, `receivers/ReminderController` | `Notifications/IosSystemTray.swift`, `ReminderCenter.swift` | `NotificationTray`, `ReminderPlanner` |
| `database/AutoBackup`, `tasks/ImportDataTask`, `ExportDBTask` | `Backup/AutoBackup.swift`, `Import/ExportDataTask.swift` | `BackupPolicy`, `LoopDBImporter` & co, `HabitsCSVExporter` |
| `widgets/*` (25 files) | `LoopWidgets/*` (G1) | `WidgetBehavior` semantics; snapshot JSON |
| (none) | `Diagnostics/*` | none |

## 8. Data model
Loop's SQLite schema unchanged (DB version 26). Values: yes-manual 2, yes-auto 1, no 0, skip 3, unknown -1; numeric ×1000. `LocalDate` is days since 2000-01-01 (timezone-free) with Loop's hour-offset "today".
File location: App Group container if available (widgets), else app Documents. Widget snapshot `widget.json` and toggle queue `pending-toggles.json` in the group container (no Kotlin in the widget).
Preferences: `UserDefaults(suiteName: group)` or standard via a Kotlin `Preferences.Storage` (iosMain).

## 9. Edge cases (each needs a test; unchanged from v1 plus shared-code notes)
- Day-change offset (e.g. 03:00): check at 01:30 belongs to yesterday; notifications & widgets agree (test in `commonTest` where possible).
- Timezone travel (IST→ART UTC-3→CLT): entries keep their LocalDate; "today" follows device timezone.
- DST in Israel/Chile; leap day; first weekday Sunday vs Monday.
- Import of DB version < 26 (migrations) and > 26 (rejected); import merging idempotent (core `ImportTest` runs on iOS).
- Numeric at-most vs at-least; skip excluded from score; "every N days" / "X per week".
- 64 pending notifications cap → `ReminderPlanner` budget; Settings warning for dropped habits.
- App expired (7 days): data untouched; deleted: gone unless backup → onboarding offers restore.
- App Group missing at runtime: fall back to Documents; widgets show "Open Loop to finish setup"; Diagnostics explains.
- Bundle ID rewritten by SideStore: never hard-code; read `ALTAppGroups` from Info.plist first.
- 200+ habits, 10 years of entries: list ≥ 55 fps in simulator metrics; detail opens < 500 ms. Shared Canvas cells have a perf gate (T38) with a SwiftUI-native fallback for cell chrome using the same `HabitCardState`.

## 10. Acceptance tests (v1 done when all pass)
A1 `jvmTest` = 299 green on Linux (upstream baseline, unchanged by the fork); `iosSimulatorArm64Test` green on macOS CI running **every `commonTest` test** (count read from JUnit XML must equal the `@Test` count of `commonTest`, 274 + new ones; none ignored) — plus iosTest-only tests.
A2 Importing `assets/test/loop.db` gives the same habit names, entry counts and today's scores on iOS as on JVM (golden JSON from a JVM test).
A3 Export → wipe → import round-trip gives byte-identical CSV export.
A4 XCUITest: create yes/no habit, check today, ring updates, relaunch persists.
A5 XCUITest: numeric habit "Water, at least 8 cups": enter 5 then 9; target card shows met.
A6 XCUITest: history editor toggles 3 past days; streak card shows expected best streak.
A7 `ReminderPlanner` commonTest: ≤ 64 slots, correct weekday/time, dropped list; Swift scheduler unit test with fake center.
A8 Notification "Check" handler marks the right habit on the right LocalDate with offset.
A9 CI produces `LoopHabits.ipa` (unsigned, arm64) + `source.json` on tag; SideStore installs it (manual).
A10 On device (Nitzan, checklist in INSTALL.md): install, import Android backup, reminder fires and "Check" works from lock screen, Shortcuts works, refresh after 7 days keeps data.
A11 (conditional) Widget shows today's state, tap toggles, app reflects it.
A12 Upstream hygiene: every `up/*` branch applies cleanly on current `dev`, passes `jvmTest` (299 + its new tests) and `ktlintCheck` on Linux, touches no fork-only path, and is ≤ 500 changed lines.
A13 `./gradlew test`-style commands from `TEST.md` still work on Linux with iOS targets declared (verified in probe; re-verified in CI of T04).
Screenshots of A4–A6 are attached to every CI run.

## 11. Constraints
- GPL-3.0: keep `LICENSE.txt`, headers, `NOTICE.md` addendum; public source for each IPA.
- Free Apple ID: 7-day signing, 3 active sideloaded apps (SideStore counts), 10 App IDs per 7 days, each extension = 1 App ID; no push, no iCloud/CloudKit, no Siri entitlement; App Groups allowed (unproven under SideStore: T10).
- No Mac in the loop: all builds on GitHub Actions `macos-15` in a public repo (free). No secrets in the repo; Apple ID never leaves Nitzan's devices.
- iOS 17.0 minimum; Swift 6 / Xcode 26 pinned on runner.

## Sources
- Upstream docs read: `docs/GUIDELINES.md`, `BUILD.md`, `TEST.md` at `82c1ff28`; git history `3330014f` (iOS removal), `499146d1`…`bb344027` (JS target), `3fa27a62` (list refactor).
- Apple capability matrix: https://developer.apple.com/help/account/reference/supported-capabilities-ios/
- SideStore limits: https://docs.sidestore.io/docs/faq ; App IDs per extension: https://faq.altstore.io/altstore-classic/app-ids
- CMP iOS stable: https://blog.jetbrains.com/kotlin/2025/05/compose-multiplatform-1-8-0-released-compose-multiplatform-for-ios-is-stable-and-production-ready/
