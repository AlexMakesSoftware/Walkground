# Glossary

**Random stream** (standard term): the numbers from one random number generator (RNG) with its own seed. In Walkground,
each sort of thing in each strip has its own, such as the trees in strip 2.

The seed is calculated from the world's seed, the strip's number and a fixed number for that sort of thing, such as 7
for trees. The fixed number is only a label, with no unit. Two sorts of thing mustn't share one, or they'd get identical
random numbers.

Why we do this:

- **Any strip can be built by itself, and comes out the same every time.** Nothing has to be stored, or built in order,
  which is what lets the walk be endless.
- **Changing one sort of thing leaves the others alone.** If they shared one generator, a single extra number used by
  the trees would alter every mushroom after them.

In code, each sort of thing is a `RandomStream`, such as `RandomStream.TREES`, and the fixed number is its `number`.
