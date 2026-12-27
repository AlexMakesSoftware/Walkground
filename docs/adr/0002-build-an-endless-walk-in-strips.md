# 2. Build an endless walk in strips

**Status:** accepted, 26 December 2026. Cost checked on a phone, 26 December 2026.

## Context

A new world appears only when the wallpaper is applied or restarted, so one world may stay on screen for weeks. The scenery must not visibly repeat, and memory use must stay level.

## Decision

Build scenery from a random seed in strips 16 m long. As the walk moves on, build one strip ahead and discard one behind. Stop building whenever the wallpaper is hidden.

## Options not taken

- **Build the whole world at the start:** no building work during the walk, but the world would have to be a loop that visibly repeats, and it would take more memory.

## Consequences

- A small burst of work about every 13 seconds at the default speed. In a desktop browser a strip typically took 2 ms. On a Galaxy A33 it takes 31 to 49 ms, about 1% of the processor time spent drawing.
- Strips must be built off the drawing thread, or the movement could stutter.
- Neighbouring strips must work out identical edges, or gaps will show.
