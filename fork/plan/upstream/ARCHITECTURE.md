# Architecture

This page describes how the code of Loop Habit Tracker is organized, which code is shared between platforms, and where new code should go. It is meant for contributors; for build and test instructions see `BUILD.md` and `TEST.md`.

Numbers below were measured at commit `82c1ff28` (branch `dev`) and will drift; the structure is what matters.

## Modules

| Module | What it is | Language | Targets |
|---|---|---|---|
| `uhabits-core` | Everything that does not depend on a particular operating system: models, database, commands, importers/exporters, preferences, screen behaviors/presenters and Canvas-drawn views. | Kotlin Multiplatform | JVM, JS (browser), iOS (iosArm64, iosSimulatorArm64) |
| `uhabits-android` | The Android app: activities, Android Views, widgets, notifications, alarms, backups, Tasker plugin. | Kotlin (+ a little Java), Android Views + ViewBinding | Android (minSdk 28) |
| `uhabits-ios` | The iPhone app: a thin SwiftUI layer over `uhabits-core`. | Swift | iOS 17+ |

## Layers inside uhabits-core

The code is organized in layers. In general a layer uses the ones above it in this list and not the ones below.

1. **`org.isoron.platform.*` — platform abstraction** (`commonMain`, about 980 lines). Small interfaces that every platform implements: `Canvas`, `Image`, `View` (`platform/gui`), `Database`, `PreparedStatement`, `DatabaseOpener`, `FileOpener`, `UserFile` (`platform/io`), `LocalDateFormatter` and `LocalDate` (`platform/time`), plus a few `expect` declarations: `format()`, `ZipReader`, `ZipWriter`, `computeToday()`, `getFirstWeekdayNumberAccordingToLocale()`.
2. **`core.models`, `core.database`, `core.commands`** (`commonMain`, about 3,100 lines). `Habit`, `Entry`, `Score`, `Streak`, `Frequency`, `HabitList` (with in-memory and SQLite implementations), the repositories and SQL migrations (`assets/main/migrations`), and the Command pattern (`CommandRunner`, `CreateRepetitionCommand` and friends) through which every change to the data goes.
3. **`core.io`, `core.preferences`, `core.tasks`** (`commonMain`, about 1,400 lines). Importers (Loop, Rewire, Tickmate, HabitBull), the CSV exporter, `Preferences` over a small `Storage` interface, and a coroutine-based `TaskRunner`.
4. **`core.ui.screens.*` — screen logic** (`commonMain`, about 2,200 lines, including callbacks, NotificationTray and widget behavior). For each screen there is a *behavior* or *presenter* that decides what happens on a user action and a *state* class that describes what to draw: `ListHabitsBehavior` / `ListHabitsPresenter.buildState()` → `ListHabitsState`, `ShowHabitPresenter.buildState()` → `ShowHabitState` with one state per card (overview, score, history, streaks, frequency, bar, target, notes), `HistoryCardPresenter` (date taps in the history editor), menu behaviors, `WidgetBehavior`, `NotificationTray`. They talk to the UI only through small `Screen` interfaces (for example `ListHabitsBehavior.Screen`) which the platform implements.
5. **`core.ui.views` — Canvas-drawn views** (`commonMain`, about 880 lines): `Ring`, `CheckmarkButton`, `NumberButton`, `HabitListHeader`, `HistoryChart`, `BarChart` and the `Theme`s. They draw through the `Canvas` interface, so the same code renders on Android, in the browser and on iOS, and is tested by comparing the output against reference PNGs in `uhabits-core/assets/test/views`.

The platform code (activities, views, notifications, ...) is the *view layer*: it implements the `Screen` interfaces, renders the `State` objects, and forwards user input to the behaviors.

## How a user action flows

```
tap on a checkmark
  → platform view calls ListHabitsBehavior.onToggle(habitId, date, value, ...)
  → behavior builds a CreateRepetitionCommand and hands it to CommandRunner
  → the command changes the HabitList (SQLite) and listeners are notified
  → platform asks ListHabitsPresenter.buildState(...) for a fresh ListHabitsState
  → platform re-renders (Android: RecyclerView adapter; iOS: SwiftUI)
```

Business rules (scores, streaks, frequencies, what "done" means, day-change offset) live in layers 2–4. If you find yourself writing one of them in an activity or a Swift view, it probably belongs in `uhabits-core` with a test.

## Platform source sets

| Source set | Contents | Lines (at `82c1ff28`) |
|---|---|---|
| `commonMain` | layers 1–5 | 8,888 in 102 files |
| `jvmMain` | JVM/Android actuals (`JavaDatabase`, `JavaCanvas`, `Zip`, `JavaFiles`...) plus `DateUtils`, `ReminderScheduler`, `MidnightTimer` | 1,082 in 13 files |
| `jsMain` | browser actuals (sql.js, jszip, HTML canvas) | 700 in 7 files |
| `iosMain` | iOS actuals (sqlite3 via cinterop, CoreGraphics/CoreText canvas, NSFileManager, zlib) | new |
| `commonTest` | tests that run on every platform | 6,353 in 56 files, 274 tests |
| `jvmTest` | tests of JVM-specific code | 792 in 7 files, 25 tests |

Rule of thumb: put new code in `commonMain` unless it needs an operating-system API. If it does, define a small interface in layer 1 (or an `expect` declaration) and implement it per platform. Do not use `java.*` or Android imports in `commonMain` (currently there are none).

## Tests

* `commonTest` is the main safety net. It runs on the JVM (`./gradlew :uhabits-core:jvmTest`), in the browser and on the iOS simulator (`./gradlew :uhabits-core:iosSimulatorArm64Test`, macOS only). Platform-specific helpers (a test database, a test canvas, fonts) are provided per platform through `expect` functions in `TestPlatformHelper.kt`.
* Behaviors and presenters are tested with Mokkery mocks for the `Screen` interfaces and an in-memory `HabitList` (`BaseUnitTest`).
* View tests render into a test canvas and compare with a reference PNG (tolerance: 1% average luminosity).
* `uhabits-android/src/androidTest` holds the instrumented tests (see `TEST.md`).

## Dependency injection

`uhabits-core` classes are annotated with kotlin-inject's `@Inject` (compile-only). The Android app builds the object graph with kotlin-inject components (`HabitsApplicationComponent`, `HabitsActivityComponent`). Other platforms may wire the same classes by hand.

## Adding a new platform

1. Add the target to `uhabits-core/build.gradle.kts` and the `xxxMain`/`xxxTest` source sets.
2. Provide the `expect` declarations and implement `Database`, `FileOpener`, `Canvas`, `Image`, `LocalDateFormatter` and `Preferences.Storage` (the JS target is the shortest example).
3. Provide the test helpers in `TestPlatformHelper.kt` / `TestDatabaseHelper.kt` and make the whole `commonTest` suite pass before writing any UI.
4. Write the view layer: implement the `Screen` interfaces, render the `State` objects, forward input to the behaviors.
