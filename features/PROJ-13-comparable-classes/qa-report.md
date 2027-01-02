# QA Report: PROJ-13 Comparable Classes at Crossings (#50)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-02 · **Commit:** `9c5911d`

## Result
**Production-ready:** Yes
- Acceptance criteria: 14 of 14 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0 open

## Acceptance Criteria
- ✅ AC-1: exactly `crossings`, `links`, `searchRadiusMetres` and `codeList`; a tolerance is refused
- ✅ AC-2: the property is found by the address of its code list, `http` and `https` alike; none or several give `MODEL_UNUSABLE`
- ✅ AC-3: `CROSSINGS_UNUSABLE`, `TWO_NETWORKS_NEEDED` and `REFERENCE_SYSTEM_NOT_SUPPORTED` as in `connected-crossings`; both checks use the same code for it
- ✅ AC-4: the nearest pair on both main networks; otherwise the end nearest to the crossing, on the main network if there is one; the distance does not matter
- ✅ AC-5: a code that the pinned model lists, or that the description maps to one; what only the copy next to the data lists does not count
- ✅ AC-6: different classes are comparable
- ✅ AC-7: value and the three numbers in the details count crossings
- ✅ AC-8: one gap for each side that is the cause, with place and, for `CLASS_NOT_EXPLAINED`, the code in use
- ✅ AC-9: hint `CLASS_DIFFERS` with both shared codes in the order of the folders; the value stays
- ✅ AC-10: the definition says both; it also says that `total` counts gaps
- ✅ AC-11: versions 1: 0.9 with one gap, `CLASS_NOT_EXPLAINED` at crossing 7 for Borea with `99`; versions 2: 1, no gap, no `CLASS_DIFFERS` (`ExampleClassesTest`, and with the packaged JAR through the engine in `TwoCountriesIT`)
- ✅ AC-12: 1, with `CLASS_DIFFERS` at crossings 2 and 9 (`ExampleClassesTest`)
- ✅ AC-13: 0.9 with `CLASS_MISSING` at crossing 5, as a variant of version 2 (`ExampleClassesTest`)
- ✅ AC-14: see "Measured Limits"

Where no test is named, it is `ComparableCrossingClassesCheckTest`.

## Edge Cases
- ✅ EC-1: two gaps; the crossing counts once in value and details, `total` of the evidence has both gaps
- ✅ EC-2: different classes through linked objects: `CLASS_MISSING` and the hint `LINK_AMBIGUOUS`
- ✅ EC-3: `ROAD_MISSING` and `CLASS_NOT_EXPLAINED` are both listed
- ✅ EC-4: a code mapped to one that only the copy has: no shared meaning
- ✅ EC-5: long codes are cut, addresses at their beginning

## Measured Limits
- ✅ AC-14: 8.8, 8.5, 8.3 s, median 8.5 s (limit 120 s) · two networks with 100,000 links each, a class on each link, and 1,000 crossings, made in `CrossingsSizeTest`. Each run in a Java process of its own with `-Xmx256m`, time around the check, 3 runs. Measured in the job container with 4 cores, not on the CI runner; the same test runs there on every change. With other tests at the same time the median was 16.5 s

## Bugs
None open. Found and corrected while testing:
- The same shared code, mapped on one side and written in full on the other, counted as different.

## Security
- **Values from the data:** a marker in names of nodes and in other columns, and all coordinates with seven decimals, were searched for in evidence, report and output of the released engine. Only positions of the public list appear. A code without a shared meaning is in the evidence, and not in the report or the output (`CrossingsCommandLineIT`).
- **Influence of the provider:** changing the copy of the model next to the data does not make a code comparable.
- **Network and processes:** none, checked in the build. The address of the code list is only compared.

## Automated Tests
- Unit: 802 green · Integration with packaged JAR and released engine: 73 green, 2 skipped (`CheckRunnerIT` needs Docker, runs in its own CI job) · Release scripts: 16 green

## Screenshots
None, there is no user interface.
