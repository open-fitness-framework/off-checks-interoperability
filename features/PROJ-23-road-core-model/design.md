# Design: PROJ-23 Road Core Model and Mandatory Elements

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: new block `completeness` (may depend on `dataset`, `description`, `evidence`), `description` also reads pinned models, `dataset` adds gaps and lost references to the view, `evidence` holds the shared frame of checks that give a share; Data and state: pinned artifacts `models/road-core` are read by `description`; Interfaces: one check and its definition, the road core model, two descriptions for INSPIRE data and an example are provided, `linked` of the dataset description has `to` and a list in `via`; Cross-cutting: one answer to a model that cannot be used; records: new `docs/decisions/PROJ-23-pinned-model-decides.md`

## A) Components
```
Published files (artifacts/, never in the JAR)
+-- models/road-core/0.1         road-link.json, road-node.json
+-- codelists/inspire            three exports of the registry, list with address, date, SHA-256
+-- descriptions/inspire-roads   one description each for GML 4.0 and 5.0
+-- examples/inspire-roads       one small dataset each, 5 links and 4 nodes

Plug-in (main code)
+-- completeness                 new
|   +-- mandatory-element-completeness    share of the mandatory values that are there
|   +-- gaps and hints                    fixed lists of codes and sentences
+-- description
|   +-- linked                   `to`, and one to five names in `via`
|   +-- pinned models            read by the same rules as the files next to the data
+-- dataset
|   +-- references               which object a reference names
|   +-- view                     objects without a value (on request), references that lead nowhere
+-- evidence
    +-- frame of a share check   ids, definition, value, details; used by the checks of PROJ-8 too

Script
+-- scripts/update-road-core-codes    fetches the exports and writes the codes into the models

Guide
+-- docs/road-core-model.md
```

## B) Data Model
Nothing is stored. New in the files:
- **Road core model 0.1:** two model files with the eleven properties of AC-1. Mandatory is `required`.
- **Dataset description 0.1:** `linked` may have `to` (the property that references name), and `via` may be a list. The format is not released yet, so its version stays.

The details of a result, whole numbers written as text: `presentValues`, `mandatoryValues`, `completeElements`, `mandatoryElements`. An element is a mandatory property of a named model; the road core has seven, however many tables use it. It is complete if no value is missing in any of them.

## C) Technical Decisions
- **The check reads the named models first, then the data** (AC-11, AC-12): what is mandatory never depends on files of the provider.
- **Models are compared as content, not as bytes** (AC-12, EC-8): line ends, spaces and the order of members do not matter.
- **Addresses of objects without a value are collected only for mandatory properties** (AC-16): other checks need no memory for them.
- **The counts in the evidence are values** (AC-13, AC-16): a gap that stands for a whole column counts as all its values, so the counts agree with the details.
- **Each property has its own group of gaps** (AC-16, AC-17): one missing column does not hide another in the list.
- **Which object a reference names is decided in one place, for GML only** (AC-22, EC-11): a key column of a GeoPackage stays a plain key.
- **References that lead nowhere are in the view, not among its general hints** (AC-25): the definitions of PROJ-8 list their hints, and these stay true.
- **The description of 4.0 and of 5.0 have the same structure** (AC-6 to AC-8): only the addresses of the schemas differ.
- **The script changes only the codes in the model files** (AC-4): all other text is written by hand.

## D) Dependencies
- No new packages

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-22 to AC-26:** forms of references, `to`, lists in `via` and the hint change reading, format, schema and guide · listed in the spec
- **AC-6 to AC-9:** descriptions and valid test data for two versions · listed in the spec
- **AC-3, AC-4:** pinned exports, script and comparison · listed in the spec
- **AC-16:** the address of every object without a value has to be kept until the evidence is written · **not listed**, cheaper variant: only the number per property and the first object

## H) Consequences
At the load from the spec (100,000 objects, 7 mandatory elements):
- **Memory:** in the worst case (nothing filled, links everywhere) some 10 MB more for addresses; within the 256 MiB of PROJ-5, measured in [qa-report.md](qa-report.md)
- **Response time:** that of reading (PROJ-5 AC-29); counting adds no pass over the data
- **Storage growth:** none
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** references and digests for the pinned models (AC-11), strict JSON and its comparison (AC-12), typed values (AC-13)
- **Candidate to move:** none. Mandatory elements of a data model are about spatial data and belong here

## Decision Log
- **Decision:** the pinned model alone says what is mandatory; the copy next to the data only says what was described | **Simpler alternative:** use the model that the description names | **Why not enough:** a provider could pass with a smaller one (AC-12) (2027-01-01) → record docs/decisions/PROJ-23-pinned-model-decides.md
- **Decision:** a building block of its own, `completeness` | **Simpler alternative:** put the check into `documentation` | **Why not enough:** checks do not depend on each other, and it measures something else (2027-01-01)
- **Decision:** ids, definition and value of a share check move into a small common class | **Simpler alternative:** copy them from PROJ-8 | **Why not enough:** every check with a share needs the same value and details (AC-13, AC-20) (2027-01-01)
- **Decision:** the check asks for the addresses of certain properties when it reads | **Simpler alternative:** always keep them | **Why not enough:** 1,000 properties of 100,000 objects would fill the memory (PROJ-5 AC-29) (2027-01-01)
- **Decision:** a reference with the relative name of its own file names an object; with that of another file it names nothing | **Simpler alternative:** always use the text after `#` | **Why not enough:** it could find an object of the same name in the wrong file (AC-22) (2027-01-01)
- **Decision:** a property where no object has one clear value, but some have several, is listed object by object as `VALUE_AMBIGUOUS` | **Simpler alternative:** `ELEMENT_NEVER_FILLED` | **Why not enough:** the values are there, and the provider would look for them in the wrong place (EC-3) (2027-01-01)
- **Decision:** an `id` that is named twice with different digests gives `PARAMETERS_INVALID` | **Simpler alternative:** only the schema of the parameters | **Why not enough:** JSON Schema cannot compare one member of two entries (AC-11) (2027-01-01)

## Implementation
Built as designed. In detail:
- The addresses of the codes start with `http`, as the registry names them; the exports are fetched with `https`.
- In GML, a `via` element without text, without `xlink:href` and without a reason counts as an empty reference (EC-11). In a GeoPackage this is a text of only spaces; `NULL` is no reference.
- An object with several values in the property named by `to` is found by each of them. If their linked values differ, it is ambiguous.
- `gml:boundedBy` is only looked at if the description names it. Otherwise it stays left out, as in PROJ-5.
- If nothing can be assessed, `mandatoryElements` still says how many there are; the other three details are `0`.
- The ready-made descriptions cause the hint `PATH_NEVER_FOUND` for every property that INSPIRE allows and the data does not use. The guide says so.
- `pom.xml` described the plug-in with "two road networks". Maven copies this text into the JAR, so it now says "two networks" (AC-20).
- Since the rebase onto PROJ-6, the number of a group of gaps is that of the values it stands for, as in the checks of identifiers, so the groups add up to the counts. A gap about a whole property or object type is still listed once (AC-16).
