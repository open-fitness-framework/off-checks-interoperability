# Architecture: off-checks-interoperability

**As of:** `/init` (project setup), 2027-01-01

This document describes the system as it is on the default branch. Until the first features are merged, most entries are planned and marked so. The first run of `/document-architecture` checks it against the code. Decisions that bind later features will be in `decisions/`; decisions of a single feature are in its `design.md`.

## 1. Context

A check plug-in for the OFF Engine (OFE). It measures how well spatial datasets of any data model can be understood and combined. Operators install it as a check pack; data providers, profile authors and coordination bodies read its results.

```mermaid
flowchart LR
  provider["Data provider"] -->|data and description| ofe["OFF Engine"]
  ofe -->|runs| pack["off-checks-interoperability"]
  pack -->|measurements, evidence| ofe
  ofe -->|signed report| catalogue["OFF Catalogue"]
  catalogue --> evaluator["OFF Evaluator"]
  profile["Profiles of this pack"] --> evaluator
```

| Neighbour | Relation | Repo / link |
|---|---|---|
| OFF Engine (OFE) | loads the plug-in and runs its checks | [off-engine](https://github.com/open-fitness-framework/off-engine) |
| off-core | data model, digests, validation | [off-core](https://github.com/open-fitness-framework/off-core) |
| off-deploy | installs the release as a check pack; brings definitions and profiles to catalogue and evaluator | [off-deploy](https://github.com/open-fitness-framework/off-deploy) |
| off-checks-inspire-tn | template; source of the GML reader and the distance computation | [off-checks-inspire-tn](https://github.com/open-fitness-framework/off-checks-inspire-tn) |

## 2. Building blocks

```mermaid
flowchart TD
  identifier["identifier"] --> dataset["dataset"]
  reference["reference"] --> dataset
  completeness["completeness"] --> dataset
  documentation["documentation"] --> dataset
  crossing["crossing"] --> dataset
  dataset --> description["description"]
  identifier --> evidence["evidence"]
  completeness --> evidence
  reference --> evidence
  documentation --> evidence
  crossing --> evidence
  dataset --> evidence
  description --> evidence
```

An arrow means "may depend on". A dependency that is not drawn is not allowed; checks do not depend on each other. Every check may also read `description` directly.

| Building block | Path below `src/main/java/…/checks/interoperability/` | Responsible for | Public part |
|---|---|---|---|
| description | `description/internal/` | finding, reading and checking dataset descriptions and model files, also models that parameters name as pinned files; the view of them; the result of a check when one is invalid | none outside the plug-in |
| dataset | `dataset/internal/` | one view of object types, elements, values, codes and reference systems, whatever the format; which object a reference names, references that lead nowhere and, if a check asks, the objects without a value; if a check asks, the positions of geometries in ETRS89: whether each fits the common system, and the ends of lines, also together with the names of the nodes that a line refers to and with its code; the result of a check when a dataset cannot be read | none outside the plug-in |
| documentation | `documentation/`, `documentation/internal/` | the checks of documentation: which elements count, which are key, when an element or a code is explained | the `Check` classes |
| identifier | `identifier/` | completeness and uniqueness of identifiers, within a dataset and across several | the `Check` classes |
| completeness | `completeness/`, `completeness/internal/` | the check of mandatory values: which models count, what is missing | the `Check` class |
| reference | `reference/` | the checks of reference systems: geometries in the stated one, and geometries that can be brought into a common one | the `Check` classes |
| crossing | `crossing/`, `crossing/internal/` | the checks of crossings, in one common frame (`CrossingCheck`); reading the pinned list; which ends belong to a crossing, and the main network of a dataset; what the class of a link means by the pinned model | the `Check` classes |
| evidence | `evidence/internal/` | the evidence file of a check, with groups, limits, places, codes in use, crossings of a pinned list, the sides of a gap and their shared codes; the share of what is met; the limits in the check configuration; the common frame of checks that give a share (`ShareCheck`) | none outside the plug-in |

**Rules:**
- Only `dataset` opens data files and knows formats. No other block mentions GeoPackage, SQLite or GML ([record](decisions/PROJ-5-data-only-through-one-view.md)).
- Checks take identifiers from the view of `dataset`, which knows the main one and adds the prefix ([record](decisions/PROJ-6-identifiers-with-prefix-from-the-view.md)).
- Only `dataset` reads coordinates and converts them. Checks get positions in ETRS89, distances and the ends of lines from its view, and no coordinate goes into evidence ([record](decisions/PROJ-11-positions-only-from-the-view.md)).
- No block contains a name from a data model (`docs/stack.md`).
- Only `description` reads dataset descriptions and model files ([record](decisions/PROJ-4-descriptions-only-through-the-reader.md)).
- What a model demands comes only from the pinned model that the parameters name, never from the copy next to the data ([record](decisions/PROJ-23-pinned-model-decides.md)).
- Only `evidence` writes evidence, and the only value from the data it accepts is a code of an element of the kind `code`, with at most 50 characters. Id and position of a crossing come from the public list, not from the data, and may be shown ([record](decisions/PROJ-8-evidence-shows-only-codes.md)).
- Checks of crossings share one way to read the list and to find the ends that belong to a crossing ([record](decisions/PROJ-12-one-way-to-find-ends-at-a-crossing.md)).

## 3. Key flows

**One dataset, from data to decision** (tested with Auria and Borea, PROJ-9):

```mermaid
sequenceDiagram
  participant P as Data provider
  participant E as OFF Engine
  participant C as Checks of this plug-in
  participant V as OFF Evaluator
  P->>E: order: profile and dataset (folder, or list of files over HTTPS)
  E->>E: finds profile and core models through artifacts.json, compares digests
  E->>C: one call for each requirement, with the snapshot
  C->>E: value, counts, evidence
  E->>V: signed report
  V->>V: compares every value with the profile
  V-->>P: FIT or NOT_FIT, with the requirements that are missed
```

The checks end at the value. Only the profile has limits, and only the evaluator decides.

**Two datasets together, with two decisions** (PROJ-14): the same way, with the files of both countries in two folders of one dataset version. The profiles for cross-border roads and for an overview map have the same four statements and other limits, so the evaluator decides twice from one report. It finds each profile by its purpose, so every profile has a purpose of its own.

**A release, from tag to published files** (PROJ-10):

```mermaid
sequenceDiagram
  participant M as Maintainer
  participant W as release.yml
  participant C as Release component
  participant P as Maven Central, GitHub Release
  M->>W: tag vX.Y.Z on main
  W->>C: stage 1: all tests, two builds compared, release files
  W->>W: gate: data to decision with the staged JAR and the unpacked archive
  W->>W: section of the release notes
  M->>C: approval, also the sign-off of the profiles
  C->>P: stage 2: signs and publishes the files of stage 1
  W->>P: attests SHA256SUMS, adds the section to the release notes
```

A rehearsal (`vX.Y.Z-rc.N`) goes the same way without publishing on Maven Central. A dry run ends before the approval.

## 4. Data and state

No state. Input and output belong to the job of the OFE.

| What | Where | Owner (writes) | Read by |
|---|---|---|---|
| dataset descriptions and model files | snapshot of the job, read-only | data provider | `description` |
| data files | snapshot of the job, read-only | data provider | `dataset` |
| pinned artifacts: models that parameters name, for example the road core model | `artifacts/models/` here, artifact directory of the OFE | this repository | `description` |
| index of the pinned artifacts: id, digest and path of profiles, core models and list of crossings | `artifacts/artifacts.json` | the generator of PROJ-9 | OFE |
| pinned artifacts: lists of crossings that parameters name | `artifacts/crossings/` here, artifact directory of the OFE | the generator of PROJ-9 | `crossing` |
| record of documents that never change again: id, version, digest, release | `src/build/recorded-documents.json` | `scripts/release/prepare` | the build |
| evidence (`evidence.json`) | output directory of the check | `evidence` | OFE |

## 5. Interfaces

### Provided

| Interface | Kind | For whom | Defined in |
|---|---|---|---|
| checks `identifier-completeness`, `identifier-uniqueness`, `key-element-documentation`, `element-documentation`, `code-documentation`, `spatial-reference-consistency`, `mandatory-element-completeness`, `common-reference-system`, `combined-identifier-uniqueness`, `connected-crossings`, `comparable-crossing-classes` and their definitions (version 0.1) | plug-in for the OFE, JSON documents | OFE, evaluators, profile authors | `src/main/resources/` |
| dataset description | JSON format `dataset-description/0.1` with schema; models in OGC Schemas 1.0 | data providers | `artifacts/schemas/`, [guide](dataset-description.md) |
| road core model 0.1, with the exports of its code lists from the INSPIRE registry | models in OGC Schemas 1.0; `scripts/update-road-core-codes` writes the codes | data providers, profile authors | `artifacts/models/`, `artifacts/codelists/`, [guide](road-core-model.md) |
| descriptions for INSPIRE roads in GML 4.0 and 5.0, with test data | JSON and GML | data providers, tests | `artifacts/descriptions/`, `artifacts/examples/inspire-roads/` |
| example of parks and trees | descriptions and models as JSON; the data is generated in the tests | data providers, tests | `artifacts/examples/` |
| profile *INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)* 0.1 | `FitnessProfile` of OFF 0.3 | evaluators, profile authors | `artifacts/profiles/` |
| example countries Auria and Borea, two versions each | INSPIRE GML 4.0 and GeoPackage with descriptions, one address per file; `scripts/generate-road-examples` writes them, the index, the orders and the digests in the profiles | data providers, demonstrations, tests | `artifacts/examples/roads/`, [README](../artifacts/examples/roads/README.md) |
| list of crossings | GeoJSON, format `crossings/0.1` with schema; the list of Auria and Borea | bodies that coordinate two networks, profile authors, demonstrations | `artifacts/schemas/`, `artifacts/crossings/` |
| cross-border profiles 0.1, example Auria–Borea: *INSPIRE Seamless Use – Cross-Border Roads (proposal)* and *Cross-Border Overview Map of Roads (proposal)* | `FitnessProfile` of OFF 0.3 | evaluators, demonstrations, bodies that coordinate two networks | `artifacts/profiles/`, [guide](cross-border.md) |
| four orders for both countries together, with addresses at the tag of the release | order format v1 of the OFE | demonstrations, portals, operators | `artifacts/examples/roads/orders/` |
| check pack: plug-in JAR, artifacts archive, definitions, descriptor, `SHA256SUMS` with attestation | files of a GitHub Release, format 1 of `off-deploy` | `off-deploy`, operators | `scripts/release/pack.py`, [runbook](operations.md) |
| plug-in `org.open-fitness-framework:off-checks-interoperability` | Maven Central | plug-in and tool developers | `pom.xml`, `.factory/release.json` |

### Consumed

| Interface | Kind | Used by | What for |
|---|---|---|---|
| `off-engine-spi` | library, provided by the OFE | every check | the contract of a check |
| `off-core` | library, provided by the OFE | every block | data model, strict JSON, digests |
| `sqlite-jdbc` | library, provided by the OFE, not promised by its interface | `dataset` | reading GeoPackage |
| `java-release` of factory-pipelines | reusable workflows | `release.yml` | building, signing and publishing a release |
| check pack format 1 | JSON Schema of `off-deploy` 0.1.0, copied to `scripts/release/` | `pack.py` | descriptor of the pack |

## 6. Cross-cutting

- **Errors:** a check that cannot measure gives no value and a fixed code as limitation; never a stack trace or a value from the data.
- **Nothing to measure:** no value and `NOTHING_TO_ASSESS`, never a full score, with the counts and the evidence. The checks of identifiers and of reference systems are then `inapplicable`, those of documentation and of mandatory values `inconclusive`, as their definitions say. `combined-identifier-uniqueness` with a single dataset is `inapplicable` with `SECOND_DATASET_MISSING`, the checks of crossings with other than two networks with `TWO_NETWORKS_NEEDED`.
- **Several datasets:** every check reads all datasets of a version, each in a folder of its own, and counts them together. Places in the evidence start with the folder.
- **Coordinates:** read only for checks that ask for positions, so a damaged coordinate takes the value from these alone. Calculated with `StrictMath`.
- **Invalid descriptions:** every check gives no value, `DESCRIPTION_INVALID` and the list of errors in its evidence.
- **Unreadable datasets:** every check gives no value, `DATASET_UNREADABLE` and the errors. If only names in the description do not match the data, it is `DESCRIPTION_INVALID`.
- **Shares:** calculated from the counts of the evidence, cut off after 12 decimal places. One exception: `comparable-crossing-classes` can have two gaps at one crossing. `total` in its evidence counts gaps and can be larger than the number of crossings; value and details count crossings.
- **Unusable models and parameters:** a pinned model that is missing or not valid gives no value, `MODEL_UNUSABLE` and its address in the evidence; parameters that the schema of a definition cannot refuse give `PARAMETERS_INVALID`. An unusable list of crossings gives `CROSSINGS_UNUSABLE`, with what is wrong and where.
- **Links that cannot be converted:** the checks of crossings give no value and `REFERENCE_SYSTEM_NOT_SUPPORTED`; `common-reference-system` measures the same as a gap.
- **Logging:** none; checks report through results and evidence.
- **Security:** data and descriptions are untrusted; no network, no processes, fixed limits.
- **Configuration:** only limits of the evidence (`maxGroups`, `maxOccurrencesPerGroup`), through the OFE's check configuration. Anything else in it gives no value and `CHECK_CONFIGURATION_INVALID`.
- **Versions:** checks and plug-in manifest take their version from `pom.xml` at build time.
- **Testing:** unit, integration with the packaged JAR through the engine's registry, end-to-end with the released OFE on the command line and, in a CI job with Docker, in the check runner. A sample plug-in built by the tests proves the wiring; each check also runs from the packaged JAR. The example countries go the whole way to a decision, with off-core and a trust policy made at test time, and the commands of the README and of the guide for two datasets run as written. The generator of the examples is test code (`src/test/java/…/example`), never in the JAR. CI runs the checks of `.factory/setup.json` on Java 21 and 25. Before a release, the tests from data to decision run again with its files. The release scripts have tests of their own (`scripts/release/tests`).

## 7. Deployment

Not a service. Releases go to GitHub and Maven Central through `.github/workflows/release.yml`, after an approval in the environment `release` (section 3). The secrets are only in that environment. See [operations.md](operations.md), section 10.

## 8. Decisions

- [PROJ-12: ends at a crossing are found in one way only](decisions/PROJ-12-one-way-to-find-ends-at-a-crossing.md), in force
- [PROJ-11: positions only from the view, in ETRS89](decisions/PROJ-11-positions-only-from-the-view.md)
- [PROJ-10: recorded documents never change](decisions/PROJ-10-recorded-documents-never-change.md)
- [PROJ-9: examples, index and digests only from the generator](decisions/PROJ-9-examples-and-digests-only-from-the-generator.md)
- [PROJ-23: the pinned model says what is mandatory](decisions/PROJ-23-pinned-model-decides.md)
- [PROJ-8: evidence only through the writer, and no value from the data but codes](decisions/PROJ-8-evidence-shows-only-codes.md)
- [PROJ-6: identifiers only from the view, main one first and with their prefix](decisions/PROJ-6-identifiers-with-prefix-from-the-view.md)
- [PROJ-5: data only through one view](decisions/PROJ-5-data-only-through-one-view.md)
- [PROJ-4: dataset descriptions only through the reader, with one answer to an invalid one](decisions/PROJ-4-descriptions-only-through-the-reader.md)
- [PROJ-3: evidence only through the writer](decisions/PROJ-3-evidence-only-through-the-writer.md), replaced by [PROJ-8](decisions/PROJ-8-evidence-shows-only-codes.md)

Stack choices: [stack.md](stack.md). Operations choices: [operations.md](operations.md).

## 9. Known debt

| Debt or risk | Where | Why accepted | Since |
|---|---|---|---|
| sqlite-jdbc comes from the OFE without a promise in its interface | `dataset` | bundling it does not work; `CommandLineIT` and `CheckRunnerIT` notice a change (`docs/stack.md`) | 2027-01-01 |
