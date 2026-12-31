# Walkground

An Android live wallpaper: a slow walk through made-up low-poly landscapes, different each time. It works offline and needs Android 8.0 or later. It hasn't been released yet.

![Four scenes from Walkground](docs/screenshots.jpg)

It only draws while you can see it. While it's showing, it used about 1.2% of the battery an hour more than a still picture on a Samsung Galaxy A33.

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

## How it was made

Built with [Claude Code](https://claude.com/claude-code), working from a written spec and designs agreed ticket by ticket. Core logic developed test-first (TDD), manually reviewed (after an automated review), and often reworked as a result. The look and movement were judged by hand on a real phone. Using the [Matt Pocock skills](https://github.com/mattpocock/skills) for software development.
