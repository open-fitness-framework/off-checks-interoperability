# Design: PROJ-11 Two Datasets in One Assessment

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `dataset` also gives the positions of geometries in ETRS89 and the ends of lines, `reference` and `identifier` get one check more each; Data and state: none; Interfaces: two new checks with their definitions; Cross-cutting: when coordinates are read; records: new `docs/decisions/PROJ-11-positions-only-from-the-view.md`

## A) Components
```
Plug-in (main code)
+-- dataset
|   +-- position                 latitude and longitude in ETRS89, distance to another one
|   +-- supported systems        degrees, UTM zones 31 to 33, both orders of axes, the area
|   +-- coordinates in GML       pos and posList, as a stream
|   +-- coordinates in GeoPackage   the binary form of a geometry
|   +-- ends of a line           parts that follow each other, directions, gaps
|   +-- walk over geometries     place, whether it fits the common system, ends
+-- reference                    new check "common-reference-system"
+-- identifier                   new check "combined-identifier-uniqueness"
+-- evidence                     the frame of checks knows both answers to "nothing to measure"

Plug-in (resources)
+-- two definitions 0.1, plug-in manifest, list of checks

Tests
+-- positions and distances calculated by PROJ, with version and commands
+-- every criterion and edge case, both formats
+-- Auria and Borea together: both new checks and the seven of release 0.1
+-- released engine: a marker in the data never gets out
+-- size: two datasets with 100,000 objects each, 256 MiB
```

## B) Data Model
Nothing is stored. For each geometry that is not empty, a check can now see:
- **Place:** file (with the folder of the dataset), object type, property, address of the object
- **Fit:** in the common system; system not supported (with its EPSG code); system unknown; outside the area; axes exchanged; or no position that can be read
- **Kind:** point, line, polygon and so on
- **Ends:** first and last position of a line in ETRS89, if it has them

Results:
- **`common-reference-system`:** value, and in the details `geometries` and `geometriesInCommonSystem`
- **`combined-identifier-uniqueness`:** value, and in the details `mainIdentifiers` and `uniqueAcrossDatasets`

## C) Technical Decisions
- **Coordinates are read only when a check asks for them** (AC-2, EC-4): the seven checks of release 0.1 read what they read before, so their results cannot change, not even for a file with a damaged coordinate.
- **The first pass looks for coordinates that are no numbers, the second converts** (EC-4, AC-18): errors are found before anything is measured, and the costly conversion happens once.
- **Positions are processed one by one and never collected** (AC-18): a file from a stranger may have a geometry of any size. Only the ends are kept, because no criterion needs the positions between them outside the reader.
- **The series of Krüger with three terms, only `StrictMath`** (AC-4, AC-5, Technical Constraints).
- **The distance is the straight line between two points on the ellipsoid** (AC-5): at 1 km it is shorter than the way on the ellipsoid by about a millionth of a metre. It needs no zone, so a zone boundary does not matter.
- **A UTM position far outside the range of the series is outside the area** (AC-8): otherwise a northing one trip around the earth too large could look right.
- **Arcs count with the positions that define them** (AC-6, AC-7). A kind of curve whose positions do not include its ends, for example an arc given by its centre, has no ends.
- **Direction and references in GML are respected** (AC-6): a curve used backwards changes its ends; a curve of which a part is only a reference has none.
- **A geometry whose positions cannot be read at all is "not assessable"** (AC-7): for example a grid, or the extended geometries of GeoPackage. It counts and is not met, as in the check for identifiers.
- **Damaged coordinates make the dataset unreadable** (EC-4): text that is no number, an incomplete position, a binary geometry that ends too early. Only in the supported systems, because in others nobody knows what the numbers mean.
- **One gap per object in `combined-identifier-uniqueness`, whatever the number of datasets** (AC-13): the sentence names the first other dataset and how many more.
- **The hint `PREFIX_MISSING` appears where identifiers without a prefix clash** (AC-16), once for each object type concerned, with the number of its objects.

## D) Dependencies
- No new packages. PROJ 9.5.1 calculated the reference values once; neither build nor plug-in uses it (AC-4, AC-5).

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none. Two limits for hostile files: 16 MiB for a geometry of a GeoPackage, 100,000 geometries in one object; only for checks that read positions

## G) Cost drivers
- **AC-18, two datasets with 100,000 objects each:** positions as a stream, two passes over the data · listed in the spec
- **AC-6, ends of geometries with several parts:** direction, references and gaps in two formats · **not listed**, cheaper variant: ends only for lines of one part

## H) Consequences
At the load from the spec (two datasets with 100,000 objects each, 20 positions per line):
- **Memory:** within 256 MiB of heap (AC-18); positions need none, identifiers a short fingerprint and the address of each object
- **Response time:** far below the limit of 120 s; measured in [qa-report.md](qa-report.md)
- **Storage growth:** none; the evidence is at most 16 MiB per run
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** typed values, references to definitions, strict JSON (AC-7, AC-12, AC-17)
- **Candidate to move:** none. Reading and measuring spatial data belongs here by the placement rule

## Decision Log
- **Decision:** checks get positions only from the view, in ETRS89 | **Simpler alternative:** the new check converts on its own | **Why not enough:** the checks for crossings need the same positions; two conversions could differ (AC-3, AC-6) (2027-01-02) → record docs/decisions/PROJ-11-positions-only-from-the-view.md
- **Decision:** a way of its own to read a dataset with positions | **Simpler alternative:** always read them | **Why not enough:** a damaged coordinate would take the value from checks that do not need it, against their definitions (AC-2), and every check would be slower (2027-01-02)
- **Decision:** the view hands over the ends, not all positions | **Simpler alternative:** a list of positions for each geometry | **Why not enough:** its size is set by the file, and no check needs it (AC-18) (2027-01-02)
- **Decision:** straight distance between points on the ellipsoid | **Simpler alternative:** distance on the map | **Why not enough:** UTM changes lengths by up to 4 in 10,000 and more at the edge of a zone, which is more than 1 mm (AC-5) (2027-01-02)
- **Decision:** conversion written again in the main code | **Simpler alternative:** use that of the example generator | **Why not enough:** the generator is test code, and its output must never change (record of PROJ-9) (2027-01-02)
- **Decision:** both checks use the existing frame for shares, which now also answers `inapplicable` | **Simpler alternative:** copy the frame again | **Why not enough:** it would be the third copy of the same answers (EC-2, EC-6) (2027-01-02)

## Implementation
Built as designed. In detail:
- Converted positions differ from PROJ 9.5.1 by at most 0.016 mm (42 points), distances by at most 0.006 mm (32 pairs). The bounds of a UTM zone and of the area have a tolerance of about 1 mm, so that a point exactly on the edge counts although it was rounded in the data.
- Coordinates are read only if the system of the geometry is one of the seven. For another system the gap is `SYSTEM_NOT_SUPPORTED`, and its coordinates are not looked at.
- Forms of coordinates that are not read (`gml:coordinates`, grids, extended geometries of GeoPackage) make a geometry not assessable, not a gap. The evidence counts them.
- A curve that ends at a place its positions do not say (a circle, an arc by its centre, a B-spline) has no ends, but its positions are checked against the area.
- Two new limits apply only where positions are read: 16 MiB for a geometry in a GeoPackage, and 100,000 geometries for an object in GML.
- If several other datasets have the same identifier, the object is one gap. It names the folder of the first and the number of the others.
- Whether the main identifier has a prefix is answered by the view, as the record of PROJ-6 asks.
- The README has 150 lines, the most that PROJ-9 allows. The two checks are therefore named in a paragraph; PROJ-14 allows more lines and describes them.
