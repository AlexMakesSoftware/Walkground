# Walkground: design proposal

**Status:** agreed, 26 December 2026. The main decisions are recorded in [`docs/adr`](../docs/adr/).
**Source:** [`fn_spec.md`](../fn_spec.md)

Walkground is an Android live wallpaper that shows a slow walk through a made-up landscape, different each time. It works offline, is meant for F-Droid, and must be light on battery.

## 1. Decided

| Subject | Decision |
|---|---|
| Look | Low-poly 3D (faceted shapes, flat colours) |
| First environment | Walk-through only. Side-scrolling and fly-over wait until it's proven |
| New worlds | A new one each time the wallpaper is applied or restarted, or a landscape is turned on or off. No "New world" button in the app |
| Preview | Shows the same style of scene, not the exact world you'll get |
| Settings | Speed, level of detail, realistic movement, speed changes on hills and which landscapes appear, shared by all environments |
| Biomes | Seven, listed in section 2. The walk moves to a new one about every two and a half minutes. Forest, snow and hot places can each be turned off. The meadow is always there |
| Water | Not yet. Look at it again after the battery test |
| Paths | Vary along the way: bare earth, worn grass, plain grass |
| Mountains | More facets than the first version, with patchy snow |
| Season | Picked at random for each world. Matching the real time of year is a possible later option |
| Movement | A walk, with a slight sway and bob in time with the steps, slower uphill and faster downhill. Each can be turned off |
| Battery Saver mode | Shows a still frame, and moves again when Battery Saver goes off |
| Battery limit | See section 6 |
| Licence | GPL-3.0-or-later |
| Lock screen | Left entirely to Android. No switch in our app |
| Home-screen swipes | Ignored for now |
| Battery | Comes first. Build one environment, then measure it before adding more |
| Test phone | Samsung Galaxy A33 |
| Name | Walkground, for now |
| Permanent app ID | `io.github.alexmakessoftware.walkground`. It can't change after release without users reinstalling |

## 2. The prototype

Open [`walkthrough-poc.html`](walkthrough-poc.html) in a browser. It's one file, with no downloads or setup.

![Eight generated scenes](walkthrough-stills.png)

It's throwaway code for judging the look and the movement. "New world", the biome controls, the frame rate limit and the clock overlay are there only to help you judge; they aren't proposed app features.

**It doesn't tell us** how much battery an Android version would use, or how smoothly it would run on the A33.

### Biomes

A *biome* is a type of landscape with its own plants, ground and colours, in the sense Minecraft uses the word. The prototype has seven. Each can only lead to a believable neighbour:

```
Snowy pines ── Pine forest ─┬─ Birch wood ─┬─ Meadow ── Savanna ── Desert
                            └── Woodland ──┘
                 (Birch wood and Woodland also join each other)
```

The walk passes gradually from one to the next, so a world that stays applied for weeks doesn't keep showing the same scenery. This happens every 170 m, about two and a half minutes at the default speed. The season changes the greenery and sky in the birch wood, woodland and meadow, and has little or no effect in the others.

## 3. Proposed technical design

Agreed: Kotlin, OpenGL used directly, and a 30 frames a second cap.

### Flow

```
Settings screen ──> Android's own preview ──> user applies it
      │                                              │
      └── speed, detail ──> saved settings ──> wallpaper service
                                                     │
                         visible? ── no ──> stop drawing completely
                                 └─ yes ──> move forward, draw, wait for next frame
                                                     │
                                  every 16 m: build one strip ahead,
                                  discard one behind
```

### Choices

| Choice | Recommendation | Why | Not taken |
|---|---|---|---|
| Language | Kotlin | Standard for Android | Java; C++, which complicates the build for little gain here |
| Drawing | OpenGL ES 3.0, called directly | Google's figures for November 2025 suggest about 99.5% of active handheld devices have it. It can draw many copies of one shape cheaply, if we need that | ES 2.0 (reaches the last 0.5%, fewer ways to save work); Vulkan (much more code); a game engine (larger app, more to build for F-Droid) |
| Lighting | Worked out once, when scenery is built, and stored as colours | Very little work per frame | Live lighting and shadows |
| Scenery | Built in 16 m strips from a random seed. About 12 strips exist at once | Memory stays level however long it runs | One large world that loops |
| Distance | Scenery fades into haze matching the sky | New strips appear unseen, and there's less to draw | Drawing further away |
| Frame rate | 30 a second at most, drawing on every 2nd refresh of a 60 Hz screen or every 3rd at 90 Hz | Even spacing looks smooth. Slower rates to try on the A33 are 22.5 or 18 at 90 Hz, and 20 at 60 Hz | A flat 20 at 90 Hz, which can't be evenly spaced; following the screen's full rate |
| Settings storage | Android's built-in preferences | Two values | A database |
| Libraries | None beyond Android and Kotlin, if practical | Simple F-Droid build | |

### Lifecycle

- **Hidden or screen off:** no drawing, no timers, no building of scenery. No wake locks or background service.
- **Visible again:** carries on from where it stopped.
- **Rotated or resized:** same world, new view shape.
- **Graphics lost:** rebuilds the scenery from the seed held in memory.
- **Battery Saver on, or the phone very hot:** one still frame, then no drawing until that ends.
- **Phone or app restarted:** a new world.

### Keeping the work low

- Colours and lighting are worked out once per strip, never per frame. No textures, live shadows, transparency or after-effects.
- Strips outside the view aren't drawn. Swaying is done by the graphics chip, so off-screen plants cost nothing on the processor.
- Strips are built off the drawing thread, one at a time, and their memory is reused.
- On Android 10 and later, we listen for the phone's heat warnings. When it's very hot, the walk holds still until it cools. The settings screen says so: Android blocks a pop-up message from an app that can't send notifications. The walk adds little load, so the heat probably has another cause. Older versions don't offer this.
- The frame rate doesn't vary with the scene. The walk changes speed only gently, so changes in the frame rate would only show up as stutter. It would change only for a slow phone.
- **Depth precision:** mountains and clouds must be drawn with their own near and far limits. The prototype first shared one range with the path, and hidden faces showed through the peaks as dark lines.

**Why scenery is built during the walk, not all at the start:** the walk has no end, so building everything first would mean a fixed loop that visibly repeats and takes more memory. The cost is small: in a desktop browser a strip typically took 2 ms, once every 13 seconds at the default speed. The phone will be slower, and the battery test must confirm it's still negligible.

### Size of the scene

The prototype draws up to about 58,000 triangles in 24 draw calls (separate instructions to the graphics chip) at medium detail (the most seen across 25 test worlds). I expect the A33 to manage that, but only a test on the phone will show it. A strip averages about 235 KB, so all of them together take roughly 3 MB.

## 4. Changes made to the spec

`fn_spec.md` now says that the first release has the walk-through only, and that Android's wallpaper screen controls the lock screen.

**What the lock-screen decision means in practice:** we can't guarantee "off by default". No public Android call was found that lets an app choose the screen for a live wallpaper. Where no separate lock picture is set, Android may show Walkground there too; it did on an Android 8.0 emulator. On the A33 (Android 16) the picker offers home, lock or both, and choosing home only left the lock screen's own picture in place.

## 5. Order of work

| Ticket | Result |
|---|---|
| **Done:** [1. Bare wallpaper](https://github.com/AlexMakesSoftware/Walkground/issues/1) | A plain sky runs as a wallpaper on the A33 and stops completely when hidden |
| **Done:** [2. Lie of the land](https://github.com/AlexMakesSoftware/Walkground/issues/2) | Path, ground, seasons and biomes as tested code, with nothing drawn yet |
| **Done:** [3. Plants and strips](https://github.com/AlexMakesSoftware/Walkground/issues/3) | Plants, rocks, mountains and clouds, built in strips. Also tested code, with nothing drawn yet |
| **Done:** [4. Draw the walk](https://github.com/AlexMakesSoftware/Walkground/issues/4) | The prototype's scene on the phone |
| **Done:** [5. Battery test](https://github.com/AlexMakesSoftware/Walkground/issues/5) | **Decision: carry on.** Drawing costs about 1.2 percentage points more battery an hour than a still picture on the A33. That's within the limit of 2, but over the aim of 1 |
| **Done:** [6. Settings](https://github.com/AlexMakesSoftware/Walkground/issues/6) | An app icon, speed, level of detail, and a button straight to Android's preview. On the A33, live wallpapers are hidden in a menu in the wallpaper screen, so people can't be expected to find Walkground there |
| **Done:** [10. Battery Saver and heat](https://github.com/AlexMakesSoftware/Walkground/issues/10) | A still frame in Battery Saver or when the phone is very hot. This ticket and the next two replace ticket 7 |
| **Done:** [11. Closed previews keep memory](https://github.com/AlexMakesSoftware/Walkground/issues/11) | Android keeps closed previews, so Walkground lets go of their scenery. Each now costs about 13 KB instead of 0.8 MB |
| **Done:** [13. Hills along the path](https://github.com/AlexMakesSoftware/Walkground/issues/13) | Hills up to 24 m from dip to crest, added to the prototype too. Fallen logs lie along the slope |
| **Done:** [14. Mushrooms along the path](https://github.com/AlexMakesSoftware/Walkground/issues/14) | A small cluster beside the path, about once in 3 strips since #26. In the app only, not the prototype |
| **Done:** [15. Realistic movement and hill speed](https://github.com/AlexMakesSoftware/Walkground/issues/15) | A slight sway and bob in time with the steps, and a walk that slows uphill and speeds up downhill. Each has its own setting. In the app only, not the prototype |
| **Done:** [17. A bird on a log](https://github.com/AlexMakesSoftware/Walkground/issues/17) | A bird sometimes waits on a log, and since #25 on the ground too. It flies off across the path as the walker comes near. In the app only, not the prototype |
| **Done:** [18. Rabbit and lizard](https://github.com/AlexMakesSoftware/Walkground/issues/18) | Each waits on or beside the path in the biomes it lives in, then runs away across it. All the animals together come about once in 3 strips since #26. In the app only, not the prototype |
| **Done:** [19. Squirrel that hides behind trees and boulders](https://github.com/AlexMakesSoftware/Walkground/issues/19) | In the snowy pines, pine forest, birch wood and woodland, a red squirrel waits near a tree, then runs behind it and is gone. It shares the 1 in 3 chance with the other animals. In the app only, not the prototype |
| **Done:** [23. Keep slow system tests apart from the unit tests](https://github.com/AlexMakesSoftware/Walkground/issues/23) | The unit tests take about 8 seconds. The wide checks over many worlds have their own command, `systemTest`, which takes about 2 minutes |
| **Done:** [24. Simplify how the squirrel hides](https://github.com/AlexMakesSoftware/Walkground/issues/24) | The squirrel runs straight for the back of a nearby tree and isn't drawn past the middle of the trunk. This replaces a slow search that can delay the opening. Then animals become twice as common, about one every 5½ minutes |
| **Done:** [25. Simplify the bird, and let it wait on the ground too](https://github.com/AlexMakesSoftware/Walkground/issues/25) | The bird waits on the strip's log, or on the ground beside the path if there isn't one. About 1 bird in 5 is on a log. Its flight no longer checks for hills, and it has fewer tests |
| **Done:** [26. Make animals and mushrooms easier to spot](https://github.com/AlexMakesSoftware/Walkground/issues/26) | The animals together, and the mushrooms where they grow, each come about once in 3 strips, or every 40 seconds at the default speed. Mushrooms are half as big again, at 12 to 27 cm tall |
| **Done:** [22. Choose which kinds of landscape appear](https://github.com/AlexMakesSoftware/Walkground/issues/22) | Switches for forest, snow and hot places. Changing one starts a new walk when the wallpaper is next shown. In the app only, not the prototype |
| **Done:** [20. Birds in trees](https://github.com/AlexMakesSoftware/Walkground/issues/20) | Where a tree other than a cactus stands within 7 m of the path, half the birds perch in one, anywhere on the side facing the path. They're 50 cm long, and leave when the walker is 18 m away. There are no more birds than before. In the app only, not the prototype |
| **Done:** [21. Side paths](https://github.com/AlexMakesSoftware/Walkground/issues/21) | About once every 10 minutes, a path leaves the main one, or joins it, curving gently to or from the side. The ground is cut along it (see [ADR 7](../docs/adr/0007-cut-the-grounds-triangles-along-side-paths.md)). In the app only, not the prototype. |
| [12. Soak test](https://github.com/AlexMakesSoftware/Walkground/issues/12) | Long runs on the A33, plus restarts, rotation and Android 8.0 |
| [8. F-Droid release](https://github.com/AlexMakesSoftware/Walkground/issues/8) | Licence files, listing and a build from published source |

[Ticket 9](https://github.com/AlexMakesSoftware/Walkground/issues/9) is settled: we publish without registering with Google, and F-Droid signs the app. See [ADR 4](../docs/adr/0004-publish-without-registering-with-google.md).

After that, decide on water, more biomes, or the next kind of environment.

## 6. Testing

- **Automatic tests:** the same seed gives the same world; strips join without gaps; trees stay off the path; the number of strips stays fixed.
- **On the A33 (Android 16):** battery use against a still wallpaper under the same conditions; processor and graphics load; frame timing; memory; temperature; and proof that drawing stops when hidden.
- **During the battery test:** keep the phone unplugged, and stop the screen from dimming. The A33 can dim for up to 20 seconds before it switches off, which would skew the figures. If the cost is too high, try it without antialiasing first: it's one constant in `RenderThread`. In a debug build, the drawing thread used 8 to 10 ms of processor time a frame, over half of it outside our own drawing code.
- **Long runs:** an hour at 50 times normal speed on the A33, then hiding and showing the wallpaper over and over, to look for slowing down or growing memory. See [ticket 12](https://github.com/AlexMakesSoftware/Walkground/issues/12).
- **Results** are written up in the repository, including any limits found on particular phones.
- **Battery limit:** at most 2 percentage points more per hour than a still wallpaper, with the home screen showing constantly and the same brightness. Aim for under 1. If the home screen is visible for 30 minutes a day in total, the limit works out at about 1% of the battery a day. This is our own figure: a search found no agreed standard, and the published percentages gave no traceable measurements.
- **Android 8.0:** emulator only, stated in the release notes. An emulator can't show speed or battery use on old phones.

## 7. Licence

GPL-3.0-or-later. Anyone who distributes a modified version must publish its source under the same licence. MPL-2.0, Apache-2.0 and MIT were considered; each would allow some or all of a modified version to be closed.

## 8. Still open

- **Rotating the applied wallpaper on a phone.** The A33's home screen didn't rotate during testing. Ticket 12 covers it.
- **Recovering from a real graphics driver failure.** Only a simulated loss has been tested, including one part-way through a walk: the same world came back at the same place.
