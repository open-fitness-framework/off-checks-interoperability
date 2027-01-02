# Design: PROJ-14 Cross-Border Profiles and the Way from Data to Decision

**Spec:** [spec.md](spec.md)

**Architecture impact:** Key flows: the way from data to decision also for two datasets, with two decisions from one report; Interfaces: two cross-border profiles and four ready-made orders, the profiles planned until now; Cross-cutting: the commands of the guide run in a test; records: no new one, `docs/decisions/PROJ-9-examples-and-digests-only-from-the-generator.md` extended for the new profiles and the orders

## A) Components
```
Published files
+-- two profiles                 cross-border roads, overview map; example Auria–Borea
+-- index artifacts.json         both profiles added
+-- four orders                  one for each combination of versions
+-- README of the examples       "Both countries together"
+-- guide docs/cross-border.md   for data providers and for other borders
+-- README, changelog, runbook

Generator of the examples (test code)
+-- digests of definitions, model and list in both profiles, their entries in the index
+-- the four orders, with the digest of the profile and the version that the README names

Release scripts
+-- prepare                      writes the version into the orders and the README of the examples too
+-- release notes                also list the schemas

Tests
+-- profiles: the same four requirements, other limits, texts, digests
+-- orders: format of the engine, every address belongs to a file
+-- data to decision: four combinations, one report for two decisions, two gaps, four variants, edge cases, time
+-- check runner: the same records for both countries
+-- commands of the guide
+-- release files: eleven definitions, three profiles, list and schema; everything of 0.1.0 unchanged
```

No change to checks, definitions, models or data.

## B) Data Model
**A profile** has the same form as the one of release 0.1. Both have the same four statements (definition and parameters), so one report answers both.

**An order** names the profile for roads, three ids for the pair of datasets, and eight files, each with its path (`auria/…` or `borea/…`) and its address at the tag of the release.

Stored in: `artifacts/profiles`, `artifacts/examples/roads/orders`. Nothing is stored at runtime.

## C) Technical Decisions
- **Each profile has a purpose of its own** (AC-7): the evaluator finds a profile by its purpose, so with a shared one it could not tell them apart.
- **Conditions for reports as in the profile of 0.1** (AC-1): complete coverage, at most one year old.
- **The orders name the profile for roads** (AC-14): the overview map has the same statements, so its decision comes from the same report.
- **The generator writes the orders** (AC-5, AC-14): they contain the digest of the profile. The version comes from the README, which the preparation of a release changes in the same step.
- **Until release 0.2.0 is prepared, the addresses have the tag `v0.1.0`.** That tag exists and has the same data, so the orders work already, on an engine with the new pack.
- **The tests from data to decision stay in the two classes that the release gate runs** (AC-6, AC-15): the gate then covers the new profiles with the files of the release, and the workflow does not change.
- **The guide uses a second, small folder for the list and its index entry** (AC-15): the engine takes several such folders, so nobody has to change the published one.
- **The release notes also list the two schemas** (AC-17), because the criterion counts them among the files to list.
- **CI treats the guide as code** (AC-15): otherwise a change of the guide alone would skip the test of its commands.

## D) Dependencies
- No new packages

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none
- **Runbook:** one more step in "Try a rehearsal version", with the upgrade from 0.1.0 (AC-19). The step that writes orders now names the profile of 0.1, because the index has three

## G) Cost drivers
- **AC-14, ready-made orders:** generator, preparation and a test belong to them · listed in the spec
- **AC-15, a guide whose commands are tested:** the example for another border has to work as written · listed in the spec
- **AC-6 and AC-9, four combinations and four variants with the released engine:** the longest part of the tests · **not listed**, cheaper variant: only both versions 1 and both versions 2

## H) Consequences
At the load from the spec (about 690 links together):
- **Memory:** unchanged
- **Response time:** a few seconds for both countries (limit 30 s); measured in [qa-report.md](qa-report.md)
- **Storage growth:** about 30 KB in the repository, a few KB in a release
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** profiles, verification and evaluation of reports (AC-1, AC-6), digests (AC-5)
- **Candidate to move:** none

## Decision Log
- **Decision:** two complete profile documents, compared by a test | **Simpler alternative:** generate both from one template | **Why not enough:** the record of PROJ-9 says that texts of profiles are written by hand, and a reader should find each text in its file (2027-01-02)
- **Decision:** the orders are generated completely | **Simpler alternative:** write them by hand and only refresh the digest | **Why not enough:** 32 paths and addresses by hand, and the spec wants examples from the generator (2027-01-02)
- **Decision:** the version in the orders comes from the README | **Simpler alternative:** always the version in `pom.xml` | **Why not enough:** between releases that is a snapshot without a tag, so the addresses would lead nowhere (AC-14) (2027-01-02)
- **Decision:** the profiles have "auria-borea" in their file names | **Simpler alternative:** the names without it | **Why not enough:** every border needs its own profile, and the files would clash (2027-01-02)

## Implementation
Built as designed. In addition:
- The table of supported OFE versions in `CHANGELOG.md` already has the row for 0.2.0 (AC-20). The preparation of the release writes the same row again.
- The README says "new in 0.2" about the four checks, which stays true before and after the release.
- The limit for the length of the README in the tests is now that of AC-16 (below 180 lines, before: 150).
- The guide needs a release of 0.2 or a build of this repository, like the README.
