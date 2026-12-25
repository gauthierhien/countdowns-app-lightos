# Countdowns

The days, hours and minutes left before what you are waiting for, on the Light Phone III.

<p align="center">
  <img src="screenshots/1-detail.png" width="32%" alt="A concert in 4 days and 5 hours">
  <img src="screenshots/3-list.png" width="32%" alt="The list of countdowns, soonest first">
  <img src="screenshots/4-nightstand.png" width="32%" alt="Nightstand mode, with large figures drawn sideways">
</p>

**[Get Countdowns on the Light Tool Library](https://tools.thelightphone.com/tools/gauthierhien-countdowns)**

## What it does

- **Opens on what comes next.** The next countdown fills the screen. Swipe or use the arrows to move to the others.
- **A timeline.** Upcoming countdowns first, past ones above when you scroll up.
- **Nightstand mode.** One countdown in large figures, drawn sideways for a phone lying on its side.
- **Repeat.** Every day, week, two weeks, month or year.
- **Tidies up after itself.** Delete When Past removes a countdown a day after it has passed.
- **Familiar pickers.** Dates and times are set the way they are in the LightOS Calendar.

## Privacy

Everything stays on your phone, in a single file. The tool declares no permission and makes no network request: no account, no analytics, no tracking.

## Build from source

You need JDK 17 and the Android SDK, with `JAVA_HOME` and `ANDROID_HOME` set.

```bash
./gradlew :tool:testDebugUnitTest :tool:assembleDebug
```

The APK is written to `tool/build/outputs/apk/debug/`. To put it on a Light Phone III, see [sideloading](docs/sideloading).

## Built with the Light SDK

Countdowns is a community tool for LightOS, not made by Light. Its code is in [`tool/`](tool). The rest of this repository is the [Light SDK](https://github.com/lightphone/light-sdk) it is built against; to make your own tool, start there.

## License

MIT, see [LICENSE](LICENSE).
