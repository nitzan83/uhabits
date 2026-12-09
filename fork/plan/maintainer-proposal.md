# DRAFT — NOT POSTED — needs Nitzan's explicit approval (T00, optional)

Where it would go: GitHub Discussions › "Technical Discussion" on https://github.com/isoron/uhabits (docs/GUIDELINES.md: technical discussions about a feature's implementation → open a draft pull request instead; a draft PR with **no code** is also fine). Suggested: a Discussion first for the question, a code-free draft PR if isoron prefers.
Nothing in this file has been posted, sent or opened. An agent must not post it.

Before posting, an agent refreshes the numbers (T00) and Nitzan edits the tone/first-person details.

---

**Title:** Proposal: iOS app built on uhabits-core (Kotlin Multiplatform) — feedback wanted before I open PRs

Hi isoron, and thanks for Loop. I'm Nitzan, a long-time Loop user on Android who wants it on my iPhone. I'm working on an iOS port of Loop, keeping your architecture, tests and license (GPL-3.0). I'd like your feedback **before** sending any pull request, as docs/GUIDELINES.md asks. Parts of the implementation are AI-assisted (I use coding agents and I review the results); every PR I send will say so and will be small.

**What I found (commit 82c1ff28, dev):**
- `uhabits-core/commonMain` (102 files, 8,888 lines) has no JVM/Android imports. After adding `iosArm64()`/`iosSimulatorArm64()` the Kotlin/Native compiler complained about exactly 7 missing actuals (`format` ×3, `ZipReader`, `ZipWriter`, `getFirstWeekdayNumberAccordingToLocale`, `computeToday`), and the 56 `commonTest` files (274 tests) compile for iOS after removing one `@Throws` in `WidgetBehaviorTest`. `./gradlew :uhabits-core:jvmTest` is still 299 green and ktlint still passes; on Linux the Apple test tasks are just skipped.
- The screen layer is already shareable: `ListHabitsBehavior`/`ListHabitsPresenter`/`ShowHabitPresenter`/`HistoryCardPresenter` with their `Screen` interfaces, plus the Canvas-drawn views (`Ring`, `CheckmarkButton`, `HistoryChart`, `BarChart`...). Thanks to the JS target you added in April, most of the groundwork exists; I'd write the iOS actuals the way `jsMain` does (about 700 lines).

**Idea:** an iOS app whose Swift code is only the view layer (SwiftUI): it implements the `Screen` interfaces, renders the `*State` objects and forwards input to your behaviors; Swift files mirror the Android screen names. Upstream's `commonTest` suite runs on the iOS simulator as the correctness proof.

**What I would send, as small independent PRs against `dev` (each ≤ ~500 lines, additive, ktlint clean, Android untouched):**
1. `docs/ARCHITECTURE.md` (there isn't one; I wrote a description of the layers as they are today — happy to adapt).
2. iOS targets + trivial actuals (+ BUILD/TEST doc additions; Linux commands unchanged).
3. sqlite3 Database + file actuals (small cinterop `.def`; alternative: androidx.sqlite-bundled — your preference?).
4. Canvas/Image/font actuals (CoreGraphics/CoreText) so the view tests pass on iOS.
5. Full `commonTest` running on `iosSimulatorArm64Test`.
6. Small shared helpers with tests in `commonTest`: an edit-habit presenter (extracted from `EditHabitActivity`), a reminder planner, a backup policy (retention/file name from `AutoBackup`).
7. Optionally, Score/Streak/Frequency/Target charts as shared Canvas views (like `HistoryChart`/`BarChart`), additive; Android would switch only if you want it, in a separate PR.
8. Optionally, moving `DateUtils` and `ReminderScheduler` from `jvmMain` to `commonMain` (their 19 tests would then run on every platform).
9. Only if you want it in this repo: the SwiftUI app in `uhabits-ios/` (about 5–6k lines estimated). Otherwise it stays in my fork and keeps merging `dev` weekly.

**Questions:**
1. Are you open to iOS targets in `uhabits-core` and a macOS CI job (the Apple targets only build on macOS)? Is there a CI setup I should follow? I found no workflow files in the repo.
2. Would you want the SwiftUI app in this repo (`uhabits-ios/`), or should it live in a separate repo that depends on `uhabits-core`? Or would you prefer Compose Multiplatform for the iOS screens (Kotlin only)? My assessment: Android is Views (no Compose) so Compose on iOS would share no UI with Android, and notifications, widgets and App Intents stay Swift either way; so I plan SwiftUI unless you prefer otherwise.
3. Are you fine with moving `jvmMain` code to `commonMain` (`DateUtils`, `ReminderScheduler`) if it keeps Android identical? I can't run the instrumented tests; I'd ask you to run them on those PRs.
4. sqlite3 on iOS: cinterop on the system library, or a bundled-SQLite dependency?
5. Strings: I'd generate an iOS String Catalog from `strings.xml` (Android stays the source of truth, Crowdin unchanged), as a script under `tools/`. OK?
6. Any area you'd rather I not touch, or PRs you'd like in a different order?

I know Loop's license requires sharing source for distributed builds; my fork is public and GPL-3.0, with Loop's copyright notices kept. I'm not planning an App Store release (I install via SideStore with a free Apple ID), so there's no store-related ask. Thank you for your time!

— Nitzan Shulman

---
## Notes for Nitzan (not part of the post)
- Optional and reversible: skipping this only means PRs (T42) are opened without prior discussion, which GUIDELINES discourages for large changes; the plan therefore keeps PRs small.
- Posting needs your say-so; I'd show you the final text first.
- Nothing here commits you to Compose, Swift in upstream, or any timeline.
