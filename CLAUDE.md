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
./check.sh                     # unit tests, lint and a release compile: run before every commit
./gradlew assembleDebug        # build; the APK lands in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests: quick, run them every time
./gradlew systemTest           # system tests: slow, run only when asked
./gradlew lintDebug            # lint; any warning fails it
```

In a fresh clone, run `git config core.hooksPath .githooks` once, so that a push runs `check.sh` first.

These cover both modules:

- `world`: what's in the world and how it behaves. It can't use `Mesh`, OpenGL or Android (ADR 5).
- `app`: turning that into triangles, drawing them, and everything to do with Android. Tests that build triangles go here.

Run the system tests only when the maintainer asks for them. If a change seems to need them, say so and let the maintainer
decide. Never put a long-running or on-screen check in the unit tests: propose a system test instead, and only if it's
essential.

### Unit tests

Don't generate worlds from fixed seeds and check whatever turns up. It hides what's being tested, can miss the awkward
case, and breaks when world generation changes.

- Set the scene yourself: supply the slope, biome, trees or animal that the test needs. Generate a world from a seed only
  when the generated landscape is itself what's being tested, or for a one-off search for faults that you don't keep.
- Give code its random numbers from outside, so that a test can supply predictable ones.
- Use `ScriptedWorld` and `FixedRandomiser` for this, in `world/src/testFixtures`. When a test needs to script something
  that `ScriptedWorld` doesn't take yet, add it there, but only as a value it's given.
- `check.sh` fails if a test file uses a seed and isn't on the list in `check-test-seeds.sh`.
- To judge a test, break the code it covers in a scratch copy, and see whether the test fails.

### Checking how things look

- If it has a right answer, such as feet at ground height or nothing inside a tree trunk, make it a unit test on the
  positions or triangles.
- Otherwise it's looked at on the phone, and the maintainer judges the look and the movement. Write the scene into the
  ticket, so the check can be repeated.
- In a debug build, the settings page has a Diagnostics section: it makes one kind of animal or landscape turn up all
  the time, or stops animals leaving. Choices take effect when a preview is opened. `./phone.sh choose` sets the same
  choices, and also the walking speed, which reaches the applied wallpaper too, straight away if the home screen is
  showing. It lives in `app/src/debug`, so it isn't in a release.
- Scripted scenes are #44. Until then, force anything Diagnostics can't with a temporary change, and never commit it.
- Don't compare screenshots automatically.

### System tests

There are none at present. A system test is marked `@Category(SystemTest::class)`.

- Never add or change one without the maintainer. First propose, in plain English: what fault it would catch, who would
  notice, why a unit test can't catch it, and how long it takes. Then wait for a yes.
- Write it with the maintainer, one test at a time.
- Show it failing on a deliberately broken version before keeping it.

## Testing on a phone

Use `./phone.sh` for any check on a real phone, instead of your own `adb` commands. Run it without a command to see what
each one does.

1. `./phone.sh start`. If it says the phone is locked, ask the maintainer to unlock it. Never try to get past the lock.
2. `install`, `choose`, `preview`, `screenshots` and `record`, as needed. Captures are only ever of Walkground's own preview
   or settings page. If a notification pops up or another app shows, the capture is deleted: take it again.
3. `./phone.sh finish`, even if the check fails. It puts the phone's settings and Diagnostics back.

Never turn the phone's screen off, because that may lock it, unless the maintainer has agreed to it for that check. Leave
any such check until last. To hide the applied wallpaper and show it again, open another screen and go back to the home
screen.

## Agent skills

### Issue tracker

Tickets are GitHub Issues, handled with the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

The five default labels, unchanged. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
