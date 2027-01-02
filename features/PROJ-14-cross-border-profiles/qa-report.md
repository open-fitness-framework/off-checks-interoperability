# QA Report: PROJ-14 Cross-Border Profiles and the Way from Data to Decision (#52)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-02 · **Engine:** off-engine 0.4.0, off-core 0.3.0, Java 21

## Result
**Production-ready:** Yes, if the CI job `Check runner (Docker)` is green
- Acceptance criteria: 18 of 20 passed; AC-10 passed with a stand-in for Docker and is open until CI has run it; AC-19 is written, the maintainer carries it out after the merge
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: two valid profiles of OFF 0.3 with the ids, names and version of the spec (`CrossBorderProfilesTest`)
- ✅ AC-2: the same four statements; limits 1 for roads, at least 0.9 at the crossings for the map
- ✅ AC-3: one to three sentences with reason and source; limits, tolerance and search radius marked as proposals of this project
- ✅ AC-4: invented countries, Directive not adopted yet, Council document 17183/26, no statement of legal compliance, "example" in the name
- ✅ AC-5: digests written by the generator and compared with the files
- ✅ AC-6: all four combinations give the values and decisions of the table, from signed and verified reports (`DataToDecisionIT`)
- ✅ AC-7: both decisions come from the same report
- ✅ AC-8: exactly two gaps: crossing 4 with the distance (14.99 m) and both roads, crossing 7 with the code `99` of Borea; the nine others are only counted
- ✅ AC-9: four variants, each misses exactly its requirement
- ⏳ AC-10: the records are those of the command line, with `ofe serve` and `ofe runner` as plain processes (`CheckRunnerIT`, 2 of 2). Without the restrictions of the containers, see "Limitations"
- ✅ AC-11: see "Measured Limits"
- ✅ AC-12: the tests of PROJ-9 pass with the same expected values (`DataToDecisionIT`, `TwoCountriesIT`)
- ✅ AC-13: part "Both countries together" with table, gaps, corrections, and 16 addresses with their paths (`DocumentsTest`)
- ✅ AC-14: four orders, read by the order reader of the engine 0.4.0; every address is a file of the repository. Also carried out by hand once, with download from the tag `v0.1.0`: the values of AC-6
- ✅ AC-15: guide with 120 lines; every command runs in `ReadmeIT`, also those for another border
- ✅ AC-16: README with 153 lines, names checks and profiles and links the guide
- ✅ AC-17: eleven checks and definitions, three profiles, list of crossings with its schema in the archive; the release notes list all and keep both statements (`test_pack.py`)
- ✅ AC-18: every recorded document of 0.1.0 is in the files again, byte for byte (`test_pack.py`, `RecordedDocumentsTest`)
- ⏳ AC-19: step 5 of "Try a rehearsal version", with upgrade and old reports. Not run on a stack; the parts with `sed` and `jq` were tried with real reports
- ✅ AC-20: "Unreleased" and the row for 0.2.0

## Edge Cases
- ✅ EC-1: one country alone: three requirements without value, with the limitations of the spec, neither profile FIT
- ✅ EC-2: two other networks: ten times `ROAD_MISSING`; name and guide say that the profiles are examples
- ✅ EC-3: other folder names, the other country first: the same values and decisions

## Measured Limits
AC-11, limit 30 s. Data: the published files, about 690 links together. Measured: time around the `ofe assess` process, 3 runs each, in the build container, by `DataToDecisionIT`. The same test checks the median on the CI runner.

| Data | Runs | Median |
|---|---|---|
| Auria 1 and Borea 1 | 3.02 · 3.11 · 3.34 s | 3.11 s |
| Auria 2 and Borea 1 | 2.63 · 2.64 · 2.85 s | 2.64 s |
| Auria 1 and Borea 2 | 3.04 · 3.13 · 3.16 s | 3.13 s |
| Auria 2 and Borea 2 | 2.40 · 2.83 · 2.85 s | 2.83 s |

## Release tried in a copy
`scripts/release/prepare 0.2.0` with the real release component: version in both READMEs and all orders, 8 new documents recorded, none of 0.1.0 changed. The generator then gives the same bytes, and the tests from data to decision pass with the unpacked archive of 0.2.0.

## Bugs
- None open

## Security
- No findings. Signing keys are made when a test runs. No change to the checks, so nothing new reads untrusted data.

## Automated Tests
- Unit: 817 passed · Integration and end to end: 87 passed, 2 skipped (`CheckRunnerIT`, needs Docker) · Release scripts: 18 passed

## Limitations
- There is no Docker in the build container. The CI job `Check runner (Docker)` runs `CheckRunnerIT` for real.
- Java 25 is tested only in CI.
