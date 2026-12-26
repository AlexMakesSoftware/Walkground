# Ticket 1: Bare wallpaper

**Status:** agreed 26 December 2026, not started.
**Design:** [`../proposal.md`](../proposal.md)

## Why

Before moving the scenery to Android, prove the part everything rests on: a wallpaper that runs on the Galaxy A33, draws evenly, and does nothing at all when it can't be seen.

## Result

Walkground appears in Android's wallpaper picker. Applying it shows a plain blue-to-cream sky that brightens and dims very slowly, so movement is visible. There's no scenery and no settings screen.

## Flow

```
Android ──> WalkgroundService ──> its engine ──> RenderThread ──> SkyRenderer ──> screen
                                     │                │
                 visible / hidden ───┘                └── FramePacer: draw on this refresh?
```

All of it is new.

## Names

| Name | What it is |
|---|---|
| `WalkgroundService : WallpaperService` | What Android starts. `onCreateEngine(): Engine` |
| `WalkgroundEngine : Engine` | One running wallpaper. Passes on Android's surface, visibility and destroy calls |
| `RenderThread` | Owns the graphics connection and draws. `resume()`, `pause()`, `surfaceReady(surface: Surface, width: Int, height: Int)`, `surfaceLost()`, `finish()` |
| `FramePacer(maxFramesPerSecond: Int)` | Picks which screen refreshes to draw on. `refreshesPerFrame(screenRefreshRate: Float): Int` |
| `SceneRenderer` (interface) | Anything that can draw a scene. `onGraphicsReady()`, `onResized(width: Int, height: Int)`, `draw(elapsedSeconds: Float)` |
| `SkyRenderer : SceneRenderer` | The plain sky |

`RenderThread`, `resume` and `pause` follow common Android usage. The rest are ordinary descriptive names.

## Judgement calls

| Choice | Not taken | Undo cost |
|---|---|---|
| Our own drawing thread | `GLSurfaceView`, which is made for app screens and needs workarounds inside a wallpaper | Moderate |
| Timing from Android's `Choreographer` (its screen-refresh signal) | A timer, which drifts against the screen and stutters | Cheap |
| OpenGL ES 3.0 required in the manifest | ES 2.0 | Cheap now, moderate later |
| No libraries beyond Kotlin and Android | AndroidX | Cheap |
| App ID `io.github.alexmakessoftware.walkground` | | **Can't be changed after release** |

**Blast radius:** none. This is a new project.

## Tests

Automatic:
- `FramePacer` at 30 a second gives 2 at 60 Hz, 3 at 90 Hz and 4 at 120 Hz. It never goes above the cap (75 Hz gives 3) and never returns less than 1.

By hand, on the A33:
- Previewing, applying and replacing it all work, ten times in a row.
- Drawing stops when an app covers it, and when the screen is off. Check with a temporary log line per frame.
- It resumes without being applied again.
- It survives rotation, being killed by the system, and a restart.
- **Lock screen:** note what Samsung's picker offers, and whether Walkground shows when there's no separate lock picture.

On an Android 8.0 emulator: it applies, draws and resumes.

## Needed first

- A first commit on `main`, so the ticket can have its own worktree.
- The Android SDK: platform 36, its build tools, and an emulator with an Android 8.0 image.
- USB debugging turned on, on the A33.

## Who builds it

`opus`. There isn't much code, but starting, stopping and losing the drawing surface across threads is easy to get subtly wrong.
