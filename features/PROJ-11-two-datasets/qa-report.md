# QA Report: PROJ-11 Two Datasets in One Assessment (#46)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-02 · **Commit:** `6fbdcad`

## Result
**Production-ready:** Yes
- Acceptance criteria: 18 of 18 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0 open

## Acceptance Criteria
- ✅ AC-1: two folders, GML and GeoPackage, are read by both checks; every entry of the evidence starts with the folder (`CommonReferenceSystemCheckTest`, `TwoCountriesIT`)
- ✅ AC-2: the seven checks of release 0.1 through the engine with the packaged JAR, both versions. The numbers of both countries together are the sums of each alone, except the properties of the core models in `mandatory-element-completeness`, which are the same for both. Version 1: 14 of 15 codes explained, everything else 1; version 2: all 1 (`TwoCountriesIT`)
- ✅ AC-3: all seven systems, in GML with the axes of the register, in GeoPackage east first, heights ignored (`PositionsTest`, `CommonSystemTest`)
- ✅ AC-4: 42 points compared with PROJ, see "Measured Limits"
- ✅ AC-5: 32 pairs compared with PROJ, see "Measured Limits"; the last digit is pinned in a test
- ✅ AC-6: ends of lines, of parts that follow each other, in reversed curves; none with gaps or for other geometries (`PositionsTest`)
- ✅ AC-7: value and both numbers; geometries that are not empty count as in `spatial-reference-consistency`
- ✅ AC-8: bounds of the area and 9° around the meridian, tested on both sides of each bound
- ✅ AC-9: a gap with place for each of the four codes, `SYSTEM_NOT_SUPPORTED` with the EPSG code; no coordinate in the evidence
- ✅ AC-10: Auria and Borea, both versions, alone and together: 1
- ✅ AC-11: Auria with exchanged axes: 0, one group `AXES_SWAPPED` with all 583 geometries
- ✅ AC-12: value and both numbers, with prefix, compared exactly
- ✅ AC-13: a gap for each object with place and folder of the other dataset; repeated within one dataset is no gap
- ✅ AC-14: one dataset: `inapplicable`, `SECOND_DATASET_MISSING`
- ✅ AC-15: Auria and Borea: 1; Borea twice: 0
- ✅ AC-16: numbers from 1 without prefix: hint `PREFIX_MISSING` for each dataset, gaps count the clashes
- ✅ AC-17: two definitions 0.1 without parameters; a test looks for names of data models, countries and themes
- ✅ AC-18: see "Measured Limits"

## Edge Cases
- ✅ EC-1: the same dataset in two folders: every identifier clashes
- ✅ EC-2: invalid description in one folder: no value, `DESCRIPTION_INVALID` with the folder
- ✅ EC-3: positions inside and outside: `OUTSIDE_AREA`
- ✅ EC-4: a position that is no finite number: `DATASET_UNREADABLE`; only for the check that reads positions, the checks of release 0.1 keep their results
- ✅ EC-5: one position, or a closed line: equal ends
- ✅ EC-6: nothing to measure: `inapplicable`, `NOTHING_TO_ASSESS`
- ✅ EC-7: `srsDimension="3"`: the third number is ignored

## Measured Limits
- ✅ AC-4: at most 0.016 mm (limit 1 mm) · 42 points in three zones, at their edges, up to 9° from the meridian and at random, by PROJ 9.5.1 through pyproj 3.7.1; commands are in the head of `src/test/resources/fixtures/etrs89-positions.csv`
- ✅ AC-5: at most 0.006 mm (limit 1 mm) · 32 pairs up to 1 km, also across a zone boundary, geodesic distance by PROJ; commands in `etrs89-distances.csv`
- ✅ AC-18: two datasets with 100,000 lines of 20 positions each, GeoPackage in UTM and GML in degrees, made in `TwoDatasetsSizeTest`. Each check in a Java process of its own with `-Xmx256m`, time around the check, 3 runs:
  - `common-reference-system`: 6.7, 7.5, 6.6 s, median 6.7 s (limit 120 s)
  - `combined-identifier-uniqueness`: 3.9, 4.0, 4.2 s, median 4.0 s (limit 120 s)
  - Measured in the job container with 4 cores. The same test runs in CI on every change.

## Bugs
None open. Found and corrected while testing: The new check asked for the prefix of an identifier itself, which the record of PROJ-6 reserves for the view. The view now answers it. A test of the release scripts counted seven definitions; it now expects nine.

## Security
- **Values from the data:** a marker as identifier and as name of a reference system, and marked coordinates, are in no evidence, report or output of the released engine (`TwoDatasetsCommandLineIT`).
- **Hostile geometries:** counts larger than the data, geometries nested too deeply, endless numbers, unknown byte orders and very large geometries end with an error or a limit, without loading more than the limit (`PositionsTest`).
- **Network and processes:** none, checked in the build.

## Automated Tests
- Unit: 698 green · Integration with packaged JAR and released engine: 71 green, 2 skipped (`CheckRunnerIT` needs Docker, runs in its own CI job)

## Screenshots
None, there is no user interface.
