# 5. Keep the logic in a module that can't see triangles

**Status:** accepted, 28 December 2026

## Context

Two kinds of code make the scenery. The *logic* decides what's in the world and how it behaves: the lie of the land, where plants and animals go, when an animal leaves and how it holds itself. The *shapes* turn those decisions into coloured triangles, held in a `Mesh`.

They used to be mixed together. Finding out which animal was in a strip meant building triangles, and changing how something looked could change what grew next to it, because both drew on the same run of random numbers. Tickets 31 to 33 separated them, but nothing kept them apart: one careless import would tangle them again.

## Decision

- **Put the logic in a Gradle module of its own, `:world`.** It has no dependency on the app or Android, so logic code or tests that use `Mesh`, OpenGL or Android don't compile. Its tests run on plain Java.
- **Leave the shapes in the app,** with the drawing code. A test that builds triangles belongs there too.
- **Give each thing with a random shape its own seed.** The logic picks the seed when it places a tree, rock, tuft, shrub or mushroom. The shape code makes its random numbers from that seed alone, so changing a shape can't change what goes where.
- **Make public only what the app needs.** The rest of `:world` stays `internal`. Animals that both modules' tests look for are found by `:world`'s test fixtures, which can see `internal` code.

What sits on the border:

- **The camera, colours and points** belong to `:world`.
- **The ground's corners and flat faces** belong to `:world`, because animals must stand on the ground as it's drawn. The app only colours them.
- **A size that the logic needs belongs to the logic,** and the shapes use it. Trunk and log radii work this way.
- **Where a bird can perch in a tree is the exception:** the shape code notes the perches as it makes the tree's
  triangles, and passes them to the logic as plain points (ticket 20). Working them out in `:world` would have meant
  moving most of the tree shapes there.

## Options not taken

- **Rely on care, or on a check of the imports:** the compiler already does this, and can't be forgotten.
- **A third module for the shapes:** it would stop them using OpenGL or Android, but that hasn't been a problem, and more code would have to be public.

## Consequences

- `:world` is limited to Java 8's library. Otherwise it could use parts of newer Java that Android 8 doesn't have: they would compile, and lint wouldn't notice, but they'd crash on the phone.
- The mountains, clouds and distant flock are still placed by the code that shapes them, in the app. Nothing in the logic depends on them.
- Both modules use the package `walkground.world`, so an import doesn't show which one something comes from.
