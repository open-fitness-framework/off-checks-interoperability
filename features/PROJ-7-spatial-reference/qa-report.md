# QA Report: PROJ-7 Spatial Reference (#23)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** the commit before this report; the pull request names the verified commit

## Result
**Production-ready:** Yes
- Acceptance criteria: 9 of 9 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: 2 of 5 geometries give 0.4, and 2 of 3 give 0.666666666666; an empty geometry does not count; both numbers are in the details
- ✅ AC-2: value 0 and one gap `CRS_NOT_STATED` with the number 3
- ✅ AC-3: `CRS_DIFFERENT` with file, object type, property, address and both EPSG codes
- ✅ AC-4: `CRS_UNKNOWN` for a missing and for an unknown system. With the released `ofe` on the command line, a marker as the name of the system, in both formats, appears in no evidence, report or log
- ✅ AC-5: both notations, with and without a version, are equal; 4258 and 4937 are different
- ✅ AC-6: no value and `NOTHING_TO_ASSESS`, with and without `crs`
- ✅ AC-7: `DESCRIPTION_INVALID` and `DATASET_UNREADABLE` with the errors, from the packaged JAR
- ✅ AC-8: the packaged JAR passes the tests for manifest, pins and content, and the engine loads the check. The definition covers all five points and names no data model, theme or INSPIRE
- ✅ AC-9: parks and trees give the same value, details and number of gaps in both formats, with the right system, with another one, and without any

## Edge Cases
- ✅ EC-1: one group for the same other system
- ✅ EC-2: 3 of 4 geometries give 0.75, although one of two object types is completely different
- ✅ EC-3: geometries in two properties, and several in one property, all count
- ✅ EC-4: `srs_id` 0 and -1 are `CRS_UNKNOWN`

## Measured Limits
No criterion states a limit. Measured for information at the load of the spec: 100,000 objects with 10 elements and one geometry each, every second one in another system, take **2.1 s for GML** (3.9, 2.0, 2.1) and **1.3 s for GeoPackage** (2.3, 1.3, 1.1). Method: generated data, time around the whole check, median of 3 runs in one Java process with 256 MiB of heap, in the factory container.

## Bugs
None found.

## Security
- No text from the data is handed to the check, only names, addresses and EPSG codes as numbers.
- The second pass uses the same guarded readers as the first one and keeps no list. Many geometries in one object are counted, not stored.
- A very long number in `crs` is handled and does not get into the evidence.

## Automated Tests
- Unit: `SpatialReferenceConsistencyCheckTest` (rules in both formats), `EvidenceWriterTest` (one occurrence for several gaps)
- Integration: `SpatialReferenceIT` (packaged JAR through the engine), `PluginJarIT`
- End-to-end: `SpatialReferenceCommandLineIT` (released `ofe` JAR). The check runner needs Docker and runs in CI, with the sample plug-in

## Screenshots
None, the plug-in has no user interface.
