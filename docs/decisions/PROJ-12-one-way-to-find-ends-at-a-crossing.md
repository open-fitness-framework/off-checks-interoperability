# Ends at a crossing are found in one way only

**Status:** in force
**Date:** 2027-01-02
**Source:** [PROJ-12](../../features/PROJ-12-connected-crossings/design.md), AC-3, AC-5, AC-7, AC-8 and AC-9

## Context
Several checks look at agreed crossings: whether both roads meet, and whether they have comparable classes (PROJ-13). Each needs the list, the links of both networks, the main network and the ends near a crossing. If two checks found these in their own way, they could speak about different roads at the same crossing.

## Decision
- Everything that says which ends belong to a crossing is in `crossing/internal/`, once: `CrossingList` reads the pinned list, `LinkModel` finds line and nodes by their roles, `CrossingSearch` gives an end to its nearest crossing, `Network` finds the connected parts and the main network, `Comparison` takes the nearest pair.
- A further check of crossings lives in the same building block and uses these classes. It neither reads the list nor searches for ends itself.
- Distances are compared in whole millimetres, with `CrossingSearch.millimetres`.
- Both networks are treated alike. The order of the folders decides only the order in which they are named.

## Alternatives considered
- **Everything inside the one check:** less to agree on now, but the next check would copy it.
- **Searching in the view of `dataset`:** the view would then know what crossings are, which no other check needs.

## Consequences
- A change of these rules changes what every check of crossings measures, so it needs new versions of all their definitions.
- A check that needs more of a link than its ends and nodes extends `LineRequest` and the end that `Network` keeps, as PROJ-13 did for the class.
- The steps before the comparison, and the answers to what cannot be used, are in `CrossingCheck`. A further check extends it.

## Check
`git grep -lE "CrossingList\.read|new CrossingSearch|Network\.read" -- src/main/java` finds only files in `crossing/`. `git grep -ln "formats/crossings" -- src/main/java` finds only `CrossingList.java`. `ConnectedCrossingsCheckTest`, `ComparableCrossingClassesCheckTest` and `ExampleCrossingsTest` compare the results of both orders of folders.
