# Operations: off-checks-interoperability

> Created by `/init` on 2027-01-01. Basis: the Software Factory operations conventions (`conventions/README.md` in the factory repo).
> Where nothing is stated, the convention applies. Every deviation is listed under "Deviations" below with a reason.
> **Never put secret values here**, only their names.

**Operating mode:** not a service. off-checks-interoperability is a check plug-in. It reaches its users as a check pack on GitHub Releases, installed with `off-deploy pack install`, and as a JAR on Maven Central. It runs inside an OFE that someone else operates.

## 1. Environments and placement

| Environment | Where | Trigger | Data |
|---|---|---|---|
| test | GitHub runner (CI only), Java 21 and 25 | every pull request, push to `main` | synthetic fixtures and example data; signing keys and trust policies generated at test time |
| staging, production | not applicable: nothing is deployed from here | – | – |

Releases go to GitHub Releases and Maven Central, started by a tag `v*` and approved on the GitHub environment `release` (PROJ-10).

The example data is served as release files and from the tagged repository, over public HTTPS. This repository operates no server for it.

## 2. Orchestration tier

Not applicable: nothing is deployed. No environment runs on the factory server, so no capacity calculation is needed.

**Memory for operators:** each check pack needs its own share in the check runner. With `off-deploy` 0.1.0 the runner needs 662 MiB + (1 + number of packs with checks) × 918 MiB; its default fits one pack. This pack beside `off-checks-inspire-tn` therefore needs a higher `RUNNER_MEMORY`. `off-deploy` warns with `RUNNER_MEMORY_LOW` and names the value to set.

## 3. State, backup and restore

**State:** none. Checks read the snapshot and pinned artifacts the OFE hands them and write only evidence. Nothing has to be backed up.

| Files and memory at runtime | Where | Owner and lifetime |
|---|---|---|
| Evidence | output directory of the check | the job of the OFE; the plug-in keeps no copy |
| Data read from a dataset | memory, within one call of a check | gone when the call ends; no caches across calls, no global state |
| GeoPackage | snapshot, opened read-only and immutable | SQLite writes no journal next to it (proven by `CommandLineIT`, PROJ-3) |
| Native library of SQLite | temporary directory of the Java process, unpacked by the OFE's own library | with the check runner: private directory of the check worker, deleted by the OFE after the job. With `ofe assess`: the operator's temporary directory, because plug-ins run in the process of the command line. It holds no data |

The checks themselves create no temporary files outside their output directory. A feature that needs more records it here in its own pull request.

Build output (`target/`) and the local Maven repository exist only at build time.

- **Source of truth:** the GitHub repository. Files of a release are never replaced.
- **Offline copy of the release signing key (GPG):** the same OFF release signing subkey as the other OFF repositories; its place is named in off-core's `docs/operations.md`, section 3.

## 4. Health

Not applicable: a plug-in has no endpoints. The OFE refuses to start when the JAR, its manifest or a digest is wrong. For this project the equivalent is a green CI run on `main`.

## 5. Observability and watchdog

Not applicable: no process of its own. The checks do not log; they report through results, limitations and evidence. CI failures on `main` and Dependabot alerts reach the maintainers through GitHub.

## 6. Secrets

No Infisical project: no runtime and no hosts. Secrets exist only for releases (PROJ-10), with the same names and purposes as in `off-checks-inspire-tn` (`docs/operations.md`, section 6):

| Name | Where | Purpose |
|---|---|---|
| `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_TOKEN` | environment `release` | user token of the Central Portal |
| `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE` | environment `release` | the OFF release signing subkey only, and its passphrase |
| `RELEASE_APP_CLIENT_ID`, `RELEASE_APP_PRIVATE_KEY` | organisation or repository secrets, optional | the app that opens the pull request for the next version |

They are read only by the publish job after the approval. Test keys are generated at test time and never committed.

CI (`ci.yml`) uses no secret of this project, only the token GitHub issues for each run. The plug-in itself needs no secret at runtime. Publishing to the public catalogue (PROJ-15) will need access of its own; its spec names the secret, and it is added here with that feature.

## 7. Feature flags

Not applicable: a plug-in has no runtime flags. A check that is not finished is not listed in the manifest.

## 8. Additional requirements

| Requirement | Decision |
|---|---|
| No network, no processes | forbidden-apis on the main classes (`src/build/forbidden-apis.txt`). It sees only calls in our own code, so the XML parser and SQLite are restricted by their settings (row "Untrusted data and descriptions") |
| External references in data, descriptions and artifacts: `xsi:schemaLocation`, `xlink:href`, addresses of code lists, registers and reference systems | never opened, only compared as identifiers. What a check needs from a register comes as a pinned artifact that the OFE hands over |
| Untrusted data and descriptions | fixed limits, hardened XML parsing, SQLite read-only without extensions and `ATTACH`; no external loading; taken over from the OFE and `off-checks-inspire-tn`, listed in the README with PROJ-5 |
| Large datasets | no target for 0.1 and 0.2 beyond the OFE's default limits for the example data. A dataset of 1 million objects follows as a feature of its own |
| Data protection (GDPR) | nothing is stored outside the job; evidence, messages and test output hold no values from the data, except codes: evidence shows a code that is not explained, with at most 50 characters (PROJ-8), and an error in a dataset description may show a code written there (PROJ-4). Whoever runs the OFE is responsible for the data they assess |
| OFE version | 0.4.0 is the version we build against and the minimum; the pack descriptor names it (`minimumOfeVersion`, PROJ-10). `off-core` and sqlite-jdbc move with it (`docs/stack.md`) |
| Java versions | minimum 21, CI tests on 21 and 25 |
| Check pack beside others | the release follows the rules of `off-deploy` for check packs and contains no check of `off-checks-inspire-tn`, because the runner refuses to start with duplicates (PROJ-10) |
| Release approval and sign-off | every release waits for the approval on the environment `release`; with it the maintainer approves the content of every profile |
| Published documents never change | definitions, profiles and lists of crossings are pinned by digest; a catalogue refuses other content under the same id and version |
| Maven Central | signed JAR, sources, Javadoc, SBOM and POM, as Central requires |
| Supply chain | reproducible JARs, build provenance attestations, `SHA256SUMS`; `off-deploy` accepts a release only if a workflow of this repository itself attests `SHA256SUMS`; an attestation by a reusable workflow of another repository does not count (PROJ-10). Dependabot for Maven and Actions (PROJ-2); review by the owner for pipelines, build and artifacts (`CODEOWNERS`) |
| Licence | Apache 2.0, as in `LICENSE`. The POM names it, and the build puts `LICENSE` into the plug-in JAR as `META-INF/LICENSE` (both set up in `pom.xml`) |
| Third-party terms | every code list or file taken from elsewhere is named in `NOTICE` with source, terms and date. The INSPIRE code list for road classes and the INSPIRE specification for transport networks are under CC BY 4.0, with attribution in `NOTICE` (PROJ-23) |
| Availability, retention, data location | none: nothing is operated. Example data is available as long as GitHub serves the releases |

## 9. Deviations from the convention

| What | Instead of the convention | Reason | Date |
|---|---|---|---|
| CI workflow | `.github/workflows/ci.yml` calls `checks.yml` of factory-pipelines instead of `delivery.yml`; there is no `.factory/delivery.json` and no check `delivery-config` | there is no image and nothing to deploy; factory-pipelines offers `checks.yml` for libraries | 2027-01-01 |
| Start of CI | active for pull requests from `/init` on, not only from PROJ-2 | the reason for the manual start, a missing image and test environment, does not apply; the skeleton already passes every check | 2027-01-01 |
| Extra CI job | `Check runner (Docker)` in `ci.yml` is a job of this project, not of factory-pipelines, and decides with `.github/scripts/docs-only` itself whether to skip a change that touches only documentation | it runs the released OFE with `docker compose`, which `checks.yml` does not offer and the factory's job image cannot do; approved for this job only (issue #9) | 2027-01-01 |
| Infisical | GitHub environment secrets | no runtime; used only for releases | 2027-01-01 |

## 10. Runbooks

- **Release:** follows with PROJ-10. Until then there is none.
- **A published profile or definition is wrong:** never change it. Publish a new version, name the error in the changelog and the release notes, and withdraw the old profile in the catalogue if it misleads.
- **Vulnerability in a library of the OFE** (for example sqlite-jdbc): the fix comes with a release of the OFE; raise the pin and the minimum version here.

## 11. One-time steps (human)

- [x] GitHub Actions allowed, including reusable workflows of `thorsten-reitz/factory-pipelines` (PROJ-2)
- [x] Dependabot alerts and security updates switched on (PROJ-2)
- [ ] "ci / Checks (Java 21)" and "ci / Checks (Java 25)" required for `main`, in a repository ruleset of its own (PROJ-2)
- [ ] GitHub environment `release` with approval by the maintainer, tags `v*` only, with the secrets of section 6 (PROJ-10)
- [ ] Private vulnerability reporting switched on (before release 0.1)
- [x] Shared road classes chosen (INSPIRE `FunctionalRoadClassValue`) and the terms of the code list clarified: CC BY 4.0, as in `NOTICE` of `off-checks-inspire-tn` (before PROJ-13)

## 12. Check by the factory

**Date:** 2027-01-01 · **Spec:** PROJ-1 (issue #5) · **Basis:** the operations conventions of the Software Factory, read together with the deviations in section 9.

**Result:** the decisions of `/init` hold. Nothing contradicts "not a service" or a deviation, and no decision had to be asked for. The check closed gaps in this document only. No secret value was found in the repository or its history.

**State of the repository:** only the skeleton: the Maven build with its quality gates, one class with the version of the specification, and one test. There was no check code yet, so the check used the briefing, the PRD, `docs/stack.md` and the specs of PROJ-2 and PROJ-3. What is said here about checks is a decision they have to follow, not something seen in code.

| Checked item | Result |
|---|---|
| State | none (section 3). Added: what exists at runtime, where and for how long, including the difference between check runner and command line |
| External dependencies | none at runtime. Maven Central, GitHub and factory-pipelines are used for build, CI and release only. SQLite is a library of the OFE, not a service. Added: addresses in data and descriptions are never opened (section 8) |
| Requirements | every operational requirement of briefing and PRD is in section 8. Added: external references, OFE version, Java versions, check pack beside others, release approval and sign-off, licence |
| Operating mode | "not a service" fits all documents. The example data (PROJ-9) is served by GitHub. The public page (PROJ-17) and the public catalogue (PROJ-15) are planned; their specs decide where they run, and a server operated from here would need a new decision |
| Deviations | the three in section 9 match `ci.yml` (`checks.yml` of factory-pipelines v0.5.0), the missing `.factory/delivery.json` and the secrets in section 6. What does not apply to a plug-in is marked in its section |
| Secrets | names only (section 6). Added: CI needs none, and PROJ-15 will add one |
| `docs/stack.md` and `.factory/setup.json` | agree on the install step, the checks `format`, `verify` and `workflows`, and no preview; no change |

**For later features:**
- **PROJ-3:** a comment in `pom.xml` says that PROJ-5 adds sqlite-jdbc as a dependency. By its spec (AC-1) it is PROJ-3. To be corrected there, because this check changes no build files.
- **PROJ-10:** the release component lives in factory-pipelines, so its attestations do not satisfy `off-deploy`. `SHA256SUMS` needs an attestation in a job of this repository, as in `off-checks-inspire-tn`.
