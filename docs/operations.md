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

The example data is served from the tagged repository, over public HTTPS (`raw.githubusercontent.com`); it is not among the files of a release. This repository operates no server for it.

## 2. Orchestration tier

Not applicable: nothing is deployed. No environment runs on the factory server, so no capacity calculation is needed.

**Memory for operators:** each check pack needs its own share in the check runner. With `off-deploy` 0.1.0 the runner needs 662 MiB + (1 + number of packs with checks) × 918 MiB; its default fits one pack. This pack beside `off-checks-inspire-tn` therefore needs a `RUNNER_MEMORY` of at least 3416 MiB. `off-deploy` warns with `RUNNER_MEMORY_LOW` and names the value to set.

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

They are read only by the publish job after the approval; `release.yml` passes them by name to that stage and to no other job. Test keys are generated at test time and never committed.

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
| Published documents never change | the preparation of a release records definitions, profiles, core models, lists of crossings and the schemas of the formats; the build fails if one of them changes under the same version (PROJ-10). A catalogue refuses other content under the same id and version |
| Maven Central | signed JAR, sources, Javadoc, SBOM and POM, as Central requires |
| Supply chain | reproducible JARs, build provenance attestations, `SHA256SUMS`; `off-deploy` accepts a release only if a workflow of this repository itself attests `SHA256SUMS`; an attestation by a reusable workflow of another repository does not count (PROJ-10). Dependabot for Maven and Actions (PROJ-2); review by the owner for pipelines, build and artifacts (`CODEOWNERS`) |
| Licence | Apache 2.0, as in `LICENSE`. The POM names it, and the build puts `LICENSE` into the plug-in JAR as `META-INF/LICENSE` (both set up in `pom.xml`) |
| Third-party terms | every code list or file taken from elsewhere is named in `NOTICE` with source, terms and date. The INSPIRE code list for road classes and the INSPIRE specification for transport networks are under CC BY 4.0, with attribution in `NOTICE` (PROJ-23) |
| Availability, retention, data location | none: nothing is operated. Example data is available as long as GitHub serves the repository |

## 9. Deviations from the convention

| What | Instead of the convention | Reason | Date |
|---|---|---|---|
| CI workflow | `.github/workflows/ci.yml` calls `checks.yml` of factory-pipelines instead of `delivery.yml`; there is no `.factory/delivery.json` and no check `delivery-config` | there is no image and nothing to deploy; factory-pipelines offers `checks.yml` for libraries | 2027-01-01 |
| Start of CI | active for pull requests from `/init` on, not only from PROJ-2 | the reason for the manual start, a missing image and test environment, does not apply; the skeleton already passes every check | 2027-01-01 |
| Extra CI job | `Check runner (Docker)` in `ci.yml` is a job of this project, not of factory-pipelines, and decides with `.github/scripts/docs-only` itself whether to skip a change that touches only documentation | it runs the released OFE with `docker compose`, which `checks.yml` does not offer and the factory's job image cannot do; approved for this job only (issue #9) | 2027-01-01 |
| Infisical | GitHub environment secrets | no runtime; used only for releases | 2027-01-01 |
| Release workflow | `release.yml` calls the two stages of `java-release` instead of its single call, with jobs of this project for the gate, the notes section and the attestation of `SHA256SUMS` | the gate has to run before the approval, and `off-deploy` accepts only an attestation by a workflow of this repository (PROJ-10) | 2027-01-02 |

## 10. Runbooks

- **Release:** see "Release" below.
- **Wrong release:** a version on Maven Central can never be taken back, and tags are never moved or deleted. Prepare and publish the next patch version. Say at the top of the wrong version's release notes on GitHub what is wrong and which version replaces it, and note it in `CHANGELOG.md`. Definitions, profiles, core models, lists of crossings and schemas of a release stay as they are; a correction gets a new version of its own.
- **A published profile or definition is wrong:** never change it. Publish a new version, name the error in the changelog and the release notes, and withdraw the old profile in the catalogue if it misleads.
- **Vulnerability in a library of the OFE** (for example sqlite-jdbc): the fix comes with a release of the OFE; raise the pin and the minimum version here.

### Release

The component and its rules: [`java-release/README.md` of factory-pipelines v0.5.0](https://github.com/thorsten-reitz/factory-pipelines/blob/v0.5.0/java-release/README.md) (in German). The workflow is `.github/workflows/release.yml`, the configuration `.factory/release.json`.

**What is published:** on Maven Central the JAR, sources, Javadoc, SBOM and POM, each signed; on GitHub the same JAR, the artifacts archive, every definition, the SBOM, `off-deploy-pack.json` and `SHA256SUMS`, below 10 MB together.

**1. Prepare.** On a branch:

```sh
scripts/release/prepare 0.1.0 --date 2027-01-08
```

It sets version, date, `CHANGELOG.md` and the versions in `README.md`, in the README of the examples and in the orders for both countries, and records definitions, profiles, core models, lists of crossings and schemas in `src/build/recorded-documents.json`. From then on the build fails if one of them changes under the same version. Commit as `chore(PROJ-10): prepare the release 0.1.0`, open a pull request, and have it merged when its checks and its dry run are green. The READMEs and the orders then name the version a little before it exists, so go on soon.

**2. Rehearse,** before the first release and after every larger change of the release setup. On the merged commit of `main`:

```sh
git tag v0.1.0-rc.1 <commit> && git push origin v0.1.0-rc.1
```

Approve it as in step 5. Everything of a release happens, but Maven Central only checks the files, the GitHub Release is a pre-release, and the change to the next snapshot version is only shown. A failed rehearsal is corrected on `main` and gets the next number, `v0.1.0-rc.2`. Earlier pre-releases stay.

**3. Try the rehearsal version** (below).

**4. Tag the release** on a commit of `main`, with the version that was prepared:

```sh
git tag v0.1.0 <commit> && git push origin v0.1.0
```

Any other form of tag, and a commit that is not on `main`, fails in the first job. So does a version that already exists; nothing is overwritten.

**5. Approve.** When all gates are green, open the run under Actions → "Review deployments" → `release`. **The approval is also the sign-off of the profiles:** the release notes say that the maintainer approved them. Read the section of the release notes in the summary of the run first. Without the approval nothing is signed with the release key, uploaded or attached.

**6. Merge the pull request for the next snapshot version.** Without the GitHub App of section 6, close and reopen it once, so that its checks start.

**When something fails**
- **Before the approval:** nothing is published. Correct it on `main`. After a rehearsal tag, use the next `-rc` number; after a release tag, the next patch version.
- **After the approval:** correct the cause, for example a secret; the first step names every problem. Then "Re-run failed jobs" in the same run, within 7 days, and approve again. What is already published is recognised and left alone: if Maven Central has the version and the GitHub Release is missing, only the release is made. **Never "Re-run all jobs", never a new or moved tag.** Until the job "Attest SHA256SUMS, complete the release notes" is green, `off-deploy` refuses the pack.
- **After 7 days:** the files of the run are gone. Publish the next patch version.
- **Warning about the tag rules in the first job:** the ruleset "Release tags" is missing or has a bypass. The run goes on; set it up again (section 11).

**The rehearsal shows that a definition, profile, core model or the schema is wrong.** As long as version `X.Y.Z` is not released, a pull request may remove its entries with `"recordedBy": "X.Y.Z"` from `src/build/recorded-documents.json`, change the document under the same version, and run `scripts/generate-road-examples` and `scripts/release/prepare X.Y.Z` again. The date in `CHANGELOG.md` then stays; correct it by hand if the release comes later. Never remove entries of a released version. A stack on which the rehearsal version was tried then needs a new catalogue, because its catalogue never accepts other bytes for the same version: set up a new stack.

**Dry run:** "Run workflow", and every pull request that changes the release setup. It builds and checks all files with a key made for the run, reads no secret of `release` and publishes nothing. Files and notes section are kept for 14 days as artifacts of the run.

**A new version of factory-pipelines** changes `ci.yml`, both calls in `release.yml` and `$schema` in `.factory/release.json` together; the check `release-config` compares them. Rehearse afterwards.

### Try a rehearsal version

On a stack of `off-deploy` 0.1.0 that already has `off-checks-inspire-tn`, for example the one of its [quick start](https://github.com/open-fitness-framework/off-deploy/blob/v0.1.0/README.md#quick-start), with `jq` on the host. All commands run in the folder of the stack, in one shell. Jobs that are running end when a pack is installed.

**1. Install.** Set `RUNNER_MEMORY=3416M` or more in `.env`, then:

```sh
tag=v0.1.0-rc.1
off-deploy up
off-deploy pack install "off-checks-interoperability@${tag#v}"
off-deploy pack list
```

Expected: no warning `RUNNER_MEMORY_LOW`, and both packs in the list.

**2. Write the orders** for Auria 1 and Borea 1, with the addresses at the tag:

```sh
umask 077
mkdir -p ../quick-start
raw=https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/$tag/artifacts
profile=$(curl -fsSL "$raw/artifacts.json" | jq '.artifacts[] | select(.id | contains("/profiles/inspire-seamless-use-roads-proposal/")) | {id, digest}')
for data in auria/1/auria-roads.gml borea/1/borea-roads.gpkg; do
  name=${data%%/*}
  jq -n --argjson profile "$profile" --arg id "https://example.org/rehearsal/$name" \
    --arg base "$raw/examples/roads/${data%/*}/" --arg data "${data##*/}" \
    '{format: "https://open-fitness-framework.org/ofe/order/v1", profile: $profile,
      snapshot: {assetId: $id, representationId: "\($id)/file", snapshotId: "\($id)/file/1",
        location: {files: [($data, "dataset-description.json", "models/road-link.json", "models/road-node.json")
          | {path: ., url: ($base + .)}]}}}' > "../quick-start/job-$name.json"
done
```

**3. Order.** Get a token as in [steps 5 and 6 of the quick start](https://github.com/open-fitness-framework/off-deploy/blob/v0.1.0/README.md#5-get-the-requests), which write `curl.conf` and `ofe.token`. Then:

```sh
ofe() { curl -K ../quick-start/curl.conf -H @../quick-start/ofe.token "$@"; }
for name in auria borea; do
  job=../quick-start/$name.job
  ofe -H 'Content-Type: application/json' -d "@../quick-start/job-$name.json" -o "$job" https://ofe.localhost/v1/jobs
  url=$(sed -n 's/.*"self":"\([^"]*\)".*/\1/p' "$job")
  for try in $(seq 60); do
    ofe -o "$job" "$url"
    grep -Eq '"status":"(published|failed|cancelled)"' "$job" && break
    sleep 2
  done
  grep -Eo '"status":"[a-z]*"' "$job"
  ofe -o "../quick-start/$name.jws" "$url/report"
done
```

Expected: `"status":"published"` for both. Otherwise `../quick-start/<name>.job` has the engine's message.

**4. Compare** with the results of PROJ-9:

```sh
for name in auria borea; do
  echo "$name"
  cut -d. -f2 "../quick-start/$name.jws" | tr '_-' '/+' | base64 -di 2>/dev/null |
    jq -r '.credentialSubject.offReport.assertions[] | "\(.value.value)  \(.definition.id)"'
done
```

Expected: six times `1` for Auria. For Borea `0.8` for `code-documentation` and `1` for the five others. With the profile that is FIT for Auria and NOT_FIT for Borea.

**5. Order both countries together,** from release 0.2 on, as an upgrade of a stack that has 0.1.0. First do steps 1 to 4 with `tag=v0.1.0`, if the stack does not have that release yet, and keep the reports. Then set the tag of the rehearsal and install it over the old version:

```sh
tag=v0.2.0-rc.1
off-deploy pack install "off-checks-interoperability@${tag#v}"
off-deploy pack list
```

Expected: the list has `off-checks-interoperability` once, with the new version.

Order all four combinations with the ready-made orders. They carry the tag of the release that is being prepared, which does not exist yet, so `sed` puts the tag of the rehearsal in its place. The tokens are valid for 15 minutes; repeat step 6 of the quick start first, which also writes `ova.token`.

```sh
raw=https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/$tag/artifacts
ofe() { curl -K ../quick-start/curl.conf -H @../quick-start/ofe.token "$@"; }
decide() {
  cut -d. -f2 "../quick-start/$1.jws" | tr '_-' '/+' | base64 -di 2>/dev/null |
    jq --arg purpose "https://open-fitness-framework.org/purposes/$2" \
      '{subject: .credentialSubject.offReport.subject, purpose: $purpose, trust: "open"}' |
    curl -K ../quick-start/curl.conf -H @../quick-start/ova.token -H 'Content-Type: application/json' \
      -d @- https://ova.localhost/v1/evaluations:build | grep -Eo '"result":"[A-Z_]+"' | head -n 1
}
for name in auria-1-borea-1 auria-2-borea-1 auria-1-borea-2 auria-2-borea-2; do
  job=../quick-start/$name.job
  curl -fsSL "$raw/examples/roads/orders/$name.json" |
    sed "s#/off-checks-interoperability/v[^/]*/#/off-checks-interoperability/$tag/#" > "../quick-start/job-$name.json"
  ofe -H 'Content-Type: application/json' -d "@../quick-start/job-$name.json" -o "$job" https://ofe.localhost/v1/jobs
  url=$(sed -n 's/.*"self":"\([^"]*\)".*/\1/p' "$job")
  for try in $(seq 60); do
    ofe -o "$job" "$url"
    grep -Eq '"status":"(published|failed|cancelled)"' "$job" && break
    sleep 2
  done
  ofe -o "../quick-start/$name.jws" "$url/report"
  echo "$name"
  cut -d. -f2 "../quick-start/$name.jws" | tr '_-' '/+' | base64 -di 2>/dev/null |
    jq -r '[.credentialSubject.offReport.assertions[].value.value] | join("  ")'
  echo "roads $(decide "$name" cross-border-use-of-roads)"
  echo "map   $(decide "$name" cross-border-overview-map-of-roads)"
done
```

Expected, as in AC-6 of [PROJ-14](../features/PROJ-14-cross-border-profiles/spec.md):

| Order | Values | Roads | Overview map |
|---|---|---|---|
| `auria-1-borea-1` | 1, 1, 0.9, 0.9 | NOT_FIT | FIT |
| `auria-2-borea-1` | 1, 1, 1, 0.9 | NOT_FIT | FIT |
| `auria-1-borea-2` | 1, 1, 0.9, 1 | NOT_FIT | FIT |
| `auria-2-borea-2` | 1, 1, 1, 1 | FIT | FIT |

Last, the reports that 0.1.0 made before the upgrade can still be evaluated:

```sh
for name in auria borea; do
  echo "$name $(decide "$name" seamless-use-of-roads)"
done
```

Expected: FIT for Auria and NOT_FIT for Borea.

**6. Remove** the pack, and check that the other one is still there:

```sh
off-deploy pack remove off-checks-interoperability --yes
off-deploy pack list
```

What was published to the catalogue of the stack stays there.

## 11. One-time steps (human)

- [x] GitHub Actions allowed, including reusable workflows of `thorsten-reitz/factory-pipelines` (PROJ-2)
- [x] Dependabot alerts and security updates switched on (PROJ-2)
- [ ] "ci / Checks (Java 21)" and "ci / Checks (Java 25)" required for `main`, in a repository ruleset of its own (PROJ-2)
- [x] GitHub environment `release` with approval by the maintainer, tags `v*` only, with the secrets of section 6 (PROJ-10)
- [x] Tag ruleset "Release tags" for `refs/tags/v*`: "Restrict updates" and "Restrict deletions", no bypass (PROJ-10)
- [x] GitHub Actions may create pull requests, for the next snapshot version (PROJ-10)
- [ ] Rehearsal `v0.1.0-rc.1`, tried on a stack (section 10), then release 0.1.0 (PROJ-10)
- [ ] Rehearsal `v0.2.0-rc.1`, tried on a stack that has 0.1.0, with both countries together (section 10, step 5 of "Try a rehearsal version"), then release 0.2.0 (PROJ-14)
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
