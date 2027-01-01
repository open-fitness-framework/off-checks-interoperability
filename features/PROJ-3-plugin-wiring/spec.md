# PROJ-3: Plug-in Wiring: JAR, Manifest, Evidence and Test Harness

**Status:** Planned
**Type:** Platform
**Created:** 2027-01-01

## Dependencies
- PROJ-2 (CI)
- off-engine 0.4.0 from Maven Central: `off-engine-spi` (the `Check` interface), `off-engine-core` (registry and `assess`, for tests) and the runnable `ofe` JAR; image `ghcr.io/open-fitness-framework/off-engine:0.4.0`
- off-core 0.3.0: strict JSON, `ArtifactRef`, digests, `AssertionDefinition`, report verification. Used as it is, nothing of it is built again.
- Template: `open-fitness-framework/off-checks-inspire-tn`, features PROJ-3 (wiring), PROJ-5 (evidence) and PROJ-9 (released engine). Its code may be taken over (Apache 2.0).

## Prerequisites (human)
- None

## User Stories
- As the factory building PROJ-6 to PROJ-14, I want a harness that runs a check from the packaged JAR through the real engine with a few lines of test code, so that every check gets short and realistic tests.
- As the maintainer, I want the build to say precisely when the JAR, its manifest, its service file and its classes disagree, so that an engine never refuses a release at start.
- As the maintainer, I want proof that a plug-in can read a GeoPackage with the SQLite library of the released engine, also in its locked-down check runner, so that the plan for releases 0.1 and 0.2 rests on something tested.
- As a data provider reading evidence, I want to see first how much is met and then each remaining gap with its place, so that I know where to put my effort.
- As a profile author, I want every definition pinned in the tests, so that it never changes silently under the same id.

## Out of Scope
- Real checks and their definitions (PROJ-6 to PROJ-8, PROJ-11 to PROJ-13)
- The dataset description (PROJ-4) and reading real datasets (PROJ-5). The GeoPackage here only proves that the library works.
- Places of crossings in evidence: positions and distances of both road ends (PROJ-12)
- Tests with the profiles and the example data (PROJ-9, PROJ-14)
- Bundled third-party libraries and the proof that they do not clash with the engine: the feature that first needs one adds both
- Release, signing, the check pack descriptor (PROJ-10), including the record of released definitions
- README for data providers (PROJ-9)
- A shared test library for several check packs
- Changes to the engine. The request to make SQLite part of the contract for plug-ins is an issue on off-engine, opened by the maintainer.

## Acceptance Criteria

**Plug-in JAR**
- [ ] AC-1: Given `./mvnw -B verify`, when the module is packaged, then the main artifact `off-checks-interoperability-<version>.jar` is the plug-in JAR, and the POM published with it declares `off-core`, `off-engine-spi`, JSpecify and `sqlite-jdbc` as `provided` and no other runtime dependency.
- [ ] AC-2: Given the main JAR or the sample plug-in JAR, when the content test runs, then every entry is one of: classes under the plug-in's base package; resources under `definitions/`; `META-INF/ofe/plugin-manifest.json`; `META-INF/services/org.openfitnessframework.off.engine.spi.Check`; `META-INF/LICENSE`; `META-INF/NOTICE`; `META-INF/MANIFEST.MF`; the plug-in's own Maven metadata; and directory entries for these. Any other entry fails the test, and the message names the JAR and the entry.
- [ ] AC-3: Given the content test, then it fails in particular for a class of any third-party library (off-core, off-engine-spi, Jackson, JSpecify, `org.sqlite` or another), `module-info.class`, an entry under `META-INF/versions/`, another service file, and a signature file. Each of these cases has a test.
- [ ] AC-4: Given the main JAR, then its `META-INF/MANIFEST.MF` has `Automatic-Module-Name: org.openfitnessframework.off.checks.interoperability` and `Implementation-Version` equal to the plug-in version.
- [ ] AC-5: Given the state after this feature (no real check yet), then the main JAR contains no service file, no plug-in manifest and no definition, and the tests of AC-2 to AC-13 pass on it. Once a feature adds the first check, they apply to it without changes to the tests.

**Manifest consistency** (rules of the engine for plug-in manifest format v1, plus our own)
- [ ] AC-6: Given a plug-in JAR with a service file or a plug-in manifest, when the consistency test runs, then both exist, and the manifest is at most 1 MiB and is a JSON object with exactly the members `format` (`https://open-fitness-framework.org/ofe/plugin-manifest/v1`) and `checks` (a non-empty array); each check has exactly `id` (an absolute URI), `version` (not blank) and `definitions` (a non-empty array); each definition has exactly `definition` (`id` and a SHA-256 `digest`), `path` and `definitionPlugin` (a boolean).
- [ ] AC-7: Given a manifest, then every `path` is relative, uses `/`, has no `.` or `..` segment, lies under `definitions/` and names a file in the JAR whose bytes match the digest and form a valid `AssertionDefinition` according to off-core with the same `id`.
- [ ] AC-8: Given the JAR's classes are loaded, then service file and manifest list the same checks, one to one; for each check `id()`, `version()` and `definitions()` equal its manifest entry, and `definitionPlugin(ref)` supplies a plug-in exactly when the manifest says `true`. No definition is claimed by two checks, and no check id appears twice.
- [ ] AC-9: Given a check and one of its definitions, then `openDefinition(ref)` returns exactly the bytes at the manifest's `path`.
- [ ] AC-10: Given the plug-in's checks, then each `version()` and each manifest `version` equal the Maven project version, without that version being written anywhere but in `pom.xml`.
- [ ] AC-11: Given the manifest and the service file, then the manifest lists its checks sorted by `id` and the service file its classes sorted, one per line.
- [ ] AC-12: Given a sample plug-in JAR that breaks exactly one rule of AC-6 to AC-11, when the consistency test runs on it, then it fails, and the message names the JAR, the rule, and the check and definition where the rule concerns one. Every rule has such a broken sample.

**Definition pins**
- [ ] AC-13: Given the main JAR, when the pin test runs, then the definitions in its manifest (id and digest) equal a list committed in the test sources; any definition added, removed or changed without updating the list fails the test and names the definition. In this feature the list is empty.

**Engine harness**
- [ ] AC-14: Given a plug-in JAR, when the harness starts, then it copies the packaged JAR into a fresh plug-in directory, loads it through the engine's registry without the engine's own checks, and fails with the engine's codes and messages if loading reports a problem.
- [ ] AC-15: Given a snapshot (one file, or a folder with the list of files the check may read), statements (definition and parameters), pinned artifacts and optionally a time limit, when a test runs an assessment, then the harness assesses through the engine with a signing key generated at test time, a fixed clock and fixed ids, verifies the signed report with off-core, and returns for each statement the record (outcome or value, details, limitations) and its evidence files.
- [ ] AC-16: Given the sample check and two small snapshots, one that meets the sample definition and one that does not, when both are assessed, then the records are `earl:passed` and `earl:failed`; given two pinned artifacts of different content and the same snapshot, the records differ as the sample definition states.
- [ ] AC-17: Given a sample measurement, when it is assessed, then the record has the value, its unit and the counts in `details` exactly as the check returned them.
- [ ] AC-18: Given a sample check that runs longer than the time limit, throws, or returns `null`, when it is assessed, then the harness returns the engine's record (`earl:cantTell` with `CHECK_TIMEOUT` or `CHECK_FAILED`) and does not hide it behind a test error.
- [ ] AC-19: Given the same snapshot, statements, artifacts and JAR, when they are assessed twice, then the two report payloads without signature are identical.

**SQLite of the released engine**
- [ ] AC-20: Given a GeoPackage of 1,000 rows that is generated in the test, when a sample check that reads it with `org.sqlite` classes is run by the released `ofe` JAR 0.4.0 as a separate process (`ofe assess` with a plug-in directory), then the record has the number of rows as its value, and the report verifies with off-core. This runs in every `./mvnw -B verify`.
- [ ] AC-21: Given the image `off-engine:0.4.0` with the sample plug-in, when the same GeoPackage is assessed through `ofe serve` and `ofe runner` with the restrictions the engine documents for the runner (own user, no network, read-only root filesystem, no capabilities, no temporary file system besides the job volume), then the record equals that of AC-20 except for ids, times and signature.
- [ ] AC-22: Given the sample check opens the file, then it is opened read-only, a statement that tries to write fails, extension loading and `ATTACH` are refused, and the file's bytes and its folder are unchanged after the assessment.
- [ ] AC-23: Given `org.sqlite` classes as the sample check sees them in AC-20 and AC-21, then they come from the engine, not from the plug-in JAR, and the version of the library equals `sqlite-jdbc.version` in `pom.xml`. A difference fails the test with both versions in the message.
- [ ] AC-24: Given AC-20 to AC-23 are proven, then `docs/stack.md` names the tests that guard the use of the engine's library and says what to do when they fail after a change of the engine's version.

**Evidence**
- [ ] AC-25: Given a check has assessed something, when it writes its evidence, then there is one JSON file (UTF-8, `application/json`) with these members in this order: `definition` (id and digest), `parameters` (as used, including named artifacts), `counts` (`total`, `met`, `notAssessable`), `gaps`, `gapsOmitted`, `hints`, `hintsOmitted` and `truncated`. `total` equals `met` plus `notAssessable` plus the sum of the counts of all gaps, including omitted ones.
- [ ] AC-26: Given gaps of the same kind, when the evidence is written, then they form one group with `code` (`UPPER_SNAKE_CASE`), `message` (an English sentence), `count` and `occurrences`; groups and occurrences are in the order in which they were first found.
- [ ] AC-27: Given an occurrence, then it has a `place` with at least one of `file` (relative path with `/`), `type` (object type), `property` and `object` (the technical address of the object: `gml:id` or row number), and optionally measured numbers with their unit. An occurrence without a file position, for example a column that is not documented, is allowed.
- [ ] AC-28: Given hints, when the evidence is written, then they have the same form as gaps but stand only under `hints`, and neither `counts` nor the result of the check changes with them.
- [ ] AC-29: Given the limits `maxGroups` and `maxOccurrencesPerGroup` from the check configuration (default 100 each, whole numbers from 1 to 10,000), when there are more groups or occurrences, then the file lists only the first ones, the counts stay exact, `gapsOmitted` or `hintsOmitted` gives the number of groups left out, and `truncated` is `true`. A limit outside the range gives a result without a value (for a test: `earl:cantTell`) with the limitation `CHECK_CONFIGURATION_INVALID`.
- [ ] AC-30: Given 1,000,000 gaps of 1,000 kinds with names of 256 ASCII characters for file, type and property, when the evidence is written with the default limits, then at most 10,000 occurrences are kept in memory and the file is at most 16 MiB, the largest evidence file the catalogue accepts (measured on the written file in a unit test).
- [ ] AC-31: Given the same findings in the same order, when the evidence is written twice, also under another system language, time zone and line ending, then the files are byte-identical.
- [ ] AC-32: Given a check hands a value from the data to the evidence writer, then there is no way to have it written: messages come from a fixed list per check with places for names, numbers and addresses only. A test with a marker value in every cell of the sample data finds the marker nowhere in evidence, report, limitations or the engine's log.

**Build**
- [ ] AC-33: Given `./mvnw -B verify` on Java 21 and 25, then all tests except AC-21 run in it, the harness after packaging and against the packaged JAR, and the checks `format`, `verify` and `workflows` are green. Coverage and forbidden-apis keep applying to the main classes; sample plug-in, harness and tests are never part of the main JAR.
- [ ] AC-34: Given a pull request or a push to `main`, then AC-21 runs in a job of its own, `Check runner (Docker)`, in `.github/workflows/ci.yml`. It is skipped with success for changes that touch only documentation. The factory's job image has no Docker, so the factory proves it with a linked run on GitHub. This is the only change to the workflow, and `docs/operations.md` section 9 records the extra job with its own skip for documentation as a deviation.
- [ ] AC-35: Given code taken over from `off-checks-inspire-tn`, then `NOTICE` names that repository, the commit and the packages concerned, and no class added by this feature contains a name of a road or INSPIRE object type, property or code list.

## Edge Cases
- EC-1: A JAR with a manifest but no service file, or the other way round → the consistency test fails (AC-6).
- EC-2: A `path` in the manifest names a folder, uses `\`, is absolute or contains `.` or `..` → the consistency test fails (AC-7).
- EC-3: A definition document with CRLF line endings or a byte order mark → the digest covers the exact bytes; `.gitattributes` keeps definitions and fixtures unchanged, so Windows and Linux give the same digests.
- EC-4: The harness runs before the JAR is packaged, for example from an IDE → it fails with a message that names the missing JAR and the Maven phase that builds it.
- EC-5: A statement's definition digest differs from the registered one → the record is `earl:untested` with `NO_CHECK`, not an error of the harness.
- EC-6: The file of AC-20 is not a SQLite database, is cut off, or is empty → the sample check ends with a result without a value and a fixed code as limitation, and the JVM keeps running.
- EC-7: No gaps and no hints → the evidence file exists with empty lists, `truncated` `false` and the counts.
- EC-8: Nothing to assess (`total` is 0) → the evidence file exists, and the check decides on its own result; the writer reports no share.
- EC-9: A name from the data contains control characters, quotes or characters outside ASCII → it is written as valid JSON, unchanged for a JSON reader. Names longer than 256 characters are cut and end with `…`.
- EC-10: The output folder cannot be written → the check fails, and the engine records `CHECK_FAILED`; no partial evidence file is referenced.

## Load and limits
- **Expected load:** tests use snapshots of a few kilobytes and a GeoPackage of 1,000 rows. In use, a check may report up to a million gaps.
- **Limits:** evidence of at most 16 MiB and at most 10,000 occurrences in memory (AC-30).

## Technical Constraints
- The `org.sqlite` classes come from the engine and are never bundled: classes of the engine win over those of a plug-in, and the library's native code cannot be relocated. Decided with `/init` (`docs/stack.md`).
- No third-party library is bundled.
- No JAR, key or GeoPackage is committed for the tests; they are built or generated at test time.
- Ids of the sample plug-in lie under `https://example.org/`, so that they are never taken for OFF definitions.

## Open Questions
- [ ] _none_

## Product Decisions
- **Take over the whole wiring of `off-checks-inspire-tn`, adapted** (2027-01-01): proven, mostly copying, and an engine never refuses a release at start.
  - Rejected: only what is needed now, without broken samples, because a test that checks nothing would go unnoticed.
  - Rejected: a shared test library first, because it needs its own repository and release before this feature can start.
- **Prove the SQLite library here, on the command line and in the check runner** (2027-01-01): the interface of the engine does not promise it, both releases depend on it, and the demonstration uses the runner.
  - Rejected: command line only, because the gap would stay open until PROJ-9.
  - Rejected: in PROJ-5, because a failure would change the plan late.
- **Platform spec, with one extra CI job approved** (2027-01-01, issue #9): the factory changes workflows only for platform specs, and its acceptance can then read the finished run that proves AC-21. The approval covers only the job `Check runner (Docker)`.
  - Rejected: the maintainer adds the job in a pull request of its own first, because both would have to be kept in step.
  - Rejected: move AC-21 and AC-34 to a later feature, because the proof would come after the features that depend on it.
- **Evidence writer here, with gaps and hints** (2027-01-01): PROJ-6, PROJ-7 and PROJ-8 can then be built independently.
  - Rejected: with the first check, because the other two would have to wait for it.
- **No bundled libraries, checked by the content test** (2027-01-01): the pack needs none. Changed in the cost review.
  - Original: take over the proof with a sample library, as in `off-checks-inspire-tn`. Rejected, because it costs a library and a dependency that nothing uses.
- **Objects are named by their technical address** (`gml:id` or row number), never by their identifier from the data (2027-01-01): enough to find the object, as in `off-checks-inspire-tn`, and in line with "no values from the data".

## Accepted cost drivers
- AC-21 and AC-34, proof in the check runner (notable): kept, because the demonstration on 14 January uses the runner, and nothing else shows that its restrictions allow the library (2027-01-01).
- AC-12, a broken sample for every rule (notable): kept, because only they show that the consistency test finds anything; the cases can be taken over (2027-01-01).
