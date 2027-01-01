# QA Report: PROJ-9 Example Countries Auria and Borea (#32)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Engine:** off-engine 0.4.0, off-core 0.3.0, Java 21

## Result
**Production-ready:** Yes, if the CI job `Check runner (Docker)` is green
- Acceptance criteria: 19 of 20 passed; AC-16 is open until the CI job has run it with Docker (see "Limitations")
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: the generator writes all files without network; a test makes them again and compares every byte (`RoadExamplesTest`)
- ✅ AC-2: shapes mirrored and moved without scaling, inside the stated sea area, Auria north and Borea south of the border (`NetworksTest`). The projection agrees with an independent calculation (Snyder's formulas) to less than 1 mm
- ✅ AC-3: Auria 347 links and 236 nodes, Borea 340 links and 248 nodes; ends exact, each network connected, no value of the sources left (`NetworksTest`)
- ✅ AC-4: one road of each country at each of the ten crossings, the gap of 15 m in version 1 of Auria, same class on both sides (`NetworksTest`)
- ✅ AC-5: four complete folders, 925 KB (Auria) and 359 KB (Borea) each, limit 2 MB; git leaves their bytes alone (`artifacts/** -text`)
- ✅ AC-6: both Auria files validated with the Java XML Schema validator against the published INSPIRE schemas (TN-RO 4.0 and the schemas they import): 0 errors each. The description differs from the ready-made one only in the four allowed places
- ✅ AC-7: tables `STR_ABS` and `STR_KNO` with capital column names, more than four columns of its own, identifier columns with a prefix; the road class is the only element with codes
- ✅ AC-8: 24 sections with `99`, one at crossing 7; the two GeoPackages are the same byte for byte; the descriptions differ in one added code
- ✅ AC-9: the two GML files differ in two lines: the last point of one link, and its node
- ✅ AC-10 to AC-12: valid profile with the six requirements, sources, notes and pinned digests (`RoadProfileTest`)
- ✅ AC-13: signed reports verified and evaluated: Auria 1 and 2 FIT, Borea 1 NOT_FIT with 0.8 (4 of 5), Borea 2 FIT (`DataToDecisionIT`)
- ✅ AC-14: exactly one gap, code `99`, 24 sections
- ✅ AC-15: six variants, each misses exactly its requirement
- ⏳ AC-16: not yet seen in the real check runner, because there is no Docker here. With `ofe serve` and `ofe runner` as plain processes, the records are the same as on the command line (`CheckRunnerIT`, 2 of 2)
- ✅ AC-17: measured in the build container, not on the CI runner, far below the limit; see "Measured Limits"
- ✅ AC-18, AC-19: credits, terms, changes and the map (`DocumentsTest`); map looked at in the browser
- ✅ AC-20: README with 138 lines, limit 150; its commands run in a test with Borea 1 (`ReadmeIT`)

## Edge Cases
- ✅ EC-1, EC-2, EC-3: connected part, lowest classes first, bends of at most 400 m, no node where roads only cross (`SelectionTest`, `NetworksTest`)
- ✅ EC-4: copies and digests are written by the generator; a test fails if they are out of date
- ✅ EC-5: the engine version comes from `pom.xml`

## Measured Limits
AC-17, limit 30 s. Data: the four datasets of this repository. Measured: time around the `ofe assess` process with all six checks, 3 runs each, in the build container, by `DataToDecisionIT`. The same test checks the median against the limit on the CI runner.

| Dataset | Runs | Median |
|---|---|---|
| Auria 1 | 2.26 · 2.57 · 2.77 s | 2.57 s |
| Auria 2 | 2.39 · 2.59 · 2.87 s | 2.59 s |
| Borea 1 | 1.66 · 1.75 · 1.76 s | 1.75 s |
| Borea 2 | 1.68 · 1.69 · 1.74 s | 1.69 s |

## Bugs
- None open

## Security
- No findings. Keys and the trust policy are made when a test runs; the generator has no network access; no names or identifiers of the sources are in the files.

## Automated Tests
- Unit: 638 passed · Integration and end to end: 68 passed, 2 skipped (`CheckRunnerIT`, needs Docker)

## Limitations
- There is no Docker in the build container. The two skipped tests passed locally with a stand-in that starts the same released engine as two processes, without the restrictions of the containers. The CI job `Check runner (Docker)` runs them for real.
- Java 25 is tested only in CI.
