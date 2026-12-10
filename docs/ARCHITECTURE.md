# Architecture

This page describes how the code of Loop Habit Tracker is organized, which code is shared between platforms, and where new code should go. It is meant for contributors. Build and test instructions are in `docs/BUILD.md` and `docs/TEST.md`.

Numbers below were measured at commit 82c1ff28 (branch dev). They will drift; the structure is what matters.

## Modules

| Module | What it is | Language | Targets |
|---|---|---|---|
| `uhabits-core` | Models, database, commands, importers and exporters, preferences, screen behaviors and presenters, and Canvas-drawn views. Nothing in `uhabits-core/src/commonMain` depends on a particular operating system. | Kotlin Multiplatform | JVM, JS (browser), iOS (`iosArm64`, `iosSimulatorArm64`) |
| `uhabits-android` | The Android app: activities, Android Views, widgets, notifications, alarms, backups, and the Tasker plugin. | Kotlin (and a little Java), Android Views and ViewBinding | Android (minSdk 28) |

## Layers inside uhabits-core

A layer uses the ones above it in this list, not the ones below.

1. **Platform abstraction** (`uhabits-core/src/commonMain`, package `org.isoron.platform`, 979 lines in 12 files). Small interfaces every platform implements: `Canvas`, `Image`, `View`, `Database`, `PreparedStatement`, `DatabaseOpener`, `FileOpener`, `UserFile`, `LocalDateFormatter`, and `LocalDate`. A few expect declarations sit next to them: `ZipReader`, `ZipWriter`, and the functions `computeToday` and `getFirstWeekdayNumberAccordingToLocale` in `uhabits-core/src/commonMain/kotlin/org/isoron/platform/time/Dates.kt`.
2. **Models, database, and commands** (3,137 lines in 39 files). `Habit`, `Entry`, `Score`, `Streak`, `Frequency`, and `HabitList` (in-memory and SQLite implementations), the repositories, SQL migrations in `uhabits-core/assets/main/migrations`, and the command pattern (`CommandRunner`, `CreateRepetitionCommand`) through which every change to the data goes.
3. **Import, export, preferences, and tasks** (1,428 lines in 16 files). Importers (Loop, Rewire, Tickmate, HabitBull), the CSV exporter, `Preferences` over its `Storage` interface, and a coroutine-based `TaskRunner`.
4. **Screen logic** (2,222 lines in 24 files, including callbacks, `NotificationTray`, and `WidgetBehavior`). For each screen there is a behavior or presenter that decides what a user action does, and a state class that describes what to draw: `ListHabitsBehavior` and `ListHabitsPresenter` produce `ListHabitsState`; `ShowHabitPresenter` produces `ShowHabitState`; `HistoryCardPresenter` handles date taps in the history editor. They talk to the UI only through small screen interfaces, which the platform implements.
5. **Canvas-drawn views** (`uhabits-core/src/commonMain`, 880 lines in 7 files): `Ring`, `CheckmarkButton`, `NumberButton`, `HabitListHeader`, `HistoryChart`, `BarChart`, and `Theme`. They draw through `Canvas`, so the same code renders on Android and in the browser. View tests compare the output with the reference PNGs in `uhabits-core/assets/test/views`.

The platform code (activities, views, notifications) is the view layer. It implements the screen interfaces, renders the state objects, and forwards user input to the behaviors.

## How a user action flows

    tap on a checkmark
      -> platform view calls ListHabitsBehavior.onToggle
      -> behavior builds a CreateRepetitionCommand and hands it to CommandRunner
      -> the command changes the HabitList (SQLite) and listeners are notified
      -> platform asks ListHabitsPresenter for a fresh ListHabitsState
      -> platform re-renders

Business rules (scores, streaks, frequencies, what "done" means, the day-change offset) live in layers 2–4. A rule that shows up only in an activity probably belongs in `uhabits-core`, with a test.

## Platform source sets

| Source set | Contents | Lines (at `82c1ff28`) |
|---|---|---|
| `uhabits-core/src/commonMain` | layers 1–5 | 8,888 in 102 files |
| `uhabits-core/src/jvmMain` | JVM and Android actuals (`JavaDatabase`, `JavaCanvas`) plus `DateUtils`, `ReminderScheduler`, and `MidnightTimer` | 1,082 in 13 files |
| `uhabits-core/src/jsMain` | browser actuals (sql.js, jszip, HTML canvas) | 700 in 7 files |
| `uhabits-core/src/iosMain` | iOS actuals: `format`, `computeToday`, `getFirstWeekdayNumberAccordingToLocale`, `ZipReader`, and `ZipWriter` | 377 in 3 files |
| `uhabits-core/src/commonTest` | tests that run on every platform | 6,353 in 56 files, 274 tests |
| `uhabits-core/src/jvmTest` | tests of JVM-specific code | 792 in 7 files, 25 tests |
| `uhabits-core/src/iosTest` | placeholders for `TestPlatformHelper` and `TestDatabaseHelper` until the database and canvas actuals exist | 41 in 1 file |

Put new code in `uhabits-core/src/commonMain` unless it needs an operating-system API. If it does, define a small interface in layer 1 (or an `expect` declaration) and implement it per platform. `uhabits-core/src/commonMain` has no `java.*` or Android imports.

## Tests

`uhabits-core/src/commonTest` is the main safety net. It runs on the JVM (`./gradlew :uhabits-core:jvmTest`), in the browser, and on the iOS simulator (`./gradlew :uhabits-core:iosSimulatorArm64Test`, macOS only). Platform-specific helpers (a test database, a test canvas, fonts) are provided per platform from `TestPlatformHelper.kt` and `TestDatabaseHelper`. Behaviors and presenters are tested with Mokkery mocks and an in-memory `HabitList` (`BaseUnitTest`). View tests render into a test canvas and compare with a reference PNG (tolerance: 1% average luminosity). `uhabits-android` holds the instrumented tests; see `docs/TEST.md`.

## Dependency injection

`uhabits-core` classes are annotated with kotlin-inject (`@Inject`, compile-only). The Android app builds the object graph with kotlin-inject components: `HabitsApplicationComponent` and `HabitsActivityComponent`. Other platforms may wire the same classes by hand.

## Adding a new platform

1. Add the target in `uhabits-core/build.gradle.kts` and the matching main and test source sets.
2. Provide the `expect` declarations and implement `Database`, `FileOpener`, `Canvas`, `Image`, `LocalDateFormatter`, and `Preferences`. The JS target is the shortest example.
3. Provide the test helpers in `TestPlatformHelper.kt` and `TestDatabaseHelper`, and make the whole `uhabits-core/src/commonTest` suite pass before writing any UI.
4. Write the view layer: implement the screen interfaces, render the state objects, and forward input to the behaviors.
