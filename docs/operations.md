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

**Memory for operators:** each check pack needs its own share in the check runner; `off-deploy` documents the formula and warns when it is too little.

## 3. State, backup and restore

None. The plug-in has no database, volume or cache across calls. At runtime it reads the snapshot and pinned artifacts and writes evidence into the job's output directory, which belongs to the OFE. SQLite opens the data read-only and immutable, so it writes no journal next to it. The native library of SQLite is unpacked by the OFE's own library into the temporary directory of the check worker.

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

## 7. Feature flags

Not applicable: a plug-in has no runtime flags. A check that is not finished is not listed in the manifest.

## 8. Additional requirements

| Requirement | Decision |
|---|---|
| No network, no processes | forbidden-apis on the main classes; external references in the data or the description are never opened |
| Untrusted data and descriptions | fixed limits, hardened XML parsing, SQLite read-only without extensions and `ATTACH`; taken over from the OFE and `off-checks-inspire-tn`, listed in the README with PROJ-5 |
| Large datasets | no target for 0.1 and 0.2 beyond the OFE's default limits for the example data. A dataset of 1 million objects follows as a feature of its own |
| Data protection (GDPR) | nothing is stored outside the job; evidence holds no values from the data |
| Published documents never change | definitions, profiles and lists of crossings are pinned by digest; a catalogue refuses other content under the same id and version |
| Maven Central | signed JAR, sources, Javadoc, SBOM and POM, as Central requires |
| Supply chain | reproducible JARs, build provenance attestations, `SHA256SUMS`; `off-deploy` checks that the release was built by a workflow of this repository |
| Third-party terms | every code list or file taken from elsewhere is named in `NOTICE` with source, terms and date |
| Availability, retention, data location | none: nothing is operated |

## 9. Deviations from the convention

| What | Instead of the convention | Reason | Date |
|---|---|---|---|
| CI workflow | `.github/workflows/ci.yml` calls `checks.yml` of factory-pipelines instead of `delivery.yml`; there is no `.factory/delivery.json` and no check `delivery-config` | there is no image and nothing to deploy; factory-pipelines offers `checks.yml` for libraries | 2027-01-01 |
| Start of CI | active for pull requests from `/init` on, not only from PROJ-2 | the reason for the manual start, a missing image and test environment, does not apply; the skeleton already passes every check | 2027-01-01 |
| Infisical | GitHub environment secrets | no runtime; used only for releases | 2027-01-01 |

## 10. Runbooks

- **Release:** follows with PROJ-10. Until then there is none.
- **A published profile or definition is wrong:** never change it. Publish a new version, name the error in the changelog and the release notes, and withdraw the old profile in the catalogue if it misleads.
- **Vulnerability in a library of the OFE** (for example sqlite-jdbc): the fix comes with a release of the OFE; raise the pin and the minimum version here.

## 11. One-time steps (human)

- [ ] GitHub Actions allowed, including reusable workflows of `thorsten-reitz/factory-pipelines` (PROJ-2)
- [ ] Dependabot alerts and security updates switched on (PROJ-2)
- [ ] "ci / Checks (Java 21)" and "ci / Checks (Java 25)" required for `main`, in a repository ruleset of its own (PROJ-2)
- [ ] GitHub environment `release` with approval by the maintainer, tags `v*` only, with the secrets of section 6 (PROJ-10)
- [ ] Private vulnerability reporting switched on (before release 0.1)
