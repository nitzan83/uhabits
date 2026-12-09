# Proposed additions to docs/ (draft, not yet applied)

## docs/BUILD.md — new section "Build the iOS app (macOS only)"

Requirements: macOS 15+, Xcode 26, JDK 17, XcodeGen (`brew install xcodegen`).

```bash
./gradlew :uhabits-core:assembleLoopCoreReleaseXCFramework
cd uhabits-ios && xcodegen generate
xcodebuild build -project LoopHabits.xcodeproj -scheme LoopHabits \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

Linux and Windows contributors do not need any of this: the Apple targets are declared in `uhabits-core` but Gradle skips their tasks on other operating systems, so `./gradlew :uhabits-core:jvmTest` and `./gradlew ktlintCheck` work as before.

## docs/TEST.md — new bullet in "Running unit tests"

* The tests in `uhabits-core/src/commonTest` also run on the iOS simulator (macOS only): `./gradlew :uhabits-core:iosSimulatorArm64Test`. Tests that live in `jvmTest` run on the JVM only.
