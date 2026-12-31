# Walkground

An Android live wallpaper: a slow walk through made-up low-poly landscapes, different each time. It works offline and needs Android 8.0 or later. It hasn't been released yet.

![Five scenes from Walkground](docs/screenshots.jpg)

It only draws while you can see it. While it's showing, it used about 1.2% of the battery an hour more than a still picture on a Samsung Galaxy A33.

## Install

Walkground will be on [F-Droid](https://f-droid.org/), and nowhere else. It isn't there yet.

- **Google may offer to scan it.** Android may say it doesn't recognise the app and offer to send it to Google. Walkground works the same either way.
- **From 2027, there may be an extra step.** You may need to turn on "Allow apps from unverified developers" in Developer options. You only do this once, but it includes a 24-hour wait. When asked how long to allow them for, choose indefinitely, or updates will fail.

The extra step is there because we won't register with Google, which wants the developer's legal name and address. See [ADR 4](docs/adr/0004-publish-without-registering-with-google.md).

## Build

You need a full JDK 17 or later (a JRE has no compiler) and the Android SDK with platform 36 and build tools 36.0.0. Point `ANDROID_HOME` at the SDK, and `JAVA_HOME` at the JDK if it isn't your default Java. Then, from the repository root:

```
./gradlew assembleDebug        # build; the APK lands in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests: quick
./gradlew lintDebug            # lint; any warning fails it
./check.sh                     # unit tests, lint and a release compile: run before every commit
```

In a fresh clone, run `git config core.hooksPath .githooks` once, so that a push runs `check.sh` first.

## Try it on a phone

Plug in a phone with USB debugging on, then:

```
./phone.sh start      # keep the phone awake
./phone.sh install
./phone.sh preview
./phone.sh finish     # put the phone's settings back
```

Run `./phone.sh` without a command to see what else it does, such as taking screenshots or choosing the landscape.

## Find your way around

- `world`: what's in the world and how it behaves. It can't use OpenGL or Android.
- `app`: turning that into triangles, drawing them, and everything to do with Android.
- [`docs/adr`](docs/adr/): the main decisions, and why.

## Version numbers

Version numbers follow [semver](https://semver.org/).

## How it was made

Built with [Claude Code](https://claude.com/claude-code), working from a written spec and designs agreed ticket by ticket. Core logic developed test-first (TDD), manually reviewed (after an automated review), and often reworked as a result. The look and movement were judged by hand on a real phone. Using the [Matt Pocock skills](https://github.com/mattpocock/skills) for software development.

## Licence

GPL-3.0-or-later. See [`LICENSE`](LICENSE).
