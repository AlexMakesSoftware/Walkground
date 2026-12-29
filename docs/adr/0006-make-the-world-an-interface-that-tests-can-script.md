# 6. Make the world an interface that tests can script

**Status:** accepted, 29 December 2026

## Context

`World` made everything from one seed. A test that needed a steady climb, or a tree in a certain place, had to generate worlds and search them for one. That hid what was being tested, could miss the awkward case, and broke when world generation changed.

Trees, ground cover, mushrooms and the choice of animal were extension functions, which can't be replaced. The code that created an animal made its own random numbers, so a test couldn't supply them.

## Decision

- **Make `World` an interface.** The app uses `GeneratedWorld`, made from a seed. Tests can use `ScriptedWorld`, which holds the values it's given and is plain otherwise.
- **Put in the interface only what a world decides:** the path, the ground's height, the biomes, the season, and what's on each strip. Anything worked out from those, such as the colours at a point or the ground as drawn, stays an extension function, so it works the same in both.
- **Keep a seed in the interface** for small variations in the surface, such as the speckle in the ground's colour. `ScriptedWorld` fixes it, and no test should depend on it.
- **Give the code that creates an animal its random numbers,** through the `Randomiser` interface. `GeneratedWorld` first rolls for whether there is an animal at all, so a test can create one without that roll.
- **Keep `ScriptedWorld` and `FixedRandomiser` in `:world`'s test fixtures,** out of the released app.

## Options not taken

- **Pass settings into the one `World` class:** test-only choices would end up in the app.
- **A mocking library:** each test would have to say how the world answers, instead of what's in it.
- **A list of rolls for tests, in order:** it breaks as soon as the code asks for them in a different order.

## Consequences

- Something new that a world decides must be added to the interface and to both worlds.
- `ScriptedWorld` must stay simple. If it starts working things out, it needs tests of its own.
- The order in which `GeneratedWorld` draws its random numbers still decides which world a seed gives.
