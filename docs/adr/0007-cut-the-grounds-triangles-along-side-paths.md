# 7. Cut the ground's triangles along side paths

**Status:** accepted, 31 December 2026

## Context

Side paths leave the main path and join it (ticket 21). The ground is flat triangles, one colour each, with corners in
columns that follow the main path. So the main path's edges are straight runs of triangle edges, but a side path slants
across the columns, and further from the middle the triangles are many metres wide. Colouring them as they are would
give a ragged path, or none at all.

## Decision

In a strip with a side path, cut each triangle that the path crosses along its middle, edges and verges, and colour the
pieces by their distance from the nearer path. The pieces lie flat in the triangle they came from, so the ground's
shape, and everything that stands on it, is unchanged.

To leave no gaps, two triangles that share an edge must cut it at the same points:

- Where each corner is from the side path is worked out at the triangle's own corners, and blended in a straight line in
  between.
- A side path starts and ends at a corner of the ground, on the first row of a strip. If a cut ended partway along an
  edge, only one of the two triangles there would be cut.

## Options not taken

- **Draw the path as a piece on top:** it can flicker against the ground, or float above it.
- **Use finer triangles everywhere:** many more to draw, all the time.

## Consequences

- A strip with a side path has more ground triangles: about 30% more, where the path passes through.
- A side path has to start and end where the ground has a corner.
- Its edges are straight across each triangle, so they're only close to the true curve.
