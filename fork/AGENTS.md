# AGENTS.md — Loop for iOS (fork of iSoron/uhabits, GPL-3.0)

Goal: iOS app that shares upstream's architecture/tests so isoron could maintain both. Read `fork/plan/SPEC.md` sections 3 and 5 first.

Repository: https://github.com/nitzan83/uhabits (this fork). Upstream: https://github.com/iSoron/uhabits.

## Layout (fork-only files are under `fork/`; everything else must be upstreamable)
- `uhabits-core/` upstream KMP core. iOS code ONLY in `src/iosMain`, `src/iosTest`, `src/nativeInterop`; shared logic in `commonMain` + `commonTest`.
- `uhabits-android/` upstream Android app — do not touch (except T41 drafts).
- `uhabits-ios/` SwiftUI app (XcodeGen `project.yml`, never hand-edit pbxproj). Files mirror Android names (SPEC section 7).
- `docs/` upstream docs; we add `ARCHITECTURE.md` and iOS sections to `BUILD.md`/`TEST.md` in upstream's style.
- `fork/` AGENTS.md, feature_list.json, plan/, sidestore/, scripts/. `.github/workflows/fork-*.yml`. Root `AGENTS.md` only points here.

## Branches and commits (GUIDELINES.md)
- `dev` = mirror of upstream dev (fast-forward only). `ios` = integration (merge-based, never force-push). `up/<topic>` = one upstream PR. `task/Txx-name` = your branch.
- Every commit on `ios` has a trailer `Upstream: <topic>` or `Fork-only`. [U] tasks: ≤ 500 changed lines, additive, refactoring in its own PR, no fork paths.
- `fork/scripts/extract-upstream.sh <topic>` then run the Linux commands below on the result before calling a [U] task done.
- Never post, comment, open PRs/issues/discussions on iSoron/uhabits. T00 and T42 are human-approved.

## Commands
Linux (JDK 17; no Android SDK needed):
- `./gradlew --configure-on-demand :uhabits-core:jvmTest`   # upstream baseline 299 tests, must stay green
- `./gradlew ktlintCheck`   # enforced upstream; covers iosMain/iosTest too; `ktlintFormat` to fix
- Apple tasks are SKIPPED on Linux (normal). Kotlin/Native klib compile of commonMain also works on Linux (probe: `fork/plan/ios-compile-probe.patch`).
macOS (GitHub Actions `macos-15`; agents trigger, never need a local Mac):
- `./gradlew :uhabits-core:iosSimulatorArm64Test` ; `:uhabits-core:assembleLoopCoreReleaseXCFramework`
- `cd uhabits-ios && xcodegen generate && xcodebuild test -scheme LoopHabits -destination 'platform=iOS Simulator,name=iPhone 16'`
- `fork/scripts/build-ipa.sh` ; `fork/scripts/compare-test-counts.sh` (iOS count must equal commonTest @Test count)
- `gh workflow run fork-ios-app.yml --ref <branch>` ; `gh run watch` ; `gh run download <id> -n screenshots`

## Rules that keep the code shareable
- Logic decisions go in Kotlin `commonMain` with a `commonTest` test, never Swift. Swift = layout, native controls, OS APIs (notifications, intents, widgets).
- Swift drives upstream classes directly (`ListHabitsBehavior`, `ListHabitsPresenter`, `ShowHabitPresenter`, `HistoryCardPresenter`, ...). No DTO facade layer.
- Swift may implement only non-suspend `Screen`-style interfaces. Keep `suspend` on the Kotlin side. Swift names mirror Android names.
- Do not edit existing upstream tests or reference PNGs to make iOS pass; fix the iOS actual. Allowed: the one-line `@Throws` fix (T04).
- Upstream code moves are additive first; Android is switched only in T41 draft PRs. Android instrumented tests can't run here: never claim they pass.
- Inject clocks/timezones in tests. Every new .kt/.swift file starts with the GPL-3.0 header (`check-license.sh`).
- Never hard-code bundle or App Group IDs in Swift: `AppGroup.resolve()` (Info.plist `ALTAppGroups` first). No Kotlin in the widget extension.

## Definition of done (per task)
1. Accept criteria in `fork/plan/PLAN.md` met; Verify evidence linked in the PR (CI run URL, test counts, screenshot artifact).
2. Linux `jvmTest` + `ktlintCheck` green; iOS CI green; test counts reported (not just "passed").
3. UI changes: XCUITest + screenshots. Matching `fork/feature_list.json` entries flip to `"passes": true` only with evidence; [H] items only after Nitzan confirms.

## Do not touch
- `LICENSE.txt`, upstream headers, `assets/main/migrations/` (schema stays Loop-compatible), Android `versionName`/`CHANGELOG.md`.
- Frozen IDs: `io.github.nitzan83.loophabits`, `group.io.github.nitzan83.loophabits`. No extra extensions beyond PLAN.md (10 App IDs/week).
- No signing certs, profiles, Apple IDs, passwords or tokens in the repo or CI; read secrets from env/Actions secrets, never print them.
