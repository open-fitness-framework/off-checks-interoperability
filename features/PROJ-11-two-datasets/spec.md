# PROJ-11: Two Datasets in One Assessment

**Status:** Planned
**Created:** 2027-01-02

## Dependencies
- PROJ-5 (Reading datasets): this feature adds coordinates and the ends of lines to the view
- PROJ-6 (Identifiers): the main identifier with its prefix
- PROJ-7 (Spatial reference): how the reference system of a geometry is recognised

## User Stories
- As a data user I want to know whether the coordinates of two datasets can be brought together, so that I do not find out on the map that one lies in the wrong place.
- As a data user I want to know whether identifiers stay unambiguous when I put two datasets into one database.
- As a data provider whose coordinates are swapped I want to read exactly that, and not only that something does not fit.
- As the author of the checks for crossings (PROJ-12, PROJ-13) I want the ends of every line in one common system, so that a check never deals with formats or projections.

## Out of Scope
- Comparing roads at the border (PROJ-12, PROJ-13) and profiles (PROJ-14)
- Other reference systems than those of AC-3, also those with heights or a date (PROJ-16)
- Changing or writing data; conversion happens in memory only
- Whether coordinates are right within the area, for example 15 m off
- Checking whether identifiers occur twice within one dataset (PROJ-6)
- The definitions of release 0.1: they stay as they are

## Acceptance Criteria

**Two datasets in one version**
- [ ] AC-1: Given a dataset version with two folders, each with a `dataset-description.json` and its files, one as GML and one as GeoPackage, when a check of this feature runs, then it reads both. In its evidence every entry names the folder of its dataset.
- [ ] AC-2: Given the seven checks of release 0.1 and such a version, then their results are as their definitions say, and a test shows it for Auria and Borea together.

**Common system**
- [ ] AC-3: Given geometries in ETRS89 in degrees (EPSG:4258) or ETRS89 / UTM zone 31, 32 or 33 (EPSG:25831, 25832, 25833, and the same with northing first: 3043, 3044, 3045), then the view gives positions in ETRS89. The order of the axes is that of the EPSG register in GML, and always east before north in GeoPackage, as both standards say. Heights are ignored.
- [ ] AC-4: Given at least 30 points in the three zones, at their edges and up to 9 degrees from their central meridian, with positions calculated by PROJ, whose version and commands are noted in the test data, then the converted positions differ by at most 1 mm.
- [ ] AC-5: Given two positions up to 1 km apart, then the distance calculated between them differs by at most 1 mm from the distance on the ellipsoid calculated by PROJ (30 pairs, also across a zone boundary). The result is the same on every computer.
- [ ] AC-6: Given a line of an object, then the view gives its first and its last position. Given a geometry of several parts that follow each other without a gap (at most 1 mm), then it gives the first position of the first and the last of the last part. Given parts with gaps, or a geometry that is no line, then it has no ends, and a check can count such geometries.

**Check `common-reference-system`**
- [ ] AC-7: Given one or more datasets, then the value is the number of geometries that can be brought together, divided by the number of all geometries that are not empty, counted as in `spatial-reference-consistency`. A geometry can be brought together if its system is one of AC-3 and all its positions lie in the area of AC-8. The details have both numbers.
- [ ] AC-8: Given the area, then it is latitude 33.26° to 84.73° and longitude −16.1° to 38.01°, the area of ETRS89 in the EPSG register as in PROJ 9.5.1; for a UTM zone also at most 9° from its central meridian, because whole countries are delivered in one zone.
- [ ] AC-9: Given geometries that do not count, then the evidence has for each one a gap with place and address: `SYSTEM_NOT_SUPPORTED` with the EPSG code, `SYSTEM_UNKNOWN` if it is not stated or not recognised, `OUTSIDE_AREA`, or `AXES_SWAPPED` if all positions would lie in the area with the two numbers exchanged. No coordinate appears in the evidence.
- [ ] AC-10: Given Auria and Borea in both versions, each alone and both together, then the value is 1.
- [ ] AC-11: Given Auria with latitude and longitude exchanged, made in the test, then the value is 0 for Auria alone, and the evidence has one group `AXES_SWAPPED` with all its geometries.

**Check `combined-identifier-uniqueness`**
- [ ] AC-12: Given two or more datasets, then the value is the number of main identifiers that no object of another dataset has, divided by the number of all main identifiers with a value, over all datasets. Identifiers are taken with their prefix and compared exactly, as in `identifier-uniqueness`. The details have both numbers.
- [ ] AC-13: Given an identifier that two datasets use, then each object with it is a gap `NOT_UNIQUE_ACROSS_DATASETS` with its place and the folder of the other dataset. The identifier itself does not appear. An identifier that occurs twice only within one dataset is no gap here.
- [ ] AC-14: Given only one dataset, then the check is `inapplicable`, without a value, with the limitation `SECOND_DATASET_MISSING`.
- [ ] AC-15: Given Auria and Borea together, then the value is 1. Given Borea twice in two folders, then it is 0.
- [ ] AC-16: Given two datasets whose descriptions have no `prefix` and whose identifiers are numbers from 1, then the evidence has the hint `PREFIX_MISSING` with the datasets concerned, and the gaps show how many clash.

**Definitions and limits**
- [ ] AC-17: Given each of the two checks, then there is a definition with the version 0.1, a name, an interpretation that says what counts, what does not and what is not said, all indeterminate cases, and no parameters. Neither names a data model, a country or a theme.
- [ ] AC-18: Given two datasets with 100,000 objects each, with lines of 20 positions, one as GeoPackage and one as GML, made in the test, when each check runs in a Java process with 256 MiB of heap on the CI runner, then it ends within 120 s (measured around the check, median of 3 runs).

## Edge Cases
- EC-1: The same dataset in two folders → read twice; every identifier clashes (AC-15).
- EC-2: One description is not valid → no value and `DESCRIPTION_INVALID`, as in all checks, with the folder.
- EC-3: A geometry has positions in the area and others outside → it does not count; `OUTSIDE_AREA`.
- EC-4: A position is not a finite number → `DATASET_UNREADABLE` as in PROJ-5.
- EC-5: A line with a single position, or whose first and last position are the same → its ends are equal; that is allowed (a roundabout).
- EC-6: No geometry or no identifier at all → `inapplicable`, `NOTHING_TO_ASSESS`, as in the checks of release 0.1.
- EC-7: GML writes `srsDimension="3"` with one of the systems of AC-3 → the third number is ignored.

## Load and limits
- **Expected load:** two regional datasets with up to 100,000 objects each.
- **Limits:** 120 s and 256 MiB (AC-18); at most 500,000 identifiers are compared, as in PROJ-6.

## Technical Constraints
- **The calculation uses `StrictMath` only,** so that two computers give the same last digit (`docs/decisions/PROJ-9-examples-and-digests-only-from-the-generator.md` has the same rule). No library for projections: the OFE gives checks none. The formulas of Krüger with three terms, as in the generator of PROJ-9 (`Plane`), differ from PROJ by less than 0.1 mm up to 9° from the central meridian (tried on 2 January 2027 with 12,000 points).
- **Evidence has no coordinates of the data** (`docs/decisions/PROJ-8-evidence-shows-only-codes.md`).

## Open Questions
- [ ] _none_

## Product Decisions
- **Coordinates must make sense, not only the name of the system** (2027-01-02): swapped latitude and longitude are the most common mistake in GML and would otherwise only show as crossings without roads.
  - Rejected: only the name of the system.
- **The check also works for one dataset** (2027-01-02): a provider can find the mistake before the neighbour does.
- **UTM systems with northing first are included** (2027-01-02): the Czech open road data uses EPSG:3045.
- **Only main identifiers are compared between datasets** (2027-01-02): further ones are unique within their object type only (PROJ-6).

## Accepted cost drivers
- AC-18, two datasets with 100,000 objects each (dominant): kept, the same size as in release 0.1, although border regions are enough for real use (PROJ-14, AC-15) (2027-01-02)
