# Design: PROJ-7 Spatial Reference

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `reference` is built, the first check of this plug-in; Key flows: none; Interfaces: the first check with its definition, `off-engine-spi` is now used by a check of our own; Cross-cutting: one answer when there is nothing to measure; no new record

## A) Components
```
Plug-in (main code)
+-- reference                    the check "spatial-reference-consistency"
|   +-- comparison               stated system against the one of each geometry
|   +-- three kinds of gaps      not stated, different, unknown
+-- dataset
|   +-- walk over geometries     one after the other, with place and reference systems
+-- evidence
|   +-- gap with a number        one entry that stands for many geometries

Plug-in (resources)
+-- definition 0.1, plug-in manifest, list of checks

Tests
+-- rules of the check, one change per test, both formats
+-- packaged JAR through the engine: parks and trees in both formats
+-- released OFE on the command line: no value from the data gets out
```

## B) Data Model
Nothing is stored. For each geometry the check sees:
- **Place:** file, object type, property, address of the object (row number or `gml:id`)
- **Reference systems:** the EPSG code, or "not recognised"; several only if parts of one geometry differ

The result has the value (a share with up to 12 decimal places, cut off), and in its details `geometries` and `geometriesInStatedSystem`.

## C) Technical Decisions
- **Geometries are handed over one by one, in a second pass over the data** (AC-3, AC-4, EC-3): nothing is kept in memory, just as for identifiers in PROJ-5. The first pass checks the whole dataset for errors, so that no half result appears (AC-7).
- **The view of a dataset says which code is stated** (AC-5): the description and the data go through the same recognition of EPSG codes, so two notations cannot be judged differently.
- **The codes stated and found are in the sentence of a gap** (AC-3, EC-1): gaps with the same cause form one group, and the cause is visible at once.
- **`CRS_NOT_STATED` is one entry with the number of geometries** (AC-2): its place is the description, and the counts of the evidence still add up.
- **A geometry whose parts use different systems is one gap:** `CRS_DIFFERENT` with the smallest other code if one is recognised, otherwise `CRS_UNKNOWN`.
- **Nothing to measure is `inapplicable` with the limitation `NOTHING_TO_ASSESS`** (AC-6): as the template `off-checks-inspire-tn` answers for measurements. The details then show 0 and 0.

## D) Dependencies
- No new packages.

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-3, AC-4:** the address of every single geometry needs a second pass over the data · **not listed**, cheaper variant: only the number of geometries per system, without addresses

## H) Consequences
At the load from the spec (100,000 objects):
- **Memory:** as PROJ-5; the second pass keeps nothing but the listed gaps (at most 10,000)
- **Response time:** up to twice the time of reading; the measured time is in [qa-report.md](qa-report.md)
- **Storage growth:** none; the evidence is at most 16 MiB per run
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** typed value, result states, details, references to definitions (AC-1, AC-6, AC-8)
- **Candidate to move:** none. Measuring spatial data belongs here by the placement rule

## Decision Log
- **Decision:** a second pass over the data for the addresses | **Simpler alternative:** keep them in the view during the first pass | **Why not enough:** every check would pay with memory for what only this one needs (2027-01-01)
- **Decision:** the walk hands over each geometry, the view keeps its number of objects per system | **Simpler alternative:** use the numbers of the view | **Why not enough:** they count objects, not geometries (EC-3), and have no addresses (AC-3, AC-4) (2027-01-01)
- **Decision:** an entry of the evidence can stand for several gaps | **Simpler alternative:** one entry per geometry | **Why not enough:** AC-2 asks for one gap with the number; 100 equal entries would say nothing more (2027-01-01)
- **Decision:** `inapplicable` when there is nothing to measure | **Simpler alternative:** `inconclusive`, as for an invalid description | **Why not enough:** nothing went wrong and nothing is undecided; the limitation says why there is no value (AC-6) (2027-01-01)
- **Decision:** the whole check is one class | **Simpler alternative:** none; a base class for later checks was left out, because no criterion needs it (2027-01-01)

## Implementation
Built as planned. Notes:
- If the number in `crs` is no EPSG code (for example 0), `CRS_DIFFERENT` has a sentence of its own, without that number.
- In GML the property of a gap is the direct property of the object, also if the geometry is nested deeper in it. The view of PROJ-5 assigns geometries the same way.
- A geometry that an object only points to with `xlink:href` does not count, because the object does not contain it.
- The command line test can now run any plug-in JAR, so that the marker test that the record of PROJ-3 asks for uses the packaged plug-in.
