# QA Report: PROJ-5 Reading Datasets: GeoPackage and GML (#16)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** the commit before this report; the pull request names the verified commit

## Result
**Production-ready:** Yes
- Acceptance criteria: 31 of 31 passed
- Bugs: Critical 0 · High 0 · Medium 2 (fixed) · Low 3 (fixed)

## Acceptance Criteria
- ✅ AC-1: a GeoPackage named `.gml` is read; empty file, JSON, other XML, GML 3.1 and SQLite without the mark are refused
- ✅ AC-2: a broken file that is not described is not opened and gives a hint
- ✅ AC-3: cut-off and damaged GeoPackage, broken GML with line and column; errors and views are never returned together
- ✅ AC-4: rows with their row number, also if a column is named `rowid`
- ✅ AC-5: collections of GML, WFS and others, a single object as root, an object without `gml:id`
- ✅ AC-6: exact names, unknown prefix, view and virtual table
- ✅ AC-7: hints with the number of objects in both formats
- ✅ AC-8: all columns with key and geometry; all direct properties without `gml:boundedBy`
- ✅ AC-9: described and not described elements
- ✅ AC-10: nested elements with their container, and the names of all others
- ✅ AC-11: unusual column names; ten wrong forms of a path
- ✅ AC-12: missing column, and a path that never occurs
- ✅ AC-13: the three numbers add up, in both formats
- ✅ AC-14: `NULL`, empty text, spaces, `xlink:href`, `nilReason`, missing property
- ✅ AC-15: values for nothing, with and without explanation in the model
- ✅ AC-16: number, first object and code of the model; codes from `xlink:href`
- ✅ AC-17: composed values with empty fields
- ✅ AC-18: no, one, several equal and several different linked objects, in both formats; a GML link finds nothing in another file; keys stored as texts are compared exactly, as numbers by value
- ✅ AC-19: identifiers one after the other, also composed and linked, and with links across files
- ✅ AC-20: all types, curves, empty geometries
- ✅ AC-21: header, table, `srsName` on and around a geometry, not recognised systems
- ✅ AC-22: equal views of the parks and trees example
- ✅ AC-23: equal under a Turkish locale with Arabic digits and another time zone, and in another folder
- ✅ AC-24: errors of several files in order, the first 100, both limitations, also through the engine
- ✅ AC-25: writing, `ATTACH` and loading an extension fail; the file stays unchanged
- ✅ AC-26: document type declaration refused; a local server received no request
- ✅ AC-27: every limit exactly reached and exceeded by one
- ✅ AC-28: a marker in the data appears in no error and no hint
- ✅ AC-29: see "Measured Limits"
- ✅ AC-30: 100,000 objects in two object types are read, one more is refused
- ✅ AC-31: see "Measured Limits"

## Edge Cases
- ✅ EC-1 to EC-12: covered by `GeoPackageTest`, `GmlTest`, `SafetyTest` and the criteria above

## Measured Limits
- ✅ AC-29 (limit 60 s with 256 MiB of heap): median **1.8 s for GeoPackage** (1.73, 1.83, 1.88) and **2.7 s for GML** (2.74, 2.66, 2.75). Volume: 100,000 objects with 10 elements, a code, a composed identifier and a linked value on every object. Method: `SizeTest` generates the data and starts a Java process with `-Xmx256m` for each of 3 runs; time around the reading, in the factory container. The same test measures and enforces the limit on the CI runner.
- ✅ AC-31 (limit 5 s): at most 0.14 s in six interruptions, at the start and after 50 and 300 ms, with the same data. On Linux the test also looks for open files: none.
- ✅ AC-27, AC-30: exactly at each limit is read, one more gives an error that names the limit

## Bugs
- **B-1 (Medium, fixed):** a table with columns named `rowid`, `_rowid_` and `oid` gave a value of a column as the address of an object, which could have reached the evidence. Now an error.
- **B-2 (Low, fixed):** a table without row numbers was reported as a damaged file. Now the message names the cause.
- **B-3 (Low, fixed):** a GeoPackage could not be read under a system language with other digits.
- **B-4 (Medium, fixed; found in the acceptance, F-1):** a GML link also found an object with the same `gml:id` in another file, which then got a value that was not its own. Now an id counts only within its file, also for identifiers.
- **B-5 (Low, fixed; found in the acceptance, F-2):** the text keys `1` and `1.0` of a GeoPackage were the same key. Now only numbers are compared by value.

## Security
- SQLite is read-only and immutable, without extensions, `ATTACH` and trusted schema. Names from the data are quoted or passed as parameters.
- XML without document type declarations, entities or external addresses; sizes are checked before the parser keeps them.
- Limits of our own protect the memory where the spec has none (see the design).
- Codes are in the view because checks compare them. Each check must keep them out of its evidence; the decision record says so.

## Automated Tests
- Unit: both formats, equal views, safety, encodings, limits, size, interruption
- Integration: a sample check reads data through the real engine
- End-to-end: released `ofe` JAR on the command line; the check runner needs Docker and runs in CI

## Screenshots
None, the plug-in has no user interface.
