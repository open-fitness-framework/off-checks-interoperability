# Design: PROJ-4 Dataset Description

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `description` is built and may now depend on `evidence`; Data and state: dataset descriptions are read; Interfaces: the format of the dataset description, its schema and the example are provided; Cross-cutting: an invalid description gives the same result in every check; records: new `docs/decisions/PROJ-4-descriptions-only-through-the-reader.md`

## A) Components
```
Plug-in (main code)
+-- description
|   +-- finding                  folders with a description; nested, missing, similar names
|   +-- dataset description      members, files, places of elements, codes, additions
|   +-- model files              OGC Schemas: rules, properties, codes, kinds
|   +-- view                     dataset > object type > model, places, additions; what is missing is empty
|   +-- errors                   fixed list of codes and sentences, sorted by file and place
|   +-- shared result            no value, DESCRIPTION_INVALID and the evidence file
+-- evidence
    +-- place                    can now be a JSON Pointer or a line and column

Published
+-- artifacts/schemas            JSON Schema of dataset-description.json
+-- artifacts/examples           parks and trees: two models, one description per format
+-- docs/dataset-description.md  guide for data providers

Tests
+-- one mistake per case         every code; the same cases run against the JSON Schema
+-- example                      GML and GeoPackage generated, same model view
+-- limits and speed             exactly at each limit, one above; 200 x 50 within 2 s
+-- sample check                 a test and a measurement that need a description
```

## B) Data Model
Nothing is stored. Reading gives either all datasets of the snapshot or a list of errors, never both.
- **Dataset:** folder, title, language, reference system, namespaces, object types.
- **Object type:** data file, source, title, description, model, places of the model's elements, additions.
- **Element** (property of a model or an addition): path of names, title, description, type, format, role, unit, definition, codes, values for "nothing", kind, nested elements.
- **Place of an element:** one or several names, separator, linked object type, mapped codes.

What is only not filled in is empty in the view. Nested elements without a place are not listed as missing.

## C) Technical Decisions
- **One reader for both kinds of files** (AC-13, AC-18): off-core reads the JSON strictly; only a byte order mark is removed first (EC-2).
- **Reading goes on after a mistake** (AC-18): a mistake in one property does not cause further errors about the same property, such as an unknown name inside it.
- **Errors come from a fixed list** (AC-19, AC-21): each has a code and a sentence. Several sentences may share a code, for example one per rule of `MODEL_INVALID` or per limit.
- **The same rules for additions and model properties** (AC-11, AC-14): one piece of code reads both.
- **Models are checked by our own rules, not by a JSON Schema validator** (AC-14, AC-15): the plug-in bundles no library, and our errors need our codes and sentences.
- **A model file is read once per run** (AC-23, EC-4), also if several object types use it.
- **The view names files by their path in the snapshot** (AC-3), so that PROJ-5 can open them directly.

## D) Dependencies
- No new packages. The tests use the schema validator that off-core already brings (AC-24).

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-18, AC-19:** every mistake with its exact place, in document order, without follow-up errors · listed in the spec
- **AC-8, AC-9:** composed and linked values · listed in the spec
- **AC-7, AC-27:** nested elements and paths of model names · **not listed**, cheaper variant: only top-level properties in version 0.1
- **AC-10:** codes as full or short addresses and as numbers · **not listed**, cheaper variant: codes must be written exactly as in the model

## H) Consequences
At the load from the spec (a handful of object types with up to 50 properties, two datasets):
- **Memory:** a few hundred kilobytes; at the limits one file of 1 MiB at a time plus the view
- **Response time:** a few milliseconds; the limit of 2 s for 200 object types is measured in the tests
- **Storage growth:** none; at most 100 errors in an evidence file
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: tag `v0.3.0`)
- **Reused:** strict JSON with limits, positions and JSON Pointers (AC-18, AC-19, AC-22); in tests its compiled JSON Schema (AC-24)
- **Candidate to move:** none. OGC Schemas describe spatial data, which belongs here by the placement rule

## Decision Log
- **Decision:** checks get descriptions only from the reader and answer an invalid one with its shared result | **Simpler alternative:** each check reads the members it needs | **Why not enough:** AC-21 asks for the same answer in all checks, and two readers would soon differ (2027-01-01) → record docs/decisions/PROJ-4-descriptions-only-through-the-reader.md
- **Decision:** `description` may depend on `evidence` | **Simpler alternative:** every check turns the errors into evidence | **Why not enough:** the same code would be in every check (AC-21) (2027-01-01)
- **Decision:** a finding can have a code that several sentences share | **Simpler alternative:** one sentence per code, or a free text | **Why not enough:** AC-14 and AC-22 ask for the rule or limit, and the evidence allows no free text (PROJ-3) (2027-01-01)
- **Decision:** the published example has its two models once; the test puts them into both dataset folders | **Simpler alternative:** a copy in each folder | **Why not enough:** AC-25 asks for two model files, and copies can drift apart (2027-01-01)
- **Decision:** an element counts as the same (AC-12) if file, source and name are equal, also through a linked value | **Simpler alternative:** compare only within one entry | **Why not enough:** an element of a linked object type could then have two explanations (2027-01-01)

## Implementation
Built as planned. Notes:
- If there are more than 100 errors, the evidence says so with the hint `MORE_ERRORS`.
- The schema test uses a class of off-core that is not part of its public interface. It may have to change with a later off-core; the plug-in itself does not use it.
- The generated data of the example (`ParksAndTrees` in the tests) is complete enough for PROJ-5 to read.
