# PROJ-7: Spatial Reference

**Status:** Planned
**Created:** 2027-01-01

One measurement: how many geometries use the coordinate reference system that the description names.

## Dependencies
- PROJ-3 (Plug-in wiring), PROJ-4 (Dataset description): `crs`, PROJ-5 (Reading datasets): reference systems of the geometries with their number of objects (AC-21 there). This feature adds the addresses of the objects for each reference system other than the stated one.

## User Stories
- As someone who combines data, I want to rely on the stated reference system, so that objects do not end up in the wrong place.
- As a data provider, I want to see which objects use another system than I state, so that I can correct the data or the description.

## Out of Scope
- Whether coordinates lie in the area of the reference system, and the order of axes: this needs coordinates, which are read from PROJ-11 on
- Transformation into a common system (PROJ-11)
- Judging which systems are suitable
- More than one reference system per dataset

## Acceptance Criteria
- [ ] AC-1: Given the geometries of all described object types, when the check `spatial-reference-consistency` (version 0.1) runs, then its value is the number of geometries whose reference system is the one that `crs` names, divided by the number of geometries that are not empty, and `details` has both numbers.
- [ ] AC-2: Given a description without `crs`, then the value is 0, and there is one gap `CRS_NOT_STATED` with the number of geometries.
- [ ] AC-3: Given a geometry with another recognised system, then it is a gap `CRS_DIFFERENT` with object type, property, address of the object, and the EPSG codes stated and found as numbers.
- [ ] AC-4: Given a geometry without a system or with one that is not recognised, then it is a gap `CRS_UNKNOWN` with object type, property and address. The text found in the data does not appear.
- [ ] AC-5: Given two notations of the same EPSG code, then they are the same system. Given two codes for the same system with and without height (for example 4258 and 4937), then they are different.
- [ ] AC-6: Given no geometry that is not empty, then there is no value, and the limitation is `NOTHING_TO_ASSESS`.
- [ ] AC-7: Given an invalid description or an unreadable dataset, then the record is as in PROJ-4 AC-21 and PROJ-5 AC-24: no value, one limitation, and the errors in the evidence.
- [ ] AC-8: Given the plug-in JAR after this feature, then it has the check with the definition, and the tests of PROJ-3 for manifest, pins and content pass with the new check. Each definition says what is read, what is counted, when there is no value, what the evidence holds, and what it does not say. None of them names a data model, a theme or INSPIRE.
- [ ] AC-9: Given the example of parks and trees as GML and as GeoPackage, when the check runs through the harness, then value, details and the number of gaps are the same for both.

## Edge Cases
- EC-1: Every geometry uses the same system, but not the stated one → value 0; the gaps form one group, so the cause is visible at once.
- EC-2: Two object types, one with the stated system and one with another → the value is the share of all geometries, not of object types.
- EC-3: An object with two geometries → both count.
- EC-4: A GeoPackage that says "undefined" (`srs_id` 0 or -1) → `CRS_UNKNOWN`.

## Load and limits
- **Expected load:** up to 100,000 objects, as PROJ-5.
- **Limits:** none of its own; reading takes the time (PROJ-5 AC-29).

## Technical Constraints
- _None_

## Open Questions
- [ ] _none_

## Product Decisions
- **A share instead of yes or no** (2027-01-01): like all other measurements it shows first what is met, and a profile can set its own limit. The profile for a single dataset requires all.
- **No statement gives 0, not "nothing to measure"** (2027-01-01): Article 7 asks for the explicit description of the reference system.
- **One reference system per dataset** (2027-01-01): a dataset with several zones can be delivered as several datasets.

- **The evidence shows EPSG codes found in the data** (2027-01-01): a recognised code names a public reference system and says nothing about the objects. It is passed as a number, so the decision record of PROJ-3 stays as it is. Anything not recognised is never shown.

## Accepted cost drivers
- _None_
