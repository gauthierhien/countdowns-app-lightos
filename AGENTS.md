# Drippin for LightOS

This repo is a clone of [lightphone/light-sdk](https://github.com/lightphone/light-sdk) (remote `upstream`). Drippin lives only in `tool/` (`com.gauthierhien.countdowns`); everything else is the SDK and should stay untouched so `git pull upstream main` keeps working.

## Build and test (command line, no Android Studio)

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 17) ANDROID_HOME=$HOME/Library/Android/sdk
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
```

Emulator: AVD `LP3` (1080 x 1240, API 34, google_apis, no Play Store).

```bash
$ANDROID_HOME/emulator/emulator -avd LP3 -no-audio -no-snapshot-save &
$ANDROID_HOME/platform-tools/adb install -r tool/build/outputs/apk/debug/tool-debug.apk
```

Shut the emulator down when done (`adb emu kill`): it counts as a heavy simulator on the Mac mini.

## Data

One JSON file, `files/shared/countdowns/countdowns.json`, written through `LightFileShare` so the Tool Manager and LightOS backups can be enabled later without a migration. Seed it on the emulator with `adb shell run-as com.gauthierhien.countdowns ...`.

## Rules

- LightOS components first (`com.thelightphone.sdk.ui`), black and white, no images.
- The date/time entry is a temporary typed field (GAU-535) until it is rebuilt after the LightOS Calendar picker.
- The repo stays private until submission to tools.thelightphone.com; publishing steps need Gauthier's OK.
