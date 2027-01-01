# QA Report: PROJ-3 Plug-in Wiring: JAR, Manifest, Evidence and Test Harness (#9)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Java:** 21 and 25

## Result
**Production-ready:** Yes
- Acceptance criteria: 35 of 35 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria

**Plug-in JAR**
- ✅ AC-1: main artifact and POM scopes (`PluginJarIT`)
- ✅ AC-2: allow-list on main and sample JAR; the message names JAR and entry (`JarContentRules`, used by `PluginJarIT` and `SamplePluginTest`)
- ✅ AC-3: a test for every named case, `org.sqlite` and another library included (`JarContentRulesTest`)
- ✅ AC-4: module name and version (`PluginJarIT`)
- ✅ AC-5: no service file, manifest or definition in the main JAR, and the same tests pass on it (`PluginJarIT`)

**Manifest consistency and pins**
- ✅ AC-6 to AC-9, AC-11: rules in `ManifestConsistency`, each with a broken sample
- ✅ AC-10: version only in `pom.xml` (`VersionFromPomTest`, `ManifestConsistencyTest`)
- ✅ AC-12: every rule has a broken sample; a test fails if one is missing (`ManifestConsistencyTest`)
- ✅ AC-13: empty list for the main JAR; added, removed and changed definitions are named (`DefinitionPinsTest`)

**Engine harness** (`EngineHarnessIT`)
- ✅ AC-14: fresh plug-in folder, real registry, engine codes in the message
- ✅ AC-15: file and folder snapshots, artifacts, time limit, signed report verified, records and evidence returned
- ✅ AC-16: passed and failed; two pinned artifacts give different records
- ✅ AC-17: value, unit and details of a measurement
- ✅ AC-18: too slow, throws, returns `null`
- ✅ AC-19: identical payloads, also with a second harness

**SQLite of the released engine**
- ✅ AC-20: 1,000 rows through `ofe` 0.4.0 as a separate process, report verified (`CommandLineIT`)
- ✅ AC-21: the record equals that of the command line, in the released image with the documented restrictions (`CheckRunnerIT`, [run on GitHub](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53166780111/job/164639515539), 1 run, 0 skipped). There is no Docker here, so GitHub is the only proof
- ✅ AC-22: write, `ATTACH` and extension refused; file and folder unchanged (`CommandLineIT`)
- ✅ AC-23: classes from the engine, version 3.55.0.0 as in `pom.xml` (`CommandLineIT`)
- ✅ AC-24: section "SQLite library of the engine" in `docs/stack.md`

**Evidence** (`EvidenceWriterTest`)
- ✅ AC-25 to AC-28: members and order, groups, places, hints apart
- ✅ AC-29: limits, counts stay exact, wrong limits give no value; also through the engine (`EngineHarnessIT`)
- ✅ AC-30: see "Measured Limits"
- ✅ AC-31: byte-identical under another language, time zone and line ending
- ✅ AC-32: no parameter for values; the marker is in no evidence, report or log (`CommandLineIT`)

**Build**
- ✅ AC-33: `verify` green here on Java 21 and on Java 25.0.5.1, and in [CI](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53166780111) on both; `format`, `workflows` and `reproducible` green; test code is never in the main JAR
- ✅ AC-34: job `Check runner (Docker)`, [linked run](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53166780111/job/164639515539); recorded in `docs/operations.md`, section 9. The skip for documentation was tested with the script on six kinds of change in a throwaway repository, not yet with a real documentation change on GitHub
- ✅ AC-35: `NOTICE` names repository, commit and packages; a search of the added classes for names of road or INSPIRE types, properties and code lists found none

## Edge Cases
- ✅ EC-1, EC-2: broken samples (`ManifestConsistencyTest`)
- ✅ EC-3: digests cover the exact bytes, with CRLF and byte order mark (`ManifestConsistencyTest`)
- ✅ EC-4, EC-5: missing JAR, other digest (`EngineHarnessIT`)
- ✅ EC-6: empty, no database, cut off at six lengths: no value, `GEOPACKAGE_UNREADABLE`, and the next file is read in the same process (`EngineHarnessIT`)
- ✅ EC-7, EC-8, EC-9: empty lists, nothing to assess, special characters and long names (`EvidenceWriterTest`)
- ✅ EC-10: no partial file (`EvidenceWriterTest`), `CHECK_FAILED` without evidence (`EngineHarnessIT`)

## Measured Limits
- ✅ AC-30: 9,274,591 bytes (8.8 MiB, limit 16 MiB) and 10,000 occurrences kept (limit 10,000) at 1,000,000 gaps of 1,000 kinds with 256-character names for file, type and property · Method: gaps generated in the unit test, size of the written file, one run (the result is the same every time, AC-31)
- Worst case beyond the spec, 10,000 groups with names of control characters: the file stays below 16 MiB

## Do the tests notice a fault?
Each fault was put into a throwaway copy; none was committed. All four were found.

| Fault | Found by |
|---|---|
| `sqlite-jdbc.version` set to 3.50.3.0 | `CommandLineIT`, message with both versions |
| sample opens the GeoPackage with `ATTACH` allowed | `CommandLineIT`: `attach` is "allowed" |
| sample passes a cell value as a name to the evidence | `CommandLineIT`: marker found |
| stray file in the main JAR | `PluginJarIT`, message with JAR and entry |

## Bugs
- None open. Found and fixed during the build: the evidence writer needed 17 s for the tests with control characters because of slow escaping; now about 5 s.

## Security
- The sample reads untrusted files read-only, without extensions and without `ATTACH`.
- Limit to know: the evidence writer cannot tell a name from a value. A check that passes a cell as a name would leak it, so every new check needs its own marker test (decision record).
- Keys, tokens, certificates and GeoPackages are generated at test time; the secret scan is clean. The new CI job has read access to the repository only.

## Automated Tests
- Unit: 98 green · Integration, with the packaged JAR and the released engine: 27 green, 1 skipped without Docker (`CheckRunnerIT`) · Coverage: 99.3 % of lines, 95.6 % of branches

## Screenshots
None, there is no user interface.
