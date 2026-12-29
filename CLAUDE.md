# Walkground

An Android live wallpaper: a slow walk through generated low-poly landscapes. Spec in `fn_spec.md`, design in
`design/proposal.md`, decisions in `docs/adr/`.

## No personal details

This repository will become public, history included. Never put these in a file, commit message, branch name, issue or
pull request:

- real names, email addresses or places
- paths from anyone's home folder, or details of their machines and network
- device serial numbers, or raw phone logs and bug reports; copy out only the lines that matter
- signing keys, passwords or tokens

Say "the maintainer" where a person must be mentioned. Commits use the GitHub username and its noreply address, already
set in this repository's git config; don't change it.

## Build and check

Needs a full JDK 17 or later (a JRE has no compiler) and the Android SDK with platform 36 and build tools 36.0.0. Point
`ANDROID_HOME` at the SDK, and `JAVA_HOME` at the JDK if it isn't the default Java. Then, from the repository root:

```
./gradlew assembleDebug        # build; the APK lands in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests: quick, run them every time
./gradlew systemTest           # system tests: slow, run only when asked
./gradlew lintDebug            # lint; any warning fails it
```

These cover both modules:

- `world`: what's in the world and how it behaves. It can't use `Mesh`, OpenGL or Android (ADR 5).
- `app`: turning that into triangles, drawing them, and everything to do with Android. Tests that build triangles go here.

Run the system tests only when the maintainer asks for them. If a change seems to need them, say so and let the maintainer
decide. Never put a long-running or on-screen check in the unit tests: propose a system test instead, and only if it's
essential.

### Unit tests

Supply the trees, slope, biome or animal that the test needs. Don't generate a `World` and hope it contains the right
case: use one only when the generated landscape is itself what's being tested.

To judge a test, break the code it covers in a scratch copy, and see whether the test fails.

### System tests

There are none at present. A system test is marked `@Category(SystemTest::class)`.

- Never add or change one without the maintainer. First propose, in plain English: what fault it would catch, who would
  notice, why a unit test can't catch it, and how long it takes. Then wait for a yes.
- Write it with the maintainer, one test at a time.
- Show it failing on a deliberately broken version before keeping it.

## Testing on a phone

Before any test on a real phone, stop it sleeping and locking, or the test fails part-way:

1. Note the current values: `adb shell settings get global stay_on_while_plugged_in` and
   `adb shell settings get system screen_off_timeout`.
2. Run `adb shell svc power stayon true` and `adb shell settings put system screen_off_timeout 1800000` (30 minutes).
   Both are needed: the first stops working while a test pretends the phone is unplugged.
3. If the phone is already locked, ask the maintainer to unlock it. Never try to get past the lock.
4. Leave checks that turn the screen off until last, because they may lock the phone.
5. Put both values back afterwards with `settings put`, even if the test fails.

## Agent skills

### Issue tracker

Tickets are GitHub Issues, handled with the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

The five default labels, unchanged. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
