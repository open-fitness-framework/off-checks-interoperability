# PROJ-10: Release as a Check Pack on GitHub and Maven Central

**Status:** Planned
**Type:** Platform
**Created:** 2027-01-01

One tag and one approval publish a version: a check pack that `off-deploy` installs, a GitHub Release with everything a profile author needs, and the plug-in on Maven Central. Built like the release of `off-checks-inspire-tn` (its PROJ-12), which has worked four times.

## Dependencies
- PROJ-9 (Example countries and profile): profile, pinned artifacts, tests from data to decision
- The release component `java-release` of factory-pipelines v0.5.0, used as it is
- `off-checks-inspire-tn` v0.1.1 (commit `d857890f5424`): `release.yml`, `.factory/release.json`, `scripts/release/**` as the model; what is taken over is named in `NOTICE`
- `off-deploy` 0.1.0: check pack format 1 (`docs/check-packs.md` there)

## Prerequisites (human)
- [x] GitHub environment `release` with the maintainer as required reviewer, restricted to tags `v*`, with the secrets `MAVEN_CENTRAL_USERNAME`, `MAVEN_CENTRAL_TOKEN`, `GPG_PRIVATE_KEY` (the OFF release signing subkey only) and `GPG_PASSPHRASE`, as in `off-checks-inspire-tn`
- [x] Tag ruleset "Release tags": target `refs/tags/v*`, "Restrict updates" and "Restrict deletions", no bypass
- [x] Settings → Actions → General → "Allow GitHub Actions to create and approve pull requests" (checked on 2027-01-01)

Optional and not needed for the handover: the organisation's GitHub App for releases. Without it, the checks of the next-snapshot pull request start only after closing and reopening it.

## User Stories
- As an operator, I want to install the checks with one command beside the pack for INSPIRE roads, so that I can offer both.
- As a profile author, I want every definition, profile and core model with its digest, so that I can refer to them.
- As a data provider, I want the example data at fixed public addresses, so that I can order a check on it without uploading anything.
- As the maintainer, I want a release to be one tag and one approval after automatic checks, and a rehearsal before the first one, so that nothing goes out by mistake.
- As a user of reports, I want a released definition, profile or core model never to change, so that old reports keep their meaning.

## Out of Scope
- A container image, and publishing to the public catalogue (PROJ-15)
- A test of the installation with `off-deploy` in CI; it is done by hand (AC-17)
- A performance run as a gate; the limits are tested in every build (PROJ-5, PROJ-6, PROJ-9)
- Changes to the release component
- Creating the environment, its secrets and the ruleset, and setting any tag (human)

## Acceptance Criteria

**What is published**
- [ ] AC-1: Given a release `X.Y.Z`, then Maven Central gets `org.open-fitness-framework:off-checks-interoperability:X.Y.Z` with JAR, sources, Javadoc, CycloneDX SBOM and POM, each signed, and the POM has everything Central asks for and no `-SNAPSHOT`.
- [ ] AC-2: Given the GitHub Release `vX.Y.Z`, then it has these files and no others: the plug-in JAR (the same bytes as on Maven Central), `off-checks-interoperability-artifacts-X.Y.Z.tar.gz`, every definition document of the plug-in as a file of its own (seven in 0.1.0), the SBOM (JSON), `off-deploy-pack.json`, and `SHA256SUMS` with all of them.
- [ ] AC-3: Given the artifacts archive, then it has one top-level directory with `artifacts.json`, everything it names (profile, core models, exports of the code lists), the descriptions for INSPIRE data, the JSON Schema of the dataset description, `NOTICE` and `LICENSE`, with the bytes of the repository at the tag. The example data and its sources are not in it.
- [ ] AC-4: Given `off-deploy-pack.json`, then it is valid against the schema of `off-deploy` 0.1.0 and names this repository, the version, the lowest supported OFE version (0.4.0), the JAR, the archive, all definition documents and the profile by its path in the archive.
- [ ] AC-5: Given `SHA256SUMS`, then a workflow of this repository has attested it for the tag, as `off-deploy` asks; the other files have an attestation too. The README shows how to verify both.
- [ ] AC-6: Given the README, then it lists for each dataset of PROJ-9 the public addresses of its files at the tag, in the form `https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/vX.Y.Z/artifacts/examples/roads/…`, and a build fails if such a file does not exist at this path. After a release, each address delivers the bytes of the tag. _(second sentence: after the release)_

**Release notes**
- [ ] AC-7: Given the notes, then after the changes, Maven coordinates and verification commands of the component they have one section of this repository: supported OFE versions; definitions, profiles and core models with id, version and digest; the addresses of the examples; and these two statements: "The profiles in this release were approved by the maintainer. They are proposals of this project, not official INSPIRE requirements, and FIT is no statement of legal compliance." and "The Directive they refer to is not adopted yet." Written again, the section is replaced and never doubled.

**How a release runs**
- [ ] AC-8: Given `scripts/release/prepare X.Y.Z` on a branch, then it sets version, date, `CHANGELOG.md` and the README's version lines, and records what is frozen (AC-12). `CHANGELOG.md` has a table "Supported OFE versions". The change goes through a normal pull request.
- [ ] AC-9: Given a tag on `main`, then `vX.Y.Z` is a release and `vX.Y.Z-rc.N` a rehearsal; any other tag, or a commit not on `main`, fails in the first job. Before the approval these run: the component's build stage with all tests on Java 21 and 25 and the comparison of two builds, and as a gate of this repository the tests of PROJ-9 on the command line and in the check runner, with the staged JAR and the unpacked archive.
- [ ] AC-10: Given the gates have passed, then publishing waits for the approval in the environment `release`. Without it nothing is signed with the release key, uploaded or attached. What is published are the files of the build stage, not a second build.
- [ ] AC-11: Given a rehearsal, then everything of a release happens, except that Maven Central only checks the files and publishes nothing, the GitHub Release is a pre-release marked as a rehearsal, and the next-snapshot change is only shown. Its files can be installed with `off-deploy pack install`, so the descriptor has the version `X.Y.Z-rc.N`.
- [ ] AC-12: Given a definition, profile, core model or the schema of the dataset description that a preparation has recorded, when its bytes change under the same id and version, then the build fails and says that a new version is needed. What has not been recorded yet may change.
- [ ] AC-13: Given "Run workflow", or a pull request that changes the release setup, then a dry run builds and checks every file with a key made for the run, reads no secret of `release`, publishes nothing and keeps the files and the notes section as workflow artifacts.
- [ ] AC-14: Given `release.yml`, then it calls the two stages of the component at the version of factory-pipelines that `ci.yml` uses (v0.5.0), passes the secrets by name and only to the publish stage, pins every other action by commit, and gives each job only the rights it needs. `.factory/setup.json` has the check `release-config` for `.factory/release.json`.

**Documents**
- [ ] AC-15: Given `README.md`, then installing starts with `off-deploy pack install off-checks-interoperability@X.Y.Z`, followed by the way without `off-deploy`. It says that two packs need `RUNNER_MEMORY` of at least 3416 MiB.
- [ ] AC-16: Given `docs/operations.md`, then its runbook describes: preparation, rehearsal, trying the rehearsal version, tag, approval as sign-off of the profiles, what to do when something fails after the approval ("Re-run failed jobs", never a new or moved tag), and a wrong release. `docs/stack.md` and `docs/architecture.md` describe the release as built.
- [ ] AC-17: Given the runbook, then it has the steps to try a rehearsal version on a stack of `off-deploy` that already has `off-checks-inspire-tn`: install, `pack list`, order Auria 1 and Borea 1 with the addresses at the tag, compare the results with PROJ-9, remove. _(the steps are carried out by the maintainer after the merge, before the first release)_

## Edge Cases
- EC-1: A secret is wrong → the component's first step after the approval names every problem, and nothing is published; correct it and run the failed jobs again.
- EC-2: Maven Central has the version, but the GitHub Release failed → running the failed jobs again skips Central and creates the release.
- EC-3: The version already exists → the first job fails, nothing is overwritten.
- EC-4: The rehearsal shows that a definition or profile is wrong → as long as version `X.Y.Z` has not been released, a pull request may take its recording back and change it under the same version. The runbook says that a stack on which the rehearsal version was tried then needs a new catalogue, because that one never accepts other bytes for the same version.
- EC-5: No ruleset for tags → a warning in the first job, the run goes on.
- EC-6: A tag `v0.1.0-rc.2` after a failed rehearsal → a rehearsal of its own; the first pre-release stays.

## Load and limits
- **Expected load:** not relevant, a few releases.
- **Limits:** the archive and all files of a release stay below 10 MB together; the build stage fails above that.

## Technical Constraints
- The shared release component is used instead of a workflow of our own, as in all Java projects of OFF.
- No secret, key or signed file is committed; the dry run makes its own key.

## Open Questions
- [ ] _none_

## Product Decisions
- **Built like the INSPIRE pack** (2027-01-01): the same flow, files and names, because operators and the maintainer know them.
- **A rehearsal before the first release** (2027-01-01): `v0.1.0-rc.1` on 7 January, the release on 8 January.
  - Rejected: release directly, because a wrong secret would show only on the day of the release.
- **The installation is tried by hand** (2027-01-01), with the rehearsal version on the demo stack or any other `off-deploy` 0.1.0.
  - Rejected: a CI job with the whole stack, because it is much more to build and could delay release 0.1.
- **The approval is the sign-off of the profiles, and the notes say "the maintainer"** (2027-01-01).
  - Rejected: the name of the person, because it links a proposal to one person and company in every release; no statement, because readers should know who is responsible.
- **Profiles and core models are frozen like definitions** (2027-01-01): a report refers to them by digest as well.
- **The example data stays outside the archive** (2027-01-01): a stack does not need it, and the addresses at the tag never change.

## Accepted cost drivers
- AC-9 to AC-14, gates, rehearsal and dry run (notable): kept, because a version on Maven Central can never be taken back, and most of it is taken over (2027-01-01).
