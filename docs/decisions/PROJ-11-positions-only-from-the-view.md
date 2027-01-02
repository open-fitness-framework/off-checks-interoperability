# Positions only from the view, in ETRS89

**Status:** in force
**Date:** 2027-01-02
**Source:** [PROJ-11](../../features/PROJ-11-two-datasets/design.md), AC-3, AC-5, AC-6 and EC-4

## Context
Two datasets can use different reference systems and different orders of axes. Checks that compare them need positions in one system. If each check converted coordinates on its own, two of them could place the same road end differently.

## Decision
- Only the building block `dataset` reads coordinates, knows reference systems and orders of axes, and converts. A check gets a `LocatedGeometry` for each geometry: whether it fits the common system, and for a line its two ends as `Position` in ETRS89.
- Distances between positions come from `Position.distance`. It is the straight line between two points of the ellipsoid, which is meant for up to 1 km.
- A check that needs positions calls `DataReader.readWithPositions`. All others call `DataReader.read`, and a damaged coordinate does not change their result.
- The calculation uses `StrictMath` only.
- No coordinate goes into evidence, messages or logs.

## Alternatives considered
- **Each check converts what it needs:** simpler for one check, but the results could differ.
- **Always read positions:** one way of reading, but a damaged coordinate would take the value from checks whose definitions do not look at coordinates, and every check would be slower.
- **Hand over all positions of a geometry:** its size is set by the file, and no check needs it.
- **Distance on the map:** UTM changes lengths by more than 1 mm in 1 km.

## Consequences
- The checks for crossings (PROJ-12, PROJ-13) use the ends and distances of the view.
- A further reference system is a change of `CommonSystem` alone. It also changes what `common-reference-system` counts, so it needs a new version of that definition.
- A check that needs more than the ends of a line has to extend the view.

## Check
`git grep -lE "readWithPositions|PositionVisitor" -- src/main/java` finds only `dataset/internal/` and checks that need positions. `git grep -nE "[^t]Math\.(sin|cos|tan|sqrt|atan|sinh|cosh|exp|log|hypot)" -- src/main/java` finds nothing. `CommonSystemTest` compares positions and distances with PROJ, and `TwoDatasetsCommandLineIT` looks for coordinates in evidence, report and log.
