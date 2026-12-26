# 1. Draw directly with OpenGL ES 3.0

**Status:** accepted, 26 December 2026

## Context

Walkground draws low-poly 3D scenes with flat colours and no textures or live lighting. It must be light on battery, run on Android 8.0 and later, and build from source for F-Droid.

## Decision

Call OpenGL ES 3.0 directly from Kotlin, with no game engine or graphics library. Devices without ES 3.0 aren't supported.

## Options not taken

- **OpenGL ES 2.0:** enough for the current look, and reaches slightly more devices. Google's distribution figures for November 2025 suggest only about 0.5% of active handheld devices stop at 2.0. ES 3.0 can draw many copies of one shape cheaply, which may help save battery.
- **Vulkan:** much more code for a scene this simple.
- **A game engine:** a larger app, and more to build and check for F-Droid.

## Consequences

- We write and maintain the drawing code ourselves.
- Changing this later means rewriting the drawing code, but not the world building.
