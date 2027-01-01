# QA Report: PROJ-8 Documentation of Elements and Codes (#24)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** `fff233d`

## Result
**Production-ready:** Yes
- Acceptance criteria: 20 of 20 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: types, all columns and named nested parts count; of two named places, one inside the other, only the inner one; the example has 22 elements in both formats
- ✅ AC-2: one case per kind: identifier, geometry, relation, code, measurement, unnamed and not described are key, text, boolean and date are not
- ✅ AC-3: fields of a composed value and the property of a link follow the property they belong to
- ✅ AC-4: texts are compared with the name in the data, with and without path and prefix, the name in the model and the title
- ✅ AC-5: `number` and `integer` need a unit; `1` is one; identifiers, relations and codes need none
- ✅ AC-6: codes by themselves and through `codes`; a title that repeats the code of the data or of the model explains nothing
- ✅ AC-7: value and the four numbers of `key-element-documentation`; example 13 of 13
- ✅ AC-8: value and the same four numbers of `element-documentation`; example 22 of 22
- ✅ AC-9: value, both numbers of codes and both numbers of objects; example 5 of 6
- ✅ AC-10: one gap per element, the first that applies, its sentence says whether it is key; the key measurement lists only key elements
- ✅ AC-11: code, number of objects, first address; both causes have their own sentence
- ✅ AC-12: a code of 50 characters stays, longer ones are cut at the right end; another element is refused; marker test on the command line of the released engine
- ✅ AC-13: hint at 100 objects and 20 values, none at 99 objects or 21 values; no value is shown
- ✅ AC-14: new record `PROJ-8-evidence-shows-only-codes.md`, the one of PROJ-3 is marked as replaced, the five documents agree (read through)
- ✅ AC-15: no value, `NOTHING_TO_ASSESS`
- ✅ AC-16: invalid description and unreadable data: no value, one limitation, errors in the evidence
- ✅ AC-17: three definitions in the JAR; manifest, pin and content tests pass; no data model, theme or INSPIRE in them
- ✅ AC-18: same value, details and number of gaps for both formats, also after an explanation is removed
- ✅ AC-19: value `0.8`, one gap with the code `99` and 24 objects, in both formats
- ✅ AC-20: one hint for each innermost part that is left out, with its number of objects; none for attributes; the value stays

## Edge Cases
- ✅ EC-1: type without explanation: one gap for the type
- ✅ EC-2: "Width" twice gives `REPEATS_NAME`; the longer description explains
- ✅ EC-3: `V_MAX` with "Speed limit" is explained with a unit, otherwise `UNIT_MISSING`
- ✅ EC-4: codes of a list given only by address are not explained
- ✅ EC-5: same column in two types: two gaps
- ✅ EC-6: a model property that the data does not have does not count
- ✅ EC-7: cut after whole characters; two codes that look the same stay two gaps
- ✅ EC-8: a column where every value differs: every value is a gap. The limit of 10,000 codes is tested for reading (PROJ-5), not again through these checks
- ✅ EC-9: an empty column counts
- ✅ EC-10: property without named parts counts once, without hint
- ✅ EC-11: only the inner place counts

## Measured Limits
- No criterion of this feature states a limit.
- The feature changes reading, so the limit of PROJ-5 AC-29 (60 s with 256 MiB of heap) was measured again by `SizeTest`, three runs each: GeoPackage 4.0 to 4.4 s, GML 6.0 to 6.3 s. Each of the three checks reads the data itself.

## Bugs
- None open.

## Security
- No findings. A code can only be written through `ShownCode`, which refuses elements of another kind. Codes are written as JSON strings by the writer and never as part of a sentence. They are not in the report, the output or the log.
- To know: a provider who declares a column with confidential values as a list of codes makes its values visible in the evidence. The guide for data providers says so.

## Automated Tests
- Unit: 475 passed, new `DocumentationTest`, `WordingTest`, `ShownCodeTest`
- Integration and end-to-end: 41, of which 40 passed; new `DocumentationIT` (packaged JAR in the harness) and `DocumentationCommandLineIT` (released engine on the command line)
- Skipped here: `CheckRunnerIT` needs Docker and runs in CI. It uses the sample plug-in, not the new checks

## Screenshots
No visible interface.
