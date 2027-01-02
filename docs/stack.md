# Stack

> Decided with `/init` on 2027-01-01. The Software Factory reads this file before every architecture, build and QA phase and follows it. Where it says nothing else, the conventions of [`off-checks-inspire-tn`](https://github.com/open-fitness-framework/off-checks-inspire-tn) (`docs/stack.md`) apply; that repository is the template for OFE check plug-ins.

- **Language / runtime:** Java, minimum version 21 (`maven.compiler.release=21`, `.java-version` `21`); CI tests on Java 21 and 25. The plug-in runs in the check workers of the OFE.
- **Framework:** none. One Maven module that implements the check interface of the OFE (`org.openfitnessframework.off.engine.spi.Check`), registered through `META-INF/services` and the plug-in manifest `META-INF/ofe/plugin-manifest.json` (format v1).
- **UI:** none. What people see are definitions, evidence, profiles and the README (`docs/design-system.md`).
- **Data storage, migrations, login:** none. Checks read the snapshot and pinned artifacts the OFE hands them and write evidence only into their output directory.
- **Libraries:**
  - supplied by the OFE, scope `provided`, never bundled: `off-engine-spi`, `off-core`, JSpecify, and **sqlite-jdbc** for GeoPackage. All in the versions of the pinned OFE;
  - from the JDK: StAX for GML, hardened as in `off-checks-inspire-tn` (no DTDs, no external entities, no external loading);
  - bundled: none. A new runtime library needs a decision in a spec and an entry here; it is shaded and relocated.
- **sqlite-jdbc from the OFE:** plug-ins share the class loader of the OFE, which contains sqlite-jdbc unrelocated (checked in the released `ofe` JAR 0.4.0 on 2027-01-01). Bundling it would not work: classes of the OFE win, and its native library cannot be relocated. The check interface does not promise it, so tests with the released OFE guard it (see "SQLite library of the engine" below). An issue on off-engine should make it part of the contract.
- **OFE version:** built against **0.4.0**, which is also the minimum. `off-engine-spi`, `off-engine-core`, the `ofe` JAR of the end-to-end tests, `off-core` 0.3.0 and sqlite-jdbc 3.55.0.0 move together.
- **Tests:** JUnit 5 and AssertJ; integration tests through `off-engine-core` with the packaged JAR; end-to-end tests with the released `ofe` JAR as a separate process, evaluated with off-core; small synthetic fixtures that each change exactly one thing.
- **Quality**, all in `./mvnw -B verify`: Spotless with google-java-format, Error Prone and NullAway, `-Xlint:all -Werror`, JaCoCo (90 % of lines, 85 % of branches), Javadoc with doclint, forbidden-apis (no network, no processes), enforcer.
- **Package manager / build:** Maven via the Maven Wrapper, all versions as properties in `pom.xml`. The wrapper stays at 3.3.4: the factory in version 0.6.2 rejects the `mvnw.cmd` of 3.4.0.
- **Packaging:** a plug-in JAR with only own classes, definitions, manifest, service file, licence and notice; an artifacts archive with everything in `artifacts/` except the examples, plus licence and notice; the pack descriptor `off-deploy-pack.json` (format 1 of `off-deploy`). `scripts/release/pack.py` writes archive and descriptor.
- **Hosting:** none (`docs/operations.md`).
- **Release:** the release component `java-release` of factory-pipelines at the version of `ci.yml`, called in its two stages with our gate between them (`.github/workflows/release.yml`, PROJ-10). Our own part is Python from the standard library in `scripts/release`. The profile `release` in `pom.xml` adds sources, Javadoc and SBOM. Runbook: `docs/operations.md`, section 10.
- **Stack-Packs:** `java-maven`

## Conventions

**Names**
- Coordinates `org.open-fitness-framework:off-checks-interoperability`, base package `org.openfitnessframework.off.checks.interoperability`.
- One subpackage per concern: `…description` (dataset description), `…dataset` (reading GeoPackage and GML behind one interface), `…identifier`, `…reference`, `…documentation`, `…completeness`, `…crossing`, `…evidence`. Only the `Check` classes are public; the rest is in `.internal` packages.

**Rules**
- **Checks know no data model.** No name of a feature type, property, code or theme appears in main code or in a definition. Everything dataset-specific comes from the dataset description, everything purpose-specific from parameters and pinned artifacts.
- **No parameter names a property of the data,** because OFF matches results to requirements only when definition and parameters are identical.
- **The description is never trusted:** it is compared with the data. What it leaves out of an object type it describes counts against it; an object type it does not mention at all is a hint (PROJ-5).
- **Both sides are equal:** checks on two datasets give the same result when the two are swapped.
- The plug-in produces measurements and test results, never limits and never "fit" or "unfit".
- Every definition is pinned by its digest in a test. Once the preparation of a release has recorded a definition, profile, core model or schema, its bytes never change; a change is a new version ([record](decisions/PROJ-10-recorded-documents-never-change.md)).
- Checks are thread-safe, keep no global state, respect the deadline and write only into their output directory.
- Untrusted input: fixed limits for file size of the description, nesting, number and length of names and codes; SQLite is opened read-only, without extensions and without `ATTACH`.
- No values from the data in evidence, messages or test output. Two exceptions, both for codes: evidence shows a code in use that is not explained, with at most 50 characters (PROJ-8), and errors in a dataset description may show a code written there (PROJ-4).
- **Code taken over from `off-checks-inspire-tn`** (GML reading, distances, evidence) is copied with its tests and named in `NOTICE`. A shared library is not made before both packs have been stable for some time.
- Gaps in the check interface become issues in off-engine, ambiguities of OFF issues in the specification repository.

## SQLite library of the engine

Two tests run the sample plug-in with the released OFE. It reads a GeoPackage and puts into its record which library it got and whether writing, `ATTACH` and loading an extension were refused.

| Test | Path | Runs |
|---|---|---|
| `CommandLineIT` | `ofe assess` of the released `ofe` JAR, as a process of its own | in every `./mvnw -B verify` |
| `CheckRunnerIT` | `ofe serve` and `ofe runner` of the released image, with the restrictions of the check runner | in the CI job `Check runner (Docker)`; locally with Docker: `./mvnw -B verify -Dofe.e2e.runner=true` |

When one of them fails after a change of the OFE version:
- **Two versions in the message:** the OFE brings another sqlite-jdbc. Set `sqlite-jdbc.version` in `pom.xml` to the version of the OFE, never the other way round.
- **`sqliteFrom` is not `engine`, or the check fails to load:** the OFE no longer hands its library to plug-ins. Stay on the previous OFE version and open an issue on off-engine. Do not bundle the library; it does not work (see above).
- **`write`, `attach` or `extension` is not `refused`:** the library behaves differently. Find out why before raising the version; the checks rely on it for untrusted files.
- **Only `CheckRunnerIT` fails:** the restrictions of the runner have changed or stop the library. Compare `src/test/resources/runner/compose.yml` with section 1 of off-engine's `docs/operations.md`. Never loosen a restriction to make the test pass.

## Shared libraries

### off-core
- **Repo:** `open-fitness-framework/off-core`
- **Consumed as:** Maven `org.open-fitness-framework:off-core`, scope `provided`, version in `pom.xml` (property `off-core.version`)
- **Placement rule:** the OFF data model, strict JSON, digests, validation and evaluation belong there. What only reads or measures spatial data belongs here.
- **Overview:** `README.md`

## Commands

Defined in `.factory/setup.json`: `install` and the checks `format`, `verify`, `workflows`, `reproducible` (builds the commit twice and compares the JARs), `release-config` (`.factory/release.json` and the versions of the release component) and `release-scripts` (tests of `scripts/release`). `README.md`, `CHANGELOG.md` and `docs/cross-border.md` count as code in CI, because tests and the release read them. `install` only validates the POM and loads what that needs; the quality gates run in the checks, so that the summary of a CI run names the check that failed. CI (`.github/workflows/ci.yml`) runs the same checks on Java 21 and 25 through factory-pipelines, and the test that needs Docker in a job of its own, `Check runner (Docker)`. There is no preview, because there is no service.
