# QA Report: PROJ-6 Identifier Completeness and Uniqueness (#22)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** `90cb430`

## Result
**Production-ready:** Yes
- Acceptance criteria: 15 of 15 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: the identifier of the model is the main one if it has a place, otherwise the first addition; several additions with the role `id` are accepted, with and without a model
- ✅ AC-2: `prefix` beside `from` and in an addition; `PREFIX_NOT_ALLOWED` without the role `id`; empty, too long or no text gives `VALUE_INVALID`; schema and reader agree on all cases; the guide has examples for both and, after PROJ-8 was merged and it was shortened, 146 lines (at most 150, PROJ-4 AC-26)
- ✅ AC-3: types with a geometry or an identifier count, tables with neither do not, in both formats
- ✅ AC-4: the value is the share of objects with a main identifier; both numbers in `details`
- ✅ AC-5: all three gaps with their place; a type without identifier is one occurrence with its number of objects
- ✅ AC-6: main identifiers compared over the whole dataset, further ones within their type
- ✅ AC-7: value and four counts in `details`
- ✅ AC-8: every object that shares an identifier is a gap with the number of sharing objects; the identifier is not in the evidence
- ✅ AC-9: exact comparison with prefix, without spaces around the value
- ✅ AC-10: hint for a key column of whole numbers without prefix; the value stays the same. A key column with texts gives no hint (see design.md, Decision Log)
- ✅ AC-11: no value, `NOTHING_TO_ASSESS`, status `inapplicable`, for both checks
- ✅ AC-12: `DESCRIPTION_INVALID` and `DATASET_UNREADABLE` without a value, errors in the evidence
- ✅ AC-13: manifest, pin and content tests pass with both checks; a test searches the definitions for names of data models and themes
- ✅ AC-14: parks and trees through the engine harness: same value, details and number of gaps for GML and GeoPackage
- ✅ AC-15: see Measured Limits

## Edge Cases
- ✅ EC-1: numbers from 1 in two tables are not unique; with a prefix per type they are
- ✅ EC-2: the same type in two files: main identifiers compared over both
- ✅ EC-3: three objects, three gaps, each with the number 3
- ✅ EC-4: composed identifier with an empty field: a gap of completeness, not counted for uniqueness
- ✅ EC-5: main and further identifier with the same value: no conflict
- ✅ EC-6: `a` + `/1` and `a/` + `1` are the same identifier
- ✅ EC-7: model identifier without a place, two additions: the first is the main one
- ✅ EC-8: two identifiers in a model file: still `MODEL_INVALID`

## Measured Limits
- ✅ AC-15, GeoPackage: median 2.0 s (1.9, 2.0, 2.0) at 100,000 objects, limit 90 s
- ✅ AC-15, GML: median 2.9 s (2.9, 2.9, 2.8) at 100,000 objects, limit 90 s

Method: `IdentifierSizeTest` generates the data with composed identifiers of 100 characters and a prefix, and starts a Java process with 256 MiB of heap (`-Xmx256m`) for each of 3 runs. The time is taken around the check. All runs succeeded. Measured in the job container of the factory, not on the CI runner; the same test runs there too and fails above the limit.

## Bugs
- None open. Found and fixed during the build: two entries of a description that name the same GML type with two prefixes; the values of the first were not counted.

## Security
- No findings. The checks open only files that the description names, use no network and start no processes.
- A marker in all data does not appear in evidence, report or output of the released engine.
- Memory is bounded for hostile files: fingerprints instead of texts, at most 500,000 values per pass.

## Automated Tests
- Unit: 453 passed · Integration: 37 passed, 1 skipped (`CheckRunnerIT` needs Docker, which the job container does not have)
- Coverage gates, Javadoc, forbidden APIs, `actionlint` and the reproducible build passed

## Screenshots
None, the plug-in has no user interface.
