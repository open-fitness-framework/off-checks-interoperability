# Design: PROJ-3 Plug-in Wiring: JAR, Manifest, Evidence and Test Harness

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `evidence` is built, its code lies in `evidence/internal/`; Data and state: the evidence file is written; Cross-cutting: limits of the evidence, versions taken from the POM, tests against the packaged JAR and the released engine; Known debt: the tests that guard the engine's SQLite library exist; records: new `docs/decisions/PROJ-3-evidence-only-through-the-writer.md`

## A) Components
```
Plug-in (main code)
+-- evidence                     writes the one evidence file of a check
|   +-- limits                   reads maxGroups and maxOccurrencesPerGroup, refuses anything else
|   +-- kinds of findings        each check lists its codes, sentences and measured quantities once
|   +-- places                   file, object type, property, address of the object
|   +-- gaps and hints           grouped and counted, only the first ones kept
+-- facts of this build          the version, taken from pom.xml

Build
+-- main JAR                     own classes, LICENSE and NOTICE; no bundled library
+-- plug-in manifest             a later check's version is filled in from pom.xml
+-- released ofe JAR 0.4.0       fetched from Maven Central for the tests, never on a class path

Tests
+-- content test                 every entry of a JAR against the list of allowed entries
+-- consistency test             manifest, service file and classes; one broken sample or more per rule
+-- definition pins              the list of definitions, empty for now
+-- sample plug-in               built during the test, ids under https://example.org/
|   +-- words                    a test with a parameter or a pinned list
|   +-- misbehaving              too slow, throws, returns nothing, cannot write its evidence
|   +-- GeoPackage               counts rows; finds cells that are no numbers and writes evidence
+-- engine harness               packaged JAR, real registry, signed and verified report
+-- command line                 ofe assess of the released JAR as a process of its own
+-- check runner                 ofe serve and ofe runner from the released image, needs Docker

CI
+-- Checks (Java 21), Checks (Java 25)   unchanged
+-- Check runner (Docker)                new job, skipped with success for documentation only
```

## B) Data Model
Nothing is stored beyond one evidence file per check and statement, in the output folder the engine provides. The engine keeps or discards it. The file has the members in the order of AC-25.
- An object's address is text for an id of the format and a number for a row number, so that the two cannot be confused.
- Measured numbers of an occurrence stand under `measured`, each with name, value and unit.
- A name longer than 256 characters is cut to 256 in total; the last one is `…`.
- The parameters are written with their members sorted, so that equal parameters give equal bytes.

Limits: default 100 groups and 100 occurrences per group, for gaps and hints each. Never more than 10,000 occurrences in memory and 16 MiB in the file, whatever the configuration says; gaps come before hints when space runs out.

## C) Technical Decisions
- **The wiring of `off-checks-inspire-tn` is taken over and adapted** (AC-2 to AC-19): it is proven with the engine. What only served bundled libraries is left out.
- **No shading** (AC-1, AC-2): nothing is bundled, so the plain JAR is the plug-in JAR.
- **Broken samples come from one model** (AC-12): the builder creates the good sample, and every broken one changes a single thing. The test also checks that no rule lacks a broken sample.
- **The sample uses the real evidence writer** (AC-29, AC-32): its source is compiled into the sample's own package during the test. So the writer is proven inside the engine before the first real check exists, and the sample JAR still holds only its own classes.
- **Values have no way into the evidence** (AC-32): a check declares its findings in a fixed list with codes, sentences, quantities and units. When it reports one, it can pass only names, numbers and addresses. There is no parameter for free text.
- **The counts cannot contradict each other** (AC-25): the writer adds them up itself; a check only says "met", "not assessable" or "gap".
- **Checks take their version from `pom.xml`** (AC-10): the build fills it into one class and into the plug-in manifest.
- **The sample opens SQLite as the engine's own check does** (AC-22): read-only, unchanging, no extensions, nothing attached. It tries each forbidden action and puts the outcome into its record, so the same proof works in the harness, on the command line and in the runner.
- **Where the library comes from is part of the record too** (AC-23): its version, and whether its classes belong to the engine or to the plug-in.
- **The runner test uses the released image unchanged** (AC-21): the sample plug-in is mounted read-only, as operators do, with the settings the engine documents. Keys, tokens, certificates and the GeoPackage are made during the test.

## D) Dependencies
- `sqlite-jdbc` 3.55.0.0, supplied by the engine, never bundled: for the sample and later for reading GeoPackage (AC-1, AC-20)
- `off-engine-core` 0.4.0, tests only: registry and assessment (AC-14)
- Build plug-ins: `templating-maven-plugin` for the version (AC-10), `maven-dependency-plugin` to fetch the `ofe` JAR (AC-20), `maven-failsafe-plugin` for tests after packaging (AC-33)

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none, not a service
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none
- **Pipeline:** one job `Check runner (Docker)` in `ci.yml` with a small script that recognises documentation-only changes; approved in issue #9 and recorded in `docs/operations.md`, section 9

## G) Cost drivers
- **AC-21, AC-34:** a second way through the engine with its own job, services, test gateway and certificates · listed in the spec
- **AC-12:** a broken sample for every rule · listed in the spec
- **AC-30, AC-32:** grouping with fixed limits, and no free text, shape the whole evidence writer · **not listed**, cheaper variant: keep all findings in memory and trust the checks not to pass values
- **AC-20:** the released `ofe` JAR is downloaded and started in every build · **not listed**, cheaper variant: only the harness, in the same process

## H) Consequences
At the load from the spec (tests with a few kilobytes and a GeoPackage of 1,000 rows; in use up to a million gaps):
- **Memory:** at most 10,000 occurrences with their names, and one number for each kind of gap beyond the limit
- **Response time:** unchanged for users; the build gets longer by the harness and the command line runs
- **Storage growth:** at most 16 MiB of evidence per check and statement
- **Running cost:** none, GitHub Actions is free for public repositories

## I) Shared code
**off-core `0.3.0`** (read from: tag `v0.3.0`)
- **Reused:** strict JSON, references and digests, assertion definitions, typed values, canonical JSON, report verification (AC-7, AC-15, AC-20)
- **Candidate to move:** the JSON writer with a fixed member order. off-core writes only canonical JSON with sorted members, which cannot give the order of AC-25. It is built here because the spec asks for the evidence writer here.

## Decision Log
- **Decision:** a check passes typed parts (name, number, address) and a kind from its fixed list | **Simpler alternative:** a ready-made message text | **Why not enough:** AC-32 asks that there is no way to write a value; a text could hold anything (2027-01-01) → record docs/decisions/PROJ-3-evidence-only-through-the-writer.md
- **Decision:** a hard limit on occurrences and bytes in addition to the two configured limits | **Simpler alternative:** only the configured limits | **Why not enough:** the largest configured values, or names full of control characters, would exceed 16 MiB, and the engine would reject the whole result (2027-01-01)
- **Decision:** the sample compiles the evidence sources into its own package | **Simpler alternative:** test the writer in unit tests only | **Why not enough:** AC-32 looks for the marker in the engine's report and log, and PROJ-4 needs the same way for the description (2027-01-01)
- **Decision:** the plug-in folder is mounted into the released image | **Simpler alternative:** none is simpler; the template builds an image of its own | **Why not enough:** the template's way needs a Dockerfile that nothing else uses (2027-01-01)
- **Decision:** the version is filled in by the build | **Simpler alternative:** read it from the JAR's manifest at run time | **Why not enough:** it would be missing wherever classes are not loaded from the JAR, such as in unit tests (2027-01-01)
- **Decision:** unknown members of the check configuration are refused like a limit out of range | **Simpler alternative:** ignore them | **Why not enough:** a misspelt limit would go unnoticed (2027-01-01)

## Implementation
Built as planned. Small differences:
- The GeoPackage of the command line and runner tests carries a marker in every cell, so AC-20 and AC-32 are shown with the same run.
- The sample has one more misbehaving definition, whose output folder is gone when it writes its evidence (EC-10).
- The extra job needs no image of its own, and its cache is separate from that of the other checks.
