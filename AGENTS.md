# Countdowns for LightOS

This repo is a clone of [lightphone/light-sdk](https://github.com/lightphone/light-sdk) (remote `upstream`). Countdowns lives only in `tool/` (`com.gauthierhien.countdowns`); everything else is the SDK and should stay untouched so `git pull upstream main` keeps working.

`README.md` (with `screenshots/`) presents the tool and is ours: keep our version on upstream merges.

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

Light Phone III (USB cable, developer mode on, Tool Manager open, keys from `device/` uploaded under Developer): `./gradlew :tool:assembleDebug && python3 tool/scripts/upload_tool.py http://lightphone-4422.local:54448 device/auth-key.txt`. `device/` is git-excluded; never commit the auth key.

Shut the emulator down when done (`adb emu kill`): it counts as a heavy simulator on the Mac mini.

## Data

One JSON file, `files/shared/countdowns/countdowns.json`, written through `LightFileShare` so the Tool Manager and LightOS backups can be enabled later without a migration. Seed it on the emulator with `adb shell run-as com.gauthierhien.countdowns ...`.

## Rules

- LightOS components first (`com.thelightphone.sdk.ui`), black and white, no images.
- Date and time use Calendar-style pickers (`Pickers.kt`, GAU-535): month grid, then a keypad filled HH then MM.
- The repo stays private until submission to tools.thelightphone.com; publishing steps need Gauthier's OK.
