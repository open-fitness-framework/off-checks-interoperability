# Design: PROJ-10 Release as a Check Pack on GitHub and Maven Central

**Spec:** [spec.md](spec.md)

**Architecture impact:** Key flows: new flow "a release, from tag to published files"; Data and state: record of documents that never change again, `src/build/recorded-documents.json`; Interfaces: check pack is provided (was planned), release component and pack format are consumed; Cross-cutting: tests of the release scripts, the tests of PROJ-9 also run with the files of a release; Deployment: how releases are made; records: new `docs/decisions/PROJ-10-recorded-documents-never-change.md`. No building block of the plug-in changes.

## A) Components
```
.github/workflows/release.yml      tag, manual run or pull request
+-- build                          component, stage 1: tests on Java 21 and 25, two builds compared, files
+-- gate                           tests of PROJ-9 with the staged JAR and the unpacked archive
+-- notes                          writes our section of the release notes, before the approval
+-- publish                        component, stage 2: waits for the approval; Central, GitHub Release
+-- finish                         attests SHA256SUMS, puts our section into the release notes
.factory/release.json              configuration of the component
scripts/release/
+-- prepare                        one command that prepares a version on a branch
+-- pack.py                        archive, descriptor, notes section, record
+-- off-deploy-pack-1.schema.json  copy of the schema of off-deploy 0.1.0
+-- tests/
.github/scripts/release-config     check "release-config"
pom.xml                            profile "release": sources, Javadoc, SBOM
src/build/recorded-documents.json  what is frozen
CHANGELOG.md                       changes and table "Supported OFE versions"
README.md, docs/operations.md      installing, addresses, runbook
```

## B) Data Model
- **Record of frozen documents:** one entry each for a definition, profile, core model or the schema of the dataset description, with id, version, digest and the release that recorded it. It is a file in the repository, empty until the first preparation.
- **Files of a release:** on GitHub and Maven Central, never replaced.

## C) Technical Decisions
- **The component does the publishing** (AC-1, AC-9 to AC-11, AC-13): versions, tests, signing, upload and the GitHub Release come from factory-pipelines v0.5.0. This repository adds only what is special about a check pack.
- **The gate runs the very files of the release** (AC-9): the tests get the path of the staged JAR and of the unpacked archive. Nothing is built again for it.
- **The notes section is written before the approval** (AC-7, AC-13): a mistake in it shows while nothing is published yet. That job can only read; adding the text afterwards is a small job of its own with the rights for it (AC-14).
- **`SHA256SUMS` is attested here** (AC-5): `off-deploy` accepts only an attestation by a workflow of this repository. Before that, the job compares the list with the files that were built and tested.
- **The index `artifacts.json` decides which profiles are in the pack** (AC-3, AC-4): only published profiles are in it, so no second list has to be kept.
- **The archive leaves out the examples and takes everything else in `artifacts/` that the spec names** (AC-3): a test fails if a new folder appears there that nobody has decided about.
- **The lowest OFE version comes from `pom.xml`** (AC-4): we build against the minimum (`docs/stack.md`). The preparation writes the same version into the table of `CHANGELOG.md`.
- **The descriptor is checked against the schema of `off-deploy` when it is written** (AC-4), so an invalid one stops the build stage.
- **Frozen documents are found by id, not by file name** (AC-12): a renamed file cannot slip through.
- **The README has real versions and addresses**, which the preparation sets (AC-6, AC-8, AC-15): people can copy them as they are. Until the first release it says that they work from then on.

## D) Dependencies
- No new libraries
- Build plug-ins, only for a release: `maven-source-plugin`, `cyclonedx-maven-plugin`, fixed versions of `maven-install-plugin` and `maven-deploy-plugin` (AC-1)
- GitHub Actions, pinned by commit: download and upload of workflow files, attestation (AC-5, AC-9, AC-13)

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none beyond those already in `docs/operations.md`: `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_TOKEN`, `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE`, optional `RELEASE_APP_CLIENT_ID`, `RELEASE_APP_PRIVATE_KEY`
- **Feature flag:** none
- **Changed limits:** none; new: 10 MB for all files of a release

## G) Cost drivers
- **AC-9 to AC-14:** gate, rehearsal, dry run · listed in the spec
- **AC-12:** record and comparison for four kinds of documents · listed in the spec (within AC-9 to AC-14)
- **AC-2 to AC-4:** archive and descriptor of our own · **not listed**, cheaper variant: put the whole folder `artifacts/` into the archive, examples included

## H) Consequences
The spec expects a few releases; assumed besides: some pull requests a week that change the release setup.
- **Memory:** unchanged. Operators with two packs need 3416 MiB for the check runner
- **Response time:** a dry run takes as long as the checks of a pull request and the gate together
- **Storage growth:** below 10 MB per release; measured in [qa-report.md](qa-report.md)
- **Running cost:** none, GitHub Actions and Maven Central are free for public projects

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** strict JSON and digests in the test of frozen documents (AC-12)
- **Candidate to move:** none. The release scripts are close to those of `off-checks-inspire-tn`; a shared place for check packs would be factory-pipelines, not off-core

## Decision Log
- **Decision:** the component is called in its two stages | **Simpler alternative:** its single call for the whole release | **Why not enough:** the gate of AC-9 has to run between build and approval (2027-01-02)
- **Decision:** the gate uses the staged JAR directly | **Simpler alternative:** build again and compare digests, as the model does | **Why not enough:** it is more steps, and AC-9 asks for the staged JAR (2027-01-02)
- **Decision:** two jobs for the notes, one that reads and one that writes | **Simpler alternative:** one job after publishing, as in the model | **Why not enough:** in a dry run it would have the right to change releases (AC-14), and mistakes would show only after the approval (2027-01-02)
- **Decision:** a recorded document never changes, and only the preparation records | **Simpler alternative:** rely on the digests pinned in the tests | **Why not enough:** they are changed together with a document, and nothing says what is released (AC-12) (2027-01-02) → record docs/decisions/PROJ-10-recorded-documents-never-change.md
- **Decision:** a small schema check of our own in the release script | **Simpler alternative:** a Python package for JSON Schema | **Why not enough:** the scripts run without installing anything, in the build stage of the component too (AC-4) (2027-01-02)

## Implementation
Built as designed. In addition:
- `.github/CODEOWNERS` covers `scripts/release/` and `src/build/`, so that changes to the scripts and the record need the maintainer's review.
- `release-config` also compares the versions of both calls and of `$schema` with the one `ci.yml` uses.
- `README.md` and `CHANGELOG.md` count as code in CI (`docs.except`), because tests and the release read them.
- The README lists the example addresses already, at `v0.1.0`. They deliver files once that tag exists.
