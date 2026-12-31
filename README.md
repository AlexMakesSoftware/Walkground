# Walkground

An Android live wallpaper: a slow walk through made-up low-poly landscapes, different each time. It works offline and needs Android 8.0 or later.

![Five scenes from Walkground](docs/screenshots.jpg)

It only draws while you can see it. While it's showing, it used about 1.2% of the battery an hour more than a still picture on a Samsung Galaxy A33.

## Install

Download the APK, such as `walkground-0.1.0.apk`, from the [releases page](https://github.com/AlexMakesSoftware/Walkground/releases), and open it on your phone. You don't need to sign in. It isn't on [F-Droid](https://f-droid.org/) yet.

To check that a download is ours, run `apksigner verify --print-certs` on it (`apksigner` comes with the Android SDK's build tools). The certificate's SHA-256 digest should be:

```
cc3a3f260b78df053cfeb9a0843fc99b556dafdacbc5dcddd0462295e2ada116
```

- **Android will ask you to allow the install.** It asks you to let your browser, or whichever app you opened the file with, install apps.
- **Google may offer to scan it.** Android may say it doesn't recognise the app and offer to send it to Google. Walkground works the same either way.
- **Updates don't come by themselves.** Walkground has no internet access, so it can't check for them. Download the newer APK and open it, which keeps your settings. Or [use Obtainium](#install-with-obtainium), which tells you about them.
- **From 2027, there may be an extra step.** You may need to turn on "Allow apps from unverified developers" in Developer options. You only do this once, but it includes a 24-hour wait. When asked how long to allow them for, choose indefinitely, or updates will fail.

The extra step is there because we won't register with Google, which wants the developer's legal name and address. See [ADR 4](docs/adr/0004-publish-without-registering-with-google.md). Why we sign releases ourselves is in [ADR 8](docs/adr/0008-sign-releases-and-offer-them-on-github.md).

### Install with Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) is a free app that installs other apps from places like GitHub, and tells you when there's a new version.

1. Install Obtainium, from [F-Droid](https://f-droid.org/packages/dev.imranr.obtainium.fdroid/) or its own [releases page](https://github.com/ImranR98/Obtainium/releases).
2. Open it and go to **Add app**.
3. Under **App source URL**, paste `https://github.com/AlexMakesSoftware/Walkground`, and tap **Add**.
4. On Walkground's page in Obtainium, tap **Install**. If Android asks, allow Obtainium to install apps.

When there's a new version, tap **Update** on the same page. If you've already installed Walkground from the releases page, you can still add it to Obtainium without uninstalling it.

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

## Make a release

This is for the maintainer, as it needs the signing key.

1. Set `versionName` and `versionCode` in `app/build.gradle.kts`, and write the release notes in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
2. Commit, then tag that commit `v<version>` and push the tag.
3. Log in with `gh auth login`, set `ANDROID_HOME` as for a build, and set `WALKGROUND_KEYSTORE` to where the key is.
4. In a terminal, run `./release.sh <version>`, for example `./release.sh 0.1.0`. It builds from the tag on GitHub, asks for the key's password, signs the APK and creates a draft release. With `--dry-run`, it stops before the draft. Either way, it prints where the signed APK is.
5. Download the draft's APK and try it, then publish the draft on GitHub.

## How it was made

Built with [Claude Code](https://claude.com/claude-code), working from a written spec and designs agreed ticket by ticket. Core logic developed test-first (TDD), manually reviewed (after an automated review), and often reworked as a result. The look and movement were judged by hand on a real phone. Using the [Matt Pocock skills](https://github.com/mattpocock/skills) for software development.

## Licence

GPL-3.0-or-later. See [`LICENSE`](LICENSE).
