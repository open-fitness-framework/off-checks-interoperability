# QA Report: PROJ-23 Road Core Model and Mandatory Elements (#27)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** the branch rebased onto `main` with PROJ-6 (`de4703c`)

## Result
**Production-ready:** Yes
- Acceptance criteria: 26 of 26 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: both files read by the rules of PROJ-4; properties, types, roles and mandatory ones compared with the table
- ✅ AC-2: addresses as in the spec; every title is there, every description says more than the name by the rule of PROJ-8
- ✅ AC-3: 10, 12 and 8 codes with address, label and definition of the registry
- ✅ AC-4: a test compares models, exports and SHA-256 without network; the script was run against the registry and gave the same files, byte for byte
- ✅ AC-5: `NOTICE` read through: registry and D2.8.I.7 with source, date, terms and changes
- ✅ AC-6: all eleven properties located in both descriptions; class, form and both numbers are linked, the identifier is composed
- ✅ AC-7: located and explained properties are exactly those of the schemas; the definitions are the same as in the list with its source
- ✅ AC-8: each of the 30 codes is mapped in three forms, in both descriptions
- ✅ AC-9: value 1, 33 of 33 values, in both versions; both files have 0 errors against the published schemas (see below)
- ✅ AC-10: classes, forms and roads of the test data refer to two or three links each
- ✅ AC-11: one to twenty models, no entry twice, nothing else allowed; a file that is missing, no JSON, no model or has another address gives `MODEL_UNUSABLE`
- ✅ AC-12: a changed copy does not change the number of mandatory values and gives one hint
- ✅ AC-13: value and the four numbers, also over several tables and datasets
- ✅ AC-14: empty, empty with reason and ambiguous are gaps; a code without explanation counts as there
- ✅ AC-15: a model without object type and one with an empty table count like the largest table; without objects `NOTHING_TO_ASSESS`
- ✅ AC-16: all six codes with place and number or address
- ✅ AC-17: 6,570 of 6,600, value `0.995454545454`, 6 of 7 elements, one group with 30 objects
- ✅ AC-18: INSPIRE GML and a national GeoPackage with the same gap: same value and details
- ✅ AC-19: no value, `DESCRIPTION_INVALID` or `DATASET_UNREADABLE`, errors in the evidence
- ✅ AC-20: manifest, pin and content tests pass; no file in the JAR names roads or INSPIRE, except the legal text in `NOTICE`
- ✅ AC-21: guide with 97 lines, read through against the list of the criterion; its example is valid against the published schema
- ✅ AC-22: the four forms of the spec and 20 more cases
- ✅ AC-23: a property and a column as `to`; a missing column is an error with its place, a path that no object has is a hint
- ✅ AC-24: one to five names; the same object through two of them counts once
- ✅ AC-25: number, type, property and first object, also for references that name nothing; the value stays
- ✅ AC-26: all three forms give 33 of 33; without `to`, the third one gives 28 of 33 and the hint. The guide `docs/dataset-description.md` has 149 lines (limit of PROJ-4 AC-26: 150)

## Edge Cases
- ✅ EC-1, EC-2: two tables with the same model count, another model and no model do not
- ✅ EC-3: several different values give `VALUE_AMBIGUOUS`
- ✅ EC-4: guide read through; `via` takes the path as any other
- ✅ EC-5: only mandatory properties reach value and gaps; not tested on its own
- ✅ EC-6: the same column for two properties: both have values
- ✅ EC-7: `ELEMENT_NOT_LOCATED` and `MODEL_DIFFERS`
- ✅ EC-8: other line ends, spaces and order of members: no hint
- ✅ EC-9: adds nothing; alone `NOTHING_TO_ASSESS`
- ✅ EC-10: both objects have the value
- ✅ EC-11: `#`, empty text and empty attribute count for the hint

## Test data against the INSPIRE schemas
Both `roads.gml` were validated on 2027-01-01 with the XML Schema validator of Java 21 against the schemas published at `inspire.ec.europa.eu/schemas`, `schemas.opengis.net` and `www.w3.org`, loaded before: Road Transport Network 4.0 and 5.0 with all they import, and WFS 2.0 for the collection. Result: 0 errors each. This is not part of the build, which uses no network.

## Measured Limits
- No criterion of this feature states a limit.
- Reading has changed, so PROJ-5 AC-29 (100,000 objects, 60 s, 256 MiB of heap) was measured again by `SizeTest`, three runs each: GeoPackage 2.0 to 2.8 s, GML 2.7 to 3.4 s.
- Worst case for this check, measured once by hand, not in CI: generated GML with 50,000 objects, 7 mandatory elements and nearly every value missing one by one, and 50,000 linked objects with three references each, nearly all leading nowhere. Three runs of the whole check with 256 MiB: 2.9 to 3.0 s. It also finished with 96 MiB.

## Bugs
- None open.
- Fixed after the first acceptance: `docs/dataset-description.md` had 161 lines instead of at most 150 (F-1). It now has 149, still with `to`, the list in `via` and `REFERENCE_NOT_FOUND`.

## Security
- No findings. References are only compared as text, never opened, and decoding cannot fail on broken input.
- A marker in every value, code and reference of a dataset appears in neither evidence, report, output nor log of the released engine.

## Automated Tests
- Unit: 595 passed, new `ReferencesTest`, `LinkTest`, `MandatoryShareTest`, `RoadCoreTest`, `RoadCoreWordingTest`
- Integration and end-to-end: 53, of which 52 passed; new `CompletenessIT` (packaged JAR in the harness) and `CompletenessCommandLineIT` (released engine on the command line)
- Skipped here: `CheckRunnerIT` needs Docker and runs in CI. It uses the sample plug-in, not the new check

## Screenshots
No visible interface.
